package org.bhargav.jansho.data.auth

import org.bhargav.jansho.analytics.Analytics
import org.bhargav.jansho.analytics.AnalyticsEvent
import org.bhargav.jansho.crash.CrashReporter
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.data.remote.ApiConfig
import org.bhargav.jansho.data.remote.AuthApi
import org.bhargav.jansho.domain.auth.AuthRepository
import org.bhargav.jansho.domain.auth.LoginCredentials
import org.bhargav.jansho.domain.auth.MasterOtpProof
import org.bhargav.jansho.domain.auth.PosLoginResult
import org.bhargav.jansho.domain.auth.Session

class AuthRepositoryImpl(
    private val authApi: AuthApi,
    private val preferences: AppPreferences,
    private val analytics: Analytics,
    private val crashReporter: CrashReporter,
) : AuthRepository {

    override suspend fun hasSession(): Boolean = preferences.hasSession()

    override suspend fun login(credentials: LoginCredentials): Result<Session> {
        return runCatching {
            val session = if (ApiConfig.USE_DEMO_AUTH) {
                demoSession(credentials)
            } else {
                authApi.login(credentials)
            }
            preferences.saveSession(
                accessToken = session.accessToken,
                refreshToken = session.refreshToken,
                userId = session.userId,
                shopId = session.shopId,
                displayName = session.displayName,
            )
            session
        }.onFailure { error ->
            analytics.log(
                AnalyticsEvent.Error(
                    code = "login_failed",
                    message = error.message.orEmpty(),
                    payload = mapOf(
                        "identifier" to credentials.identifier.take(3) + "***",
                    ),
                ),
            )
            crashReporter.recordException(
                error,
                mapOf(
                    "screen" to "login",
                    "action" to "submit",
                ),
            )
        }
    }

    override suspend fun posLogin(credentials: LoginCredentials, allowMaster: Boolean): Result<PosLoginResult> =
        login(credentials).map { PosLoginResult.SignedIn(it) }

    override suspend fun startMasterOtp(
        credentials: LoginCredentials,
        proof: MasterOtpProof,
    ): Result<PosLoginResult.MasterOtpRequired> =
        Result.failure(IllegalStateException("Master login is not available"))

    override suspend fun resendMasterOtp(
        challengeId: String,
        proof: MasterOtpProof,
    ): Result<PosLoginResult.MasterOtpRequired> =
        Result.failure(IllegalStateException("Master login is not available"))

    override suspend fun verifyMasterOtp(challengeId: String, otp: String): Result<Session> =
        Result.failure(IllegalStateException("Master login is not available"))

    override suspend fun logout() {
        preferences.clearSession()
    }

    private fun demoSession(credentials: LoginCredentials): Session =
        Session(
            accessToken = "demo_token_${credentials.identifier.hashCode()}",
            refreshToken = "demo_refresh",
            userId = "demo_user",
            shopId = "demo_shop",
            displayName = credentials.identifier.substringBefore("@").ifBlank { "Shopkeeper" },
        )
}
