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
import org.bhargav.jansho.domain.auth.AuthRepository
import org.bhargav.jansho.domain.auth.LoginCredentials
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
            orderSyncSignal.kick(pull = true)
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

    override suspend fun logout() {
        preferences.clearSession()
        JwtAuthCache.invalidate()
    }
}
