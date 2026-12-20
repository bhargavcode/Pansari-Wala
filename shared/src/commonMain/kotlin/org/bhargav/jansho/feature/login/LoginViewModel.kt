package org.bhargav.jansho.feature.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.bhargav.jansho.analytics.Analytics
import org.bhargav.jansho.analytics.AnalyticsEvent
import org.bhargav.jansho.api.ApiException
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.domain.auth.AuthRepository
import org.bhargav.jansho.domain.auth.LoginCredentials
import org.bhargav.jansho.domain.auth.LoginUseCase
import org.bhargav.jansho.domain.auth.MasterOtpProof
import org.bhargav.jansho.domain.auth.PosLoginResult
import org.bhargav.jansho.i18n.UiText
import org.bhargav.jansho.platform.OtpAppVerifier
import org.bhargav.jansho.platform.OtpVerificationCancelledException
import org.bhargav.jansho.platform.mapPhoneAuthError
import org.bhargav.jansho.util.AppClock
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.error_invalid_credentials
import org.bhargav.jansho.generated.resources.error_login_failed
import org.bhargav.jansho.generated.resources.error_login_locked
import org.bhargav.jansho.generated.resources.error_login_validation
import org.bhargav.jansho.generated.resources.error_master_login_unavailable

data class LoginUiState(
    val identifier: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null,
    val isPasswordVisible: Boolean = false,
    val showForgotPassword: Boolean = false,
    val notice: UiText? = null,
    val masterLoginEnabled: Boolean = false,
    val masterOtp: Boolean = false,
    val otpCode: String = "",
    val maskedPhone: String = "",
    val resendInSec: Int = 0,
)

sealed interface LoginEvent {
    data object Success : LoginEvent
    data object MasterSuccess : LoginEvent
}

