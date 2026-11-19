package org.bhargav.jansho.feature.user

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.bhargav.jansho.api.JwtAuthCache
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.api.TokenResponse
import org.bhargav.jansho.api.rethrowIfStructuredCancellation
import org.bhargav.jansho.api.toApiUiText
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.i18n.UiText
import org.bhargav.jansho.platform.DeviceLocation
import org.bhargav.jansho.platform.LocationPermissionDeniedException
import org.bhargav.jansho.platform.LocationServicesDisabledException
import org.bhargav.jansho.platform.PlaceDetails
import org.bhargav.jansho.platform.indianPostalLine
import org.bhargav.jansho.platform.postalAddress
import org.bhargav.jansho.platform.reverseGeocode
import org.bhargav.jansho.platform.PhoneAuthGateway
import org.bhargav.jansho.platform.PhoneOtpSession
import org.bhargav.jansho.platform.fetchPlaceDetails
import org.bhargav.jansho.platform.geocodeAddress
import org.bhargav.jansho.platform.mapPhoneAuthError
import org.bhargav.jansho.platform.otpCountdown
import org.bhargav.jansho.platform.otpRetryAfterSec
import org.bhargav.jansho.platform.sanitizeOtpInput
import org.bhargav.jansho.platform.searchPlaces
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.error_address_coordinates
import org.bhargav.jansho.generated.resources.error_address_required
import org.bhargav.jansho.generated.resources.error_location_address_not_found
import org.bhargav.jansho.generated.resources.error_place_details_failed
import org.bhargav.jansho.generated.resources.error_profile_required
import org.bhargav.jansho.generated.resources.location_unavailable
import org.bhargav.jansho.generated.resources.dev_otp_hint
import org.bhargav.jansho.generated.resources.otp_sent_customer
import org.bhargav.jansho.generated.resources.otp_sent_to

data class PhoneAuthUiState(
    val phone: String = "",
    val otp: String = "",
    val loading: Boolean = false,
    val error: UiText? = null,
    val hint: UiText? = null,
    val profileComplete: Boolean = true,
    val resendInSec: Int = 0,
)

class PhoneAuthViewModel(
    private val api: JanshoApi,
    private val preferences: AppPreferences,
    private val phoneAuth: PhoneAuthGateway,
) : ViewModel() {
    private val _state = MutableStateFlow(PhoneAuthUiState())
    val state: StateFlow<PhoneAuthUiState> = _state.asStateFlow()

    fun dismissError() { _state.update { it.copy(error = null) } }
    private var session: PhoneOtpSession? = null
    private var sessionPhone: String? = null

    private var countdownJob: Job? = null

    /** Shared across the phone and OTP screens, so clear it after sign-in / sign-out. */
    fun reset() {
        countdownJob?.cancel()
        session = null
        sessionPhone = null
        _state.value = PhoneAuthUiState()
    }

    fun setPhone(value: String) { _state.update { it.copy(phone = value, error = null) } }
    fun setOtp(value: String) { _state.update { it.copy(otp = sanitizeOtpInput(value), error = null) } }

    /** [onSent] runs once a code is on its way (or one sent to this number is still valid). */
    fun sendOtp(onSent: () -> Unit = {}) {
        if (_state.value.loading) return
        if (_state.value.resendInSec > 0) {
            if (session != null && sessionPhone == _state.value.phone) onSent()
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val phone = _state.value.phone
            phoneAuth.sendOtp(phone)
                .onSuccess { next ->
                    session = next
                    sessionPhone = phone
                    _state.update {
                        it.copy(
                            loading = false,
                            otp = "",
                            hint = when {
                                next.devOtp != null -> UiText.res(Res.string.dev_otp_hint)
                                next.maskedPhone.isNotBlank() -> UiText.res(Res.string.otp_sent_to, next.maskedPhone)
                                else -> UiText.res(Res.string.otp_sent_customer)
                            },
                        )
                    }
                    startCountdown(next.resendAfterSec)
                    onSent()
                }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, error = mapPhoneAuthError(error, verifying = false)) }
                    error.otpRetryAfterSec()?.let(::startCountdown)
                }
        }
    }

    private fun startCountdown(seconds: Int) {
        countdownJob = otpCountdown(countdownJob, seconds) { left -> _state.update { it.copy(resendInSec = left) } }
    }

    fun verify(onDone: (TokenResponse) -> Unit) {
        val otpSession = session ?: return
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            phoneAuth.verifyOtp(_state.value.phone, _state.value.otp, otpSession).onSuccess { token ->
                preferences.saveToken(token)
                JwtAuthCache.invalidate()
                _state.update { s -> s.copy(loading = false, profileComplete = token.profileComplete) }
                onDone(token)
            }.onFailure { error ->
                _state.update { s -> s.copy(loading = false, error = mapPhoneAuthError(error, verifying = true)) }
            }
        }
    }
}

