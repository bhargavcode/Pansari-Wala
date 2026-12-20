package org.bhargav.jansho.feature.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.bhargav.jansho.analytics.Analytics
import org.bhargav.jansho.analytics.AnalyticsEvent
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.api.JwtAuthCache
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.data.sync.OrderSyncSignal
import org.bhargav.jansho.i18n.UiText
import org.bhargav.jansho.platform.PhoneAuthGateway
import org.bhargav.jansho.platform.PhoneOtpSession
import org.bhargav.jansho.platform.mapPhoneAuthError
import org.bhargav.jansho.platform.otpCountdown
import org.bhargav.jansho.platform.otpRetryAfterSec
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.error_login_failed
import org.bhargav.jansho.generated.resources.error_phone_invalid

data class LoginUiState(
    val phone: String = "",
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null,
    val otpSent: Boolean = false,
    val otpCode: String = "",
    val maskedPhone: String = "",
    val resendInSec: Int = 0,
    val showRoleSheet: Boolean = false,
    val signInAsMaster: Boolean = false,
    val signInAsPos: Boolean = false,
)

sealed interface LoginEvent {
    data object Success : LoginEvent
    data object MasterSuccess : LoginEvent
    data object Register : LoginEvent
}

class LoginViewModel(
    private val preferences: AppPreferences,
    private val api: JanshoApi,
    private val phoneAuth: PhoneAuthGateway,
    private val orderSyncSignal: OrderSyncSignal,
    private val analytics: Analytics,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _events = MutableStateFlow<LoginEvent?>(null)
    val events: StateFlow<LoginEvent?> = _events.asStateFlow()

    private var session: PhoneOtpSession? = null
    private var sessionPhone: String = ""
    private var ticket: String = ""
    private var countdown: Job? = null

    fun onPhoneChange(value: String) {
        _uiState.update {
            it.copy(
                phone = value.filter(Char::isDigit).take(AppConstants.PHONE_LOCAL_DIGITS),
                errorMessage = null,
                otpSent = false,
                otpCode = "",
            )
        }
        session = null
        sessionPhone = ""
    }

    fun onOtpChange(value: String) {
        _uiState.update { it.copy(otpCode = value.filter { ch -> ch.isDigit() }.take(AppConstants.OTP_LENGTH), errorMessage = null) }
    }

    fun onSignInAsMaster(checked: Boolean) {
        _uiState.update { it.copy(signInAsMaster = checked, signInAsPos = if (checked) false else it.signInAsPos) }
    }

    fun onSignInAsPos(checked: Boolean) {
        _uiState.update { it.copy(signInAsPos = checked, signInAsMaster = if (checked) false else it.signInAsMaster) }
    }

    fun dismissRoleSheet() {
        ticket = ""
        _uiState.update { it.copy(showRoleSheet = false, signInAsMaster = false, signInAsPos = false) }
    }

    fun onCancelOtp() {
        countdown?.cancel()
        session = null
        sessionPhone = ""
        ticket = ""
        _uiState.update {
            it.copy(otpSent = false, otpCode = "", maskedPhone = "", resendInSec = 0, errorMessage = null, showRoleSheet = false)
        }
    }

    fun onLoginClick() {
        analytics.log(AnalyticsEvent.ButtonClicked(buttonId = "login_submit", screen = "login"))
        val state = _uiState.value
        if (state.showRoleSheet) {
            proceedWithRole()
            return
        }
        if (state.otpSent) {
            verifyOtp()
            return
        }
        sendOtp()
    }

    fun onResendOtp() {
        if (_uiState.value.resendInSec > 0 || _uiState.value.isLoading) return
        sendOtp()
    }

    fun consumeEvent() {
        _events.value = null
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun sendOtp() {
        val phone = _uiState.value.phone
        if (phone.length != AppConstants.PHONE_LOCAL_DIGITS) {
            _uiState.update { it.copy(errorMessage = UiText.res(Res.string.error_phone_invalid)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            phoneAuth.sendOtp(phone)
                .onSuccess { next ->
                    session = next
                    sessionPhone = phone
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            otpSent = true,
                            otpCode = "",
                            maskedPhone = next.maskedPhone.ifBlank { phone },
                            errorMessage = null,
                        )
                    }
                    startCountdown(next.resendAfterSec)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = mapPhoneAuthError(error, verifying = false)) }
                    error.otpRetryAfterSec()?.let(::startCountdown)
                }
        }
    }

    private fun verifyOtp() {
        val state = _uiState.value
        val otpSession = session ?: return
        if (state.otpCode.length != AppConstants.OTP_LENGTH || sessionPhone != state.phone) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { api.verifyPosPhoneOtp(state.phone, state.otpCode, otpSession.sessionId) }
                .onSuccess { status ->
                    ticket = status.ticket
                    when (status.kind) {
                        KIND_MASTER -> selectRole(ROLE_MASTER)
                        KIND_SHOP -> selectRole(ROLE_SHOP)
                        KIND_CHOICE -> _uiState.update {
                            it.copy(isLoading = false, showRoleSheet = true, signInAsMaster = false, signInAsPos = false)
                        }
                        else -> {
                            countdown?.cancel()
                            _uiState.update { it.copy(isLoading = false, otpSent = false, otpCode = "") }
                            _events.value = LoginEvent.Register
                        }
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = mapPhoneAuthError(error, verifying = true) ?: UiText.res(Res.string.error_login_failed))
                    }
                }
        }
    }

    private fun proceedWithRole() {
        val state = _uiState.value
        val role = when {
            state.signInAsMaster -> ROLE_MASTER
            state.signInAsPos -> ROLE_SHOP
            else -> return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            selectRole(role)
        }
    }

    private suspend fun selectRole(role: String) {
        runCatching { api.selectPosPhoneRole(ticket, role) }
            .onSuccess { token ->
                preferences.saveToken(token)
                JwtAuthCache.invalidate()
                if (token.role == AppConstants.Roles.SHOP) orderSyncSignal.kick(pull = true)
                countdown?.cancel()
                ticket = ""
                session = null
                _uiState.update { it.copy(isLoading = false, showRoleSheet = false, otpSent = false, otpCode = "") }
                _events.value = if (token.role == AppConstants.Roles.ADMIN) LoginEvent.MasterSuccess else LoginEvent.Success
            }
            .onFailure { error ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = error.message?.let(UiText::Plain) ?: UiText.res(Res.string.error_login_failed))
                }
            }
    }

    private fun startCountdown(seconds: Int) {
        countdown = otpCountdown(countdown, seconds) { left -> _uiState.update { it.copy(resendInSec = left) } }
    }
}

private const val KIND_MASTER = "MASTER"
private const val KIND_SHOP = "SHOP"
private const val KIND_CHOICE = "CHOICE"
private const val ROLE_MASTER = "MASTER"
private const val ROLE_SHOP = "SHOP"
