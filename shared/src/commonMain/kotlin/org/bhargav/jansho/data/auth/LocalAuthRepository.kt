package org.bhargav.jansho.data.auth

import kotlinx.coroutines.withTimeoutOrNull
import org.bhargav.jansho.analytics.Analytics
import org.bhargav.jansho.analytics.AnalyticsEvent
import org.bhargav.jansho.api.ApiException
import org.bhargav.jansho.api.JwtAuthCache
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.crash.CrashReporter
import org.bhargav.jansho.data.db.ShopRepository
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.data.sync.OrderSyncSignal
import org.bhargav.jansho.api.PosMasterOtpResendRequest
import org.bhargav.jansho.api.PosMasterOtpStartRequest
import org.bhargav.jansho.domain.auth.AuthRepository
import org.bhargav.jansho.domain.auth.LoginCredentials
import org.bhargav.jansho.domain.auth.MasterOtpProof
import org.bhargav.jansho.domain.auth.PosLoginResult
import org.bhargav.jansho.domain.auth.Session
import org.bhargav.jansho.product.AppProduct
import org.bhargav.jansho.product.currentAppProduct
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.util.generateId

/**
 * Authenticates against the seeded local Room database (offline-first) and
 * persists the resulting session in DataStore.
 *
 * POS always requires a server JWT so online orders / live alerts work.
 */
