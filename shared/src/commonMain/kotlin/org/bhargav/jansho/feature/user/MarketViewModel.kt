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
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.api.rethrowIfStructuredCancellation
import org.bhargav.jansho.api.toApiUiText
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.domain.model.MarketplaceShop
import org.bhargav.jansho.domain.model.CustomerProfile
import org.bhargav.jansho.domain.model.ShopFilter
import org.bhargav.jansho.domain.model.ShopSortOption
import org.bhargav.jansho.domain.model.ShopType
import org.bhargav.jansho.i18n.UiText
import org.bhargav.jansho.platform.DeviceLocation
import org.bhargav.jansho.platform.LocationPermissionDeniedException
import org.bhargav.jansho.platform.LocationServicesDisabledException
import org.bhargav.jansho.platform.isLocationPermissionGranted
import org.bhargav.jansho.platform.LocationUnavailableException
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.location_unavailable

data class MarketUiState(
    val query: String = "",
    val radiusKm: Double = AppConstants.DEFAULT_SEARCH_RADIUS_KM,
    val minRadiusKm: Double = AppConstants.MIN_SEARCH_RADIUS_KM,
    val allShops: List<MarketplaceShop> = emptyList(),
    val shops: List<MarketplaceShop> = emptyList(),
    /** Live sponsored placements. Category chips filter this list; radius, search, and sort do not. */
    val sponsored: List<MarketplaceShop> = emptyList(),
    val selectedShopTypes: Set<ShopType> = emptySet(),
    /** Most recently picked first; drives chip order on this device only. */
    val recentShopTypes: List<ShopType> = emptyList(),
    val sortOption: ShopSortOption = ShopSortOption.DISTANCE_ASC,
    val showFilterSheet: Boolean = false,
    val userName: String = "",
    val locationLabel: String = "",
    val loading: Boolean = true,
    val error: UiText? = null,
    val fetchingLocation: Boolean = false,
    val requestLocationPermission: Boolean = false,
    val showLocationDeniedDialog: Boolean = false,
    val locationPermissionGranted: Boolean = false,
    val refreshing: Boolean = false,
    val showLocationPrompt: Boolean = false,
)