data class AddressUiState(
    val name: String = "",
    val placeQuery: String = "",
    val predictions: List<org.bhargav.jansho.platform.PlacePrediction> = emptyList(),
    val address: String = "",
    val locality: String = "",
    val city: String = "",
    val stateName: String = "",
    val pin: String = "",
    val country: String = AppConstants.ShopRegistration.DEFAULT_COUNTRY,
    val lat: Double? = null,
    val lng: Double? = null,
    val loading: Boolean = false,
    val error: UiText? = null,
    val searchingPlaces: Boolean = false,
    val noPlaceResults: Boolean = false,
    val locating: Boolean = false,
    val locationFilled: Boolean = false,
    val showLocationRationale: Boolean = false,
    val requestLocationPermission: Boolean = false,
    val showLocationDeniedDialog: Boolean = false,
)

class AddressViewModel(
    private val api: JanshoApi,
    private val location: DeviceLocation,
    private val preferences: AppPreferences,
) : ViewModel() {
    private val _state = MutableStateFlow(AddressUiState())
    val state: StateFlow<AddressUiState> = _state.asStateFlow()
    private var searchJob: Job? = null

    fun dismissError() { _state.update { it.copy(error = null) } }

    fun setName(value: String) { _state.update { it.copy(name = value, error = null) } }
    fun setAddress(value: String) {
        _state.update { it.copy(address = value, error = null, lat = null, lng = null, locationFilled = false) }
    }
    fun setLocality(value: String) {
        _state.update { it.copy(locality = value, error = null, lat = null, lng = null, locationFilled = false) }
    }

    fun setStateName(value: String) {
        _state.update { it.copy(stateName = value, error = null, locationFilled = false) }
    }

    fun setPin(value: String) {
        _state.update {
            it.copy(pin = value.filter(Char::isDigit).take(AppConstants.ShopRegistration.ZIP_LENGTH), error = null, locationFilled = false)
        }
    }

    fun setCountry(value: String) {
        _state.update { it.copy(country = value, error = null, locationFilled = false) }
    }

    fun setPlaceQuery(value: String) {
        searchJob?.cancel()
        if (value.isBlank()) {
            _state.update {
                it.copy(placeQuery = value, predictions = emptyList(), searchingPlaces = false, noPlaceResults = false)
            }
            return
        }
        _state.update { it.copy(placeQuery = value, error = null, searchingPlaces = true, noPlaceResults = false) }
        searchJob = viewModelScope.launch {
            delay(AppConstants.PLACE_SEARCH_DEBOUNCE_MS)
            val results = searchPlaces(value)
            _state.update {
                it.copy(predictions = results, searchingPlaces = false, noPlaceResults = results.isEmpty())
            }
        }
    }

    fun selectPlace(placeId: String) {
        searchJob?.cancel()
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, searchingPlaces = false, locationFilled = false) }
            val details = fetchPlaceDetails(placeId)
            if (details == null) {
                _state.update {
                    it.copy(loading = false, error = UiText.res(Res.string.error_place_details_failed))
                }
                return@launch
            }
            _state.update { it.withPlace(details).copy(loading = false) }
        }
    }

    fun useCurrentLocation() {
        if (_state.value.locating) return
        searchJob?.cancel()
        viewModelScope.launch {
            _state.update {
                it.copy(locating = true, error = null, locationFilled = false, searchingPlaces = false)
            }
            val geo = try {
                location.currentOrDefault()
            } catch (_: LocationPermissionDeniedException) {
                _state.update { it.copy(locating = false, showLocationRationale = true) }
                return@launch
            } catch (_: LocationServicesDisabledException) {
                _state.update { it.copy(locating = false, requestLocationPermission = true) }
                return@launch
            } catch (_: Throwable) {
                _state.update { it.copy(locating = false, error = UiText.res(Res.string.location_unavailable)) }
                return@launch
            }
            val details = reverseGeocode(geo.lat, geo.lng)
            _state.update {
                if (details == null || details.formattedAddress.isBlank()) {
                    it.copy(
                        locating = false,
                        lat = geo.lat,
                        lng = geo.lng,
                        error = UiText.res(Res.string.error_location_address_not_found),
                    )
                } else {
                    it.withPlace(details).copy(locating = false, locationFilled = true, lat = geo.lat, lng = geo.lng)
                }
            }
        }
    }

    fun acceptLocationRationale() {
        _state.update { it.copy(showLocationRationale = false, requestLocationPermission = true) }
    }

    fun dismissLocationRationale() {
        _state.update { it.copy(showLocationRationale = false) }
    }

    fun onLocationPermissionRequestConsumed() {
        _state.update { it.copy(requestLocationPermission = false) }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) {
            useCurrentLocation()
        } else {
            _state.update { it.copy(showLocationDeniedDialog = true) }
        }
    }

    fun retryLocationPermission() {
        _state.update { it.copy(showLocationDeniedDialog = false, requestLocationPermission = true) }
    }

    fun dismissLocationDeniedDialog() {
        _state.update { it.copy(showLocationDeniedDialog = false) }
    }

    fun save(requireName: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val s = _state.value
            if (requireName && s.name.trim().length < 2) {
                _state.update { it.copy(loading = false, error = UiText.res(Res.string.error_profile_required)) }
                return@launch
            }
            val line = if (s.locationFilled && s.placeQuery.isNotBlank()) s.placeQuery else s.savedLine()
            if (line.isBlank() || (s.locality.isBlank() && s.city.isBlank())) {
                _state.update { it.copy(loading = false, error = UiText.res(Res.string.error_address_required)) }
                return@launch
            }
            val coords = resolveCoordinates(s)
            if (coords == null) {
                _state.update {
                    it.copy(loading = false, error = UiText.res(Res.string.error_address_coordinates))
                }
                return@launch
            }
            val (lat, lng) = coords
            runCatching {
                if (requireName) {
                    api.updateProfile(s.name, line, s.locality.ifBlank { s.city }, lat, lng)
                } else {
                    api.saveAddress(line, s.locality.ifBlank { s.city }, lat, lng)
                }
            }.onSuccess { profile ->
                preferences.setCachedCustomerProfile(profile)
                if (requireName) preferences.setProfileComplete(true)
                onDone()
            }
                .onFailure { err ->
                    err.rethrowIfStructuredCancellation()
                    _state.update { st -> st.copy(error = err.toApiUiText()) }
                }
            _state.update { it.copy(loading = false, lat = lat, lng = lng) }
        }
    }

    private suspend fun resolveCoordinates(state: AddressUiState): Pair<Double, Double>? {
        state.lat?.let { lat -> state.lng?.let { lng -> return lat to lng } }
        val query = state.savedLine()
        geocodeAddress(query)?.let { return it.lat to it.lng }
        return runCatching { location.currentOrDefault() }.getOrNull()?.let { it.lat to it.lng }
    }
}

private fun AddressUiState.withPlace(details: PlaceDetails): AddressUiState = copy(
    placeQuery = details.postalAddress(),
    predictions = emptyList(),
    noPlaceResults = false,
    address = details.street.ifBlank { address },
    locality = details.locality.ifBlank { details.city }.ifBlank { locality },
    city = details.city.ifBlank { city },
    stateName = details.state.ifBlank { stateName },
    pin = details.pin.ifBlank { pin },
    country = details.country.ifBlank { country },
    lat = details.lat,
    lng = details.lng,
)

private fun AddressUiState.savedLine(): String =
    indianPostalLine(address, locality, city, stateName, pin, country).ifBlank { address }