class LoginViewModel(
    private val loginUseCase: LoginUseCase,
    private val authRepository: AuthRepository,
    private val preferences: AppPreferences,
    private val api: JanshoApi,
    private val otpVerifier: OtpAppVerifier,
    private val analytics: Analytics,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _events = MutableStateFlow<LoginEvent?>(null)
    val events: StateFlow<LoginEvent?> = _events.asStateFlow()

    private var challengeId: String = ""
    private var countdown: Job? = null
    private val blankTaps = ArrayDeque<Long>()

    init {
        viewModelScope.launch {
            _uiState.update { it.copy(masterLoginEnabled = preferences.isPosMasterLoginEnabled()) }
        }
    }

    fun onIdentifierChange(value: String) {
        _uiState.update { it.copy(identifier = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onBlankSpaceTap() {
        if (_uiState.value.masterLoginEnabled || _uiState.value.masterOtp) return
        val now = AppClock.nowMillis()
        blankTaps.addLast(now)
        while (blankTaps.isNotEmpty() && now - blankTaps.first() > AppConstants.Prefs.MASTER_ENABLE_WINDOW_MS) {
            blankTaps.removeFirst()
        }
        if (blankTaps.size < AppConstants.Prefs.MASTER_ENABLE_TAPS) return
        blankTaps.clear()
        viewModelScope.launch {
            preferences.setPosMasterLoginEnabled(true)
            _uiState.update { it.copy(masterLoginEnabled = true, errorMessage = null) }
        }
    }

    fun onForgotPasswordClick() {
        analytics.log(
            AnalyticsEvent.PopOpened(
                popId = "forgot_password",
                screen = "login",
            ),
        )
        _uiState.update { it.copy(showForgotPassword = true, errorMessage = null, notice = null) }
    }

    fun dismissForgotPassword() = _uiState.update { it.copy(showForgotPassword = false) }

    fun onPasswordReset(notice: UiText) = _uiState.update { it.copy(showForgotPassword = false, password = "", notice = notice) }

    fun onOtpChange(value: String) {
        _uiState.update { it.copy(otpCode = value.filter { ch -> ch.isDigit() }.take(AppConstants.OTP_LENGTH), errorMessage = null) }
    }

    fun onCancelMasterOtp() {
        countdown?.cancel()
        challengeId = ""
        _uiState.update {
            it.copy(masterOtp = false, otpCode = "", maskedPhone = "", resendInSec = 0, password = "", errorMessage = null)
        }
    }

    fun onLoginClick() {
        analytics.log(
            AnalyticsEvent.ButtonClicked(
                buttonId = "login_submit",
                screen = "login",
            ),
        )
        val state = _uiState.value
        if (state.masterOtp) {
            verifyMasterOtp()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val credentials = LoginCredentials(state.identifier, state.password)
            val result = loginUseCase.pos(credentials, state.masterLoginEnabled)
            result.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is PosLoginResult.SignedIn -> {
                            _uiState.update { it.copy(isLoading = false) }
                            _events.value = LoginEvent.Success
                        }
                        PosLoginResult.MasterProofRequired -> {
                            viewModelScope.launch { startMasterOtp(credentials) }
                        }
                        is PosLoginResult.MasterOtpRequired -> showMasterOtp(outcome)
                    }
                },
                onFailure = { error ->
                    analytics.log(
                        AnalyticsEvent.Error(
                            code = "login_ui_error",
                            message = error.message.orEmpty(),
                            payload = mapOf("screen" to "login"),
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = mapLoginError(error),
                        )
                    }
                },
            )
        }
    }

    fun onResendMasterOtp() {
        if (_uiState.value.resendInSec > 0 || _uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val proof = collectMasterProof() ?: return@launch
            authRepository.resendMasterOtp(challengeId, proof).fold(
                onSuccess = { showMasterOtp(it) },
                onFailure = { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = mapLoginError(error, verifying = false)) }
                },
            )
        }
    }

    fun consumeEvent() {
        _events.value = null
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private suspend fun startMasterOtp(credentials: LoginCredentials) {
        val proof = collectMasterProof() ?: return
        authRepository.startMasterOtp(credentials, proof).fold(
            onSuccess = { showMasterOtp(it) },
            onFailure = { error ->
                _uiState.update { it.copy(isLoading = false, errorMessage = mapLoginError(error, verifying = false)) }
            },
        )
    }

    private fun showMasterOtp(challenge: PosLoginResult.MasterOtpRequired) {
        challengeId = challenge.challengeId
        _uiState.update {
            it.copy(
                isLoading = false,
                masterOtp = true,
                otpCode = "",
                maskedPhone = challenge.maskedPhone,
                password = "",
                errorMessage = null,
            )
        }
        startCountdown(challenge.resendAfterSec)
    }

    private fun verifyMasterOtp() {
        val state = _uiState.value
        if (state.otpCode.length != AppConstants.OTP_LENGTH || challengeId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            authRepository.verifyMasterOtp(challengeId, state.otpCode).fold(
                onSuccess = {
                    countdown?.cancel()
                    challengeId = ""
                    _uiState.update { it.copy(isLoading = false, masterOtp = false, otpCode = "") }
                    _events.value = LoginEvent.MasterSuccess
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = mapLoginError(error, verifying = true)) }
                },
            )
        }
    }

    private suspend fun collectMasterProof(): MasterOtpProof? {
        return try {
            val config = api.otpConfig()
            val proof = otpVerifier.proof("", config, forceRecaptcha = true)
            MasterOtpProof(
                playIntegrityToken = proof.playIntegrityToken,
                recaptchaToken = proof.recaptchaToken,
                androidPackage = proof.androidPackage,
                androidCertSha1 = proof.androidCertSha1,
            )
        } catch (e: OtpVerificationCancelledException) {
            _uiState.update { it.copy(isLoading = false) }
            null
        } catch (e: Throwable) {
            _uiState.update { it.copy(isLoading = false, errorMessage = mapPhoneAuthError(e, verifying = false)) }
            null
        }
    }

    private fun startCountdown(seconds: Int) {
        countdown?.cancel()
        countdown = viewModelScope.launch {
            for (left in seconds downTo 0) {
                _uiState.update { it.copy(resendInSec = left) }
                if (left > 0) delay(AppConstants.OTP_COUNTDOWN_TICK_MS)
            }
        }
    }

    private fun mapLoginError(error: Throwable, verifying: Boolean = false): UiText {
        val locked = error as? ApiException
        if (locked?.code == AppConstants.LOGIN_LOCKED_CODE) {
            val minutes = ((locked.retryAfterSec ?: SECONDS_PER_MINUTE) + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE
            return UiText.res(Res.string.error_login_locked, minutes)
        }
        mapPhoneAuthError(error, verifying)?.let { otpError ->
            if (error is ApiException && error.code?.startsWith("OTP_") == true) return otpError
        }
        return mapCredentialError(error)
    }

    private fun mapCredentialError(error: Throwable): UiText = when (error.message) {
        "Invalid username or password.", "Invalid credentials" -> UiText.res(Res.string.error_invalid_credentials)
        "Enter a valid phone/email and password (min 4 chars)." ->
            UiText.res(Res.string.error_login_validation)
        "Master login is not available" -> UiText.res(Res.string.error_master_login_unavailable)
        else -> error.message?.let { UiText.Plain(it) } ?: UiText.res(Res.string.error_login_failed)
    }
}

private const val SECONDS_PER_MINUTE = 60
