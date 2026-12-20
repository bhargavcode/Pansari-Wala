package org.bhargav.jansho.feature.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.data.db.ShopRepository
import org.bhargav.jansho.domain.auth.ObserveSessionUseCase
import org.bhargav.jansho.i18n.AppLanguage

sealed interface SplashDestination {
    data object Login : SplashDestination
    data object SelectLanguage : SplashDestination
    data object Home : SplashDestination
    data object MasterHome : SplashDestination
    /** Signed in but registration (profile setup) was never finished. */
    data object CompleteProfile : SplashDestination
}

/** What the splash is doing right now; shown as a label when start-up is slow. */
enum class SplashStep { PREPARING_DATA, CHECKING_SESSION, LOADING_PROFILE, OPENING }

class SplashViewModel(
    private val observeSession: ObserveSessionUseCase,
    private val shopRepository: ShopRepository,
    private val preferences: org.bhargav.jansho.data.local.AppPreferences,
    private val api: JanshoApi,
) : ViewModel() {

    private val _destination = MutableStateFlow<SplashDestination?>(null)
    val destination: StateFlow<SplashDestination?> = _destination.asStateFlow()

    private val _step = MutableStateFlow(SplashStep.PREPARING_DATA)
    val step: StateFlow<SplashStep> = _step.asStateFlow()

    /** True once start-up has taken longer than [SLOW_HINT_MS] without navigating. */
    private val _slow = MutableStateFlow(false)
    val slow: StateFlow<Boolean> = _slow.asStateFlow()

    init {
        viewModelScope.launch {
            delay(SLOW_HINT_MS)
            if (_destination.value == null) _slow.value = true
        }
        viewModelScope.launch {
            // Home screens seed again on open, so a slow local DB must not trap the user here.
            withTimeoutOrNull(SEED_TIMEOUT_MS) { shopRepository.ensureSeeded() }
            delay(SPLASH_DURATION_MS)
            _step.value = SplashStep.CHECKING_SESSION
            val product = org.bhargav.jansho.product.currentAppProduct()
            val token = preferences.getAccessToken()
            if (product == org.bhargav.jansho.product.AppProduct.POS &&
                !token.isNullOrBlank() &&
                !token.startsWith(org.bhargav.jansho.util.AppConstants.JWT_PREFIX)
            ) {
                preferences.clearSession()
            }
            val hasSession = observeSession.hasSession()
            val role = preferences.getRole()
            val home = when (product) {
                org.bhargav.jansho.product.AppProduct.POS ->
                    hasSession
                org.bhargav.jansho.product.AppProduct.USER ->
                    hasSession && role == org.bhargav.jansho.util.AppConstants.Roles.CUSTOMER
                org.bhargav.jansho.product.AppProduct.DELIVERY ->
                    hasSession && role == org.bhargav.jansho.util.AppConstants.Roles.PARTNER
            }
            _step.value = SplashStep.LOADING_PROFILE
            val next = when {
                home && product == org.bhargav.jansho.product.AppProduct.POS &&
                    role == org.bhargav.jansho.util.AppConstants.Roles.ADMIN -> SplashDestination.MasterHome
                home && product == org.bhargav.jansho.product.AppProduct.USER &&
                    !preferences.isProfileComplete() -> SplashDestination.CompleteProfile
                home -> SplashDestination.Home
                else -> languageGate()
            }
            _step.value = SplashStep.OPENING
            _destination.value = next
        }
    }

    /**
     * Signed-out start: a language already stored for this device skips to the phone / login screen.
     * Otherwise the language screen opens, with English pre-selected.
     */
    private suspend fun languageGate(): SplashDestination {
        val deviceId = preferences.getOrCreateDeviceId()
        val remote = withTimeoutOrNull(LANGUAGE_LOOKUP_MS) {
            runCatching { api.deviceLanguage(deviceId) }.getOrNull()
        }
        if (!remote.isNullOrBlank()) {
            preferences.setLanguage(AppLanguage.fromCode(remote))
            preferences.setLanguageChosen(true)
            return SplashDestination.Login
        }
        return if (preferences.isLanguageChosen()) SplashDestination.Login else SplashDestination.SelectLanguage
    }

    companion object {
        const val SPLASH_DURATION_MS = 400L
        private const val SLOW_HINT_MS = 3_000L
        private const val SEED_TIMEOUT_MS = 10_000L
        private const val LANGUAGE_LOOKUP_MS = 4_000L
    }
}