class MarketViewModel(
    private val api: JanshoApi,
    private val preferences: AppPreferences,
    private val location: DeviceLocation,
) : ViewModel() {
    private val _state = MutableStateFlow(MarketUiState())
    val state: StateFlow<MarketUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var lastLat: Double? = null
    private var lastLng: Double? = null
    private var sponsoredAll: List<MarketplaceShop> = emptyList()
    private var sponsoredKey: String? = null
    private var homeLoaded = false
    private var locationPromptDismissed = false

    fun dismissError() { _state.update { it.copy(error = null) } }

    init {
        viewModelScope.launch {
            val min = api.minSearchRadiusKm()
            _state.update { it.copy(minRadiusKm = min) }
        }
        viewModelScope.launch {
            val recent = preferences.getRecentShopTypes()
            _state.update { it.copy(recentShopTypes = recent) }
        }
        viewModelScope.launch {
            val radius = preferences.getSearchRadiusKm()
            _state.update { it.copy(radiusKm = radius) }
            preferences.observeShopFilter().collect { filter ->
                val radiusChanged = filter.radiusKm != _state.value.radiusKm
                val recent = preferences.getRecentShopTypes()
                _state.update {
                    it.copy(
                        radiusKm = filter.radiusKm,
                        selectedShopTypes = filter.shopTypes,
                        sortOption = filter.sort,
                        recentShopTypes = recent,
                    )
                }
                if (radiusChanged && _state.value.locationPermissionGranted) {
                    refreshShops(useCachedLocation = true)
                } else {
                    applyFilters()
                }
            }
        }
    }

    fun onHomeVisible() {
        loadProfile()
        if (_state.value.locationPermissionGranted) {
            if (homeLoaded && _state.value.allShops.isNotEmpty()) {
                refreshShops(useCachedLocation = true, soft = true)
            } else {
                refreshLocationAndShops()
            }
        } else {
            askForLocation()
        }
    }

    /** OS permission already given: go straight to the GPS check; otherwise explain first (once per session). */
    private fun askForLocation() {
        when {
            isLocationPermissionGranted() -> _state.update { it.copy(requestLocationPermission = true) }
            locationPromptDismissed -> loadFromSavedAddress()
            else -> _state.update { it.copy(showLocationPrompt = true) }
        }
    }

    fun acceptLocationPrompt() {
        _state.update { it.copy(showLocationPrompt = false, requestLocationPermission = true) }
    }

    fun dismissLocationPrompt() {
        locationPromptDismissed = true
        _state.update { it.copy(showLocationPrompt = false) }
        loadFromSavedAddress()
    }

    private fun loadFromSavedAddress() {
        viewModelScope.launch {
            val point = selectedAddressPoint()
            if (point == null) {
                _state.update { it.copy(loading = false) }
                return@launch
            }
            lastLat = point.first
            lastLng = point.second
            loadShops(point.first, point.second)
        }
    }

    fun pullRefresh() {
        if (_state.value.refreshing) return
        if (!_state.value.locationPermissionGranted) {
            onHomeVisible()
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true, error = null) }
            val point = selectedAddressPoint()
                ?: lastLat?.let { lat -> lastLng?.let { lng -> lat to lng } }
                ?: runCatching { location.currentOrDefault() }.getOrNull()?.let { it.lat to it.lng }
            if (point != null) {
                lastLat = point.first
                lastLng = point.second
                loadShops(point.first, point.second)
            }
            _state.update { it.copy(refreshing = false) }
        }
    }

    fun loadProfile() {
        viewModelScope.launch {
            val profile = preferences.getCachedCustomerProfile() ?: return@launch
            applyProfileToState(profile)
            val point = profile.location?.takeIf { it.lat != 0.0 || it.lng != 0.0 } ?: return@launch
            if (homeLoaded && (point.lat != lastLat || point.lng != lastLng)) {
                lastLat = point.lat
                lastLng = point.lng
                refreshShops(useCachedLocation = true, soft = true)
            }
        }
    }

    /** Shops are searched around the selected delivery address; device GPS only when none is saved. */
    private suspend fun selectedAddressPoint(): Pair<Double, Double>? =
        preferences.getCachedCustomerProfile()?.location
            ?.takeIf { it.lat != 0.0 || it.lng != 0.0 }
            ?.let { it.lat to it.lng }

    private fun applyProfileToState(profile: CustomerProfile) {
        val label = buildString {
            if (profile.locality.isNotBlank()) append(profile.locality)
            if (profile.address.isNotBlank()) {
                if (isNotEmpty()) append(", ")
                append(profile.address)
            }
        }.ifBlank { profile.address }
        _state.update { it.copy(userName = profile.name, locationLabel = label) }
    }

    fun consumeLocationPermissionRequest() {
        _state.update { it.copy(requestLocationPermission = false) }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _state.update {
            it.copy(
                locationPermissionGranted = granted,
                showLocationDeniedDialog = !granted,
            )
        }
        if (granted) {
            refreshLocationAndShops()
        } else {
            loadFromSavedAddress()
        }
    }

    fun retryLocationPermission() {
        _state.update { it.copy(showLocationDeniedDialog = false, requestLocationPermission = true) }
    }

    fun dismissLocationDeniedDialog() {
        _state.update { it.copy(showLocationDeniedDialog = false) }
    }

    fun setQuery(value: String) {
        _state.update { it.copy(query = value) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(AppConstants.PLACE_SEARCH_DEBOUNCE_MS)
            search()
        }
    }

    fun toggleShopType(type: ShopType) {
        val next = _state.value.selectedShopTypes.toMutableSet().apply {
            if (contains(type)) remove(type) else add(type)
        }
        saveFilter(currentFilter().copy(shopTypes = next))
    }

    fun selectAllShopTypes() {
        if (_state.value.selectedShopTypes.isEmpty()) return
        saveFilter(currentFilter().copy(shopTypes = emptySet()))
    }

    /** Saved globally: the More tab's app settings card edits the same filter. */
    fun applyShopFilter(filter: ShopFilter) = saveFilter(filter)

    private fun currentFilter() = _state.value.let { ShopFilter(it.radiusKm, it.selectedShopTypes, it.sortOption) }

    private fun saveFilter(filter: ShopFilter) {
        val picked = (filter.shopTypes - _state.value.selectedShopTypes).toList()
        _state.update { it.copy(selectedShopTypes = filter.shopTypes, sortOption = filter.sort) }
        applyFilters()
        viewModelScope.launch {
            preferences.setShopFilter(filter)
            if (picked.isNotEmpty()) {
                val recent = preferences.pushRecentShopTypes(picked)
                _state.update { it.copy(recentShopTypes = recent) }
            }
        }
    }

    fun showFilterSheet() { _state.update { it.copy(showFilterSheet = true) } }
    fun hideFilterSheet() { _state.update { it.copy(showFilterSheet = false) } }

    fun search() {
        if (_state.value.locationPermissionGranted) {
            refreshShops(useCachedLocation = true)
        } else {
            _state.update { it.copy(requestLocationPermission = true) }
        }
    }

    private fun refreshLocationAndShops() {
        viewModelScope.launch {
            _state.update { it.copy(fetchingLocation = true, loading = true, error = null) }
            selectedAddressPoint()?.let { (lat, lng) ->
                lastLat = lat
                lastLng = lng
                _state.update { it.copy(fetchingLocation = false) }
                loadShops(lat, lng)
                return@launch
            }
            val geo = runCatching { location.currentOrDefault() }
                .getOrElse { err ->
                    handleLocationFailure(err)
                    return@launch
                }
            lastLat = geo.lat
            lastLng = geo.lng
            viewModelScope.launch { runCatching { api.updateCustomerLocation(geo.lat, geo.lng) } }
            _state.update { it.copy(fetchingLocation = false) }
            loadShops(geo.lat, geo.lng)
        }
    }

    private fun refreshShops(useCachedLocation: Boolean = false, soft: Boolean = false) {
        viewModelScope.launch {
            val cachedLat = lastLat
            val cachedLng = lastLng
            _state.update {
                it.copy(
                    loading = !soft || it.allShops.isEmpty(),
                    error = null,
                )
            }
            val geo = if (useCachedLocation && cachedLat != null && cachedLng != null) {
                cachedLat to cachedLng
            } else selectedAddressPoint() ?: run {
                runCatching { location.currentOrDefault() }
                    .getOrElse { err ->
                        handleLocationFailure(err)
                        return@launch
                    }.let {
                        lastLat = it.lat
                        lastLng = it.lng
                        viewModelScope.launch { runCatching { api.updateCustomerLocation(it.lat, it.lng) } }
                        it.lat to it.lng
                    }
            }
            loadShops(geo.first, geo.second)
        }
    }

    private suspend fun loadShops(lat: Double, lng: Double) {
        runCatching {
            api.nearbyShops(lat, lng, _state.value.radiusKm, _state.value.query)
        }.onSuccess { shops ->
            homeLoaded = true
            val key = "$lat,$lng"
            if (sponsoredKey != key) {
                runCatching { api.sponsoredShops(lat, lng) }.onSuccess {
                    sponsoredAll = it
                    sponsoredKey = key
                }
            }
            _state.update { it.copy(loading = false, allShops = shops, error = null) }
            applyFilters()
        }.onFailure { err ->
            err.rethrowIfStructuredCancellation()
            _state.update { it.copy(loading = false, error = err.toApiUiText()) }
        }
    }

    private fun applyFilters() {
        val current = _state.value
        var result = current.allShops
        if (current.selectedShopTypes.isNotEmpty()) {
            result = result.filter { it.shopType in current.selectedShopTypes }
        }
        val ranked = when (current.sortOption) {
            ShopSortOption.DISTANCE_ASC ->
                result.sortedWith(compareBy<MarketplaceShop> { it.distanceKm }.thenByDescending { it.rating })
            ShopSortOption.DISTANCE_DESC -> result.sortedByDescending { it.distanceKm }
            ShopSortOption.RATING_DESC -> result.sortedWith(
                compareByDescending<MarketplaceShop> { it.rating }
                    .thenByDescending { it.ratingCount }
                    .thenBy { it.distanceKm },
            )
            ShopSortOption.NAME_ASC -> result.sortedBy { it.name.lowercase() }
            ShopSortOption.NAME_DESC -> result.sortedByDescending { it.name.lowercase() }
        }
        val bought = ranked.filter { it.pastOrderCount > 0 }.sortedByDescending { it.pastOrderCount }
        val rest = ranked.filter { it.pastOrderCount == 0 }
        val types = current.selectedShopTypes
        val sponsored = if (types.isEmpty()) sponsoredAll else sponsoredAll.filter { it.shopType in types }
        _state.update { it.copy(shops = bought + rest, sponsored = sponsored) }
    }

    private fun handleLocationFailure(err: Throwable) {
        val denied = err is LocationPermissionDeniedException
        val servicesOff = err is LocationServicesDisabledException
        val unavailable = err is LocationUnavailableException
        _state.update {
            it.copy(
                fetchingLocation = false,
                loading = false,
                error = when {
                    denied || servicesOff -> null
                    unavailable -> UiText.res(Res.string.location_unavailable)
                    else -> err.toApiUiText()
                },
                locationPermissionGranted = !denied && !servicesOff,
                showLocationDeniedDialog = denied,
                requestLocationPermission = denied || servicesOff,
            )
        }
    }
}