class LocalAuthRepository(
    private val shopRepository: ShopRepository,
    private val preferences: AppPreferences,
    private val analytics: Analytics,
    private val crashReporter: CrashReporter,
    private val api: JanshoApi,
    private val orderSyncSignal: OrderSyncSignal,
) : AuthRepository {

    override suspend fun hasSession(): Boolean = preferences.hasSession()

    override suspend fun login(credentials: LoginCredentials): Result<Session> {
        return runCatching {
            val identifier = credentials.identifier.trim()
            require(identifier.isNotEmpty() && credentials.password.isNotBlank()) {
                "Invalid username or password."
            }
            shopRepository.ensureSeeded()
            // Server first: shops/users created from the master portal never exist in the local seed DB.
            val remoteResult = withTimeoutOrNull(AppConstants.REMOTE_LOGIN_TIMEOUT_MS) {
                runCatching { api.shopLogin(identifier, credentials.password) }
            }
            val remote = remoteResult?.getOrNull()
            val remoteError = remoteResult?.exceptionOrNull()
            val remoteMessage = remoteError?.message.orEmpty()
            if ((remoteError as? ApiException)?.code == AppConstants.LOGIN_LOCKED_CODE) throw remoteError
            if (remoteMessage.contains("Invalid credentials", ignoreCase = true)) {
                throw IllegalStateException("Invalid username or password.")
            }
            val requireServerJwt = currentAppProduct() == AppProduct.POS
            if (remote == null && requireServerJwt) {
                throw IllegalStateException(
                    remoteMessage.takeIf { it.isNotBlank() }
                        ?: "Cannot reach the shop server.",
                )
            }
            val session = if (remote != null) {
                preferences.saveToken(remote)
                JwtAuthCache.invalidate()
                Session(
                    accessToken = remote.accessToken,
                    refreshToken = remote.refreshToken,
                    userId = remote.userId,
                    shopId = remote.shopId,
                    displayName = remote.displayName ?: identifier,
                )
            } else {
                val user = shopRepository.authenticate(identifier, credentials.password)
                    ?: throw IllegalStateException("Invalid username or password.")
                val local = Session(
                    accessToken = generateId("session"),
                    refreshToken = null,
                    userId = user.id,
                    shopId = user.shopId,
                    displayName = user.displayName,
                )
                preferences.saveSession(
                    accessToken = local.accessToken,
                    refreshToken = local.refreshToken,
                    userId = local.userId,
                    shopId = local.shopId,
                    displayName = local.displayName,
                )
                JwtAuthCache.invalidate()
                local
            }
            if (session.shopId != null) orderSyncSignal.kick(pull = true)
            session
        }.onFailure { error ->
            analytics.log(
                AnalyticsEvent.Error(
                    code = "login_failed",
                    message = error.message.orEmpty(),
                    payload = mapOf("identifier" to credentials.identifier.take(3) + "***"),
                ),
            )
            val expected = error.message.orEmpty().contains("Invalid username or password")
            if (!expected) {
                crashReporter.recordException(
                    error,
                    mapOf("screen" to "login", "action" to "submit"),
                )
            }
        }
    }

    override suspend fun posLogin(credentials: LoginCredentials, allowMaster: Boolean): Result<PosLoginResult> {
        return runCatching {
            val identifier = credentials.identifier.trim()
            require(identifier.isNotEmpty() && credentials.password.isNotBlank()) {
                "Invalid username or password."
            }
            shopRepository.ensureSeeded()
            val remoteResult = withTimeoutOrNull(AppConstants.REMOTE_LOGIN_TIMEOUT_MS) {
                runCatching { api.posLogin(identifier, credentials.password, allowMaster) }
            }
            val remoteError = remoteResult?.exceptionOrNull()
            if ((remoteError as? ApiException)?.code == AppConstants.LOGIN_LOCKED_CODE) throw remoteError
            if (remoteError?.message.orEmpty().contains("Invalid credentials", ignoreCase = true)) {
                throw IllegalStateException("Invalid username or password.")
            }
            val remote = remoteResult?.getOrNull()
                ?: throw IllegalStateException(
                    remoteError?.message?.takeIf { it.isNotBlank() } ?: "Cannot reach the shop server.",
                )
            when (remote.kind) {
                AppConstants.MasterWeb.KIND_SHOP -> {
                    val token = remote.token ?: throw IllegalStateException("Invalid username or password.")
                    PosLoginResult.SignedIn(persistRemote(token, identifier, kickSync = true))
                }
                AppConstants.MasterWeb.KIND_MASTER_PROOF -> PosLoginResult.MasterProofRequired
                else -> throw IllegalStateException("Invalid username or password.")
            }
        }.onFailure { logLoginFailure(credentials, it) }
    }

    override suspend fun startMasterOtp(
        credentials: LoginCredentials,
        proof: MasterOtpProof,
    ): Result<PosLoginResult.MasterOtpRequired> = runCatching {
        val challenge = api.startPosMasterOtp(
            PosMasterOtpStartRequest(
                username = credentials.identifier.trim(),
                password = credentials.password,
                playIntegrityToken = proof.playIntegrityToken,
                recaptchaToken = proof.recaptchaToken,
                androidPackage = proof.androidPackage,
                androidCertSha1 = proof.androidCertSha1,
            ),
        )
        PosLoginResult.MasterOtpRequired(
            challengeId = challenge.challengeId,
            sessionId = challenge.sessionId,
            maskedPhone = challenge.maskedPhone,
            resendAfterSec = challenge.resendAfterSec,
        )
    }.recoverCatching { error ->
        if (error.message.orEmpty().contains("Invalid credentials", ignoreCase = true)) {
            throw IllegalStateException("Invalid username or password.")
        }
        throw error
    }.onFailure { logLoginFailure(credentials, it) }

    override suspend fun resendMasterOtp(
        challengeId: String,
        proof: MasterOtpProof,
    ): Result<PosLoginResult.MasterOtpRequired> = runCatching {
        val challenge = api.resendPosMasterOtp(
            PosMasterOtpResendRequest(
                challengeId = challengeId,
                playIntegrityToken = proof.playIntegrityToken,
                recaptchaToken = proof.recaptchaToken,
                androidPackage = proof.androidPackage,
                androidCertSha1 = proof.androidCertSha1,
            ),
        )
        PosLoginResult.MasterOtpRequired(
            challengeId = challenge.challengeId,
            sessionId = challenge.sessionId,
            maskedPhone = challenge.maskedPhone,
            resendAfterSec = challenge.resendAfterSec,
        )
    }

    override suspend fun verifyMasterOtp(challengeId: String, otp: String): Result<Session> = runCatching {
        val token = api.verifyPosMasterOtp(challengeId, otp.filter { it.isDigit() })
        persistRemote(token, token.displayName ?: token.userId, kickSync = false)
    }

    private suspend fun persistRemote(
        remote: org.bhargav.jansho.api.TokenResponse,
        fallbackName: String,
        kickSync: Boolean,
    ): Session {
        preferences.saveToken(remote)
        JwtAuthCache.invalidate()
        val session = Session(
            accessToken = remote.accessToken,
            refreshToken = remote.refreshToken,
            userId = remote.userId,
            shopId = remote.shopId,
            displayName = remote.displayName ?: fallbackName,
        )
        if (kickSync) orderSyncSignal.kick(pull = true)
        return session
    }

    private fun logLoginFailure(credentials: LoginCredentials, error: Throwable) {
        analytics.log(
            AnalyticsEvent.Error(
                code = "login_failed",
                message = error.message.orEmpty(),
                payload = mapOf("identifier" to credentials.identifier.take(3) + "***"),
            ),
        )
        val expected = error.message.orEmpty().contains("Invalid username or password") ||
            error.message.orEmpty().contains("Invalid credentials")
        if (!expected) {
            crashReporter.recordException(
                error,
                mapOf("screen" to "login", "action" to "submit"),
            )
        }
    }

    override suspend fun logout() {
        preferences.clearSession()
        JwtAuthCache.invalidate()
    }
}
