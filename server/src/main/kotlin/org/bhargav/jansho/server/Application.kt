package org.bhargav.jansho.server

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.install
import io.ktor.server.plugins.compression.Compression
import io.ktor.server.plugins.compression.deflate
import io.ktor.server.plugins.compression.gzip
import io.ktor.server.plugins.compression.minimumSize
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.bhargav.jansho.server.db.connectMongo
import org.bhargav.jansho.server.dto.ApiErrorBody
import org.bhargav.jansho.server.i18n.MessageCatalog
import org.bhargav.jansho.server.i18n.RequestLanguage
import org.bhargav.jansho.server.routing.apiRoutes
import org.bhargav.jansho.server.routing.shopRegistrationRoutes
import org.bhargav.jansho.server.service.ShopRegistrationService
import org.bhargav.jansho.server.service.SmsGateway
import org.bhargav.jansho.server.security.Security
import org.bhargav.jansho.server.service.AppStore
import org.bhargav.jansho.server.service.EngagementService
import org.bhargav.jansho.server.service.PushService
import org.bhargav.jansho.server.service.SupportService
import org.bhargav.jansho.server.storage.AssetKeyMigration
import org.bhargav.jansho.server.storage.AssetRefs
import org.bhargav.jansho.server.storage.AssetStorageFactory
import org.slf4j.event.Level

private const val OFFER_SWEEP_INTERVAL_MS = 30_000L
private const val ACCOUNT_PURGE_INTERVAL_MS = 10 * 60_000L
private const val REGISTRATION_REMINDER_INTERVAL_MS = 15 * 60_000L
private const val UDHAAR_REMINDER_INTERVAL_MS = 60 * 60_000L
private const val LOGIN_LOCKED_CODE = "LOGIN_LOCKED"
private const val ROLE_SHOP_REGISTRANT = ShopRegistrationService.ROLE

fun main() {
    val config = ServerConfig.fromEnv()
    println(
        "Track: ${config.track} publicApi=${config.publicApiBaseUrl} " +
            "mongoHost=${config.mongoHost} firebase=${config.firebaseProjectId}",
    )
    if (config.devAuth) {
        println("WARN: AUTH_DEV_MODE is enabled")
    }
    if (config.track == "prod" && config.razorpayKeyId.startsWith("rzp_test")) {
        println("WARN: production is using Razorpay test keys. Update RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET in the server env file.")
    }
    if (config.track == "prod" && !config.cashfreeEnv.equals("production", ignoreCase = true)) {
        println("WARN: CASHFREE_ENV=${config.cashfreeEnv}. Set live Cashfree keys and CASHFREE_ENV=production in the server env file before charging customers.")
    }
    val storage = AssetStorageFactory.create(config)
    val assetRefs = AssetRefs(storage, config.legacyAssetBaseUrls)
    println("Asset storage: ${storage.description}")
    val security = Security(config)
    val mongo = connectMongo(config, security)
    Runtime.getRuntime().addShutdownHook(Thread { mongo.client.close() })
    val migrated = AssetKeyMigration(mongo.db, assetRefs).run()
    if (migrated > 0) println("Asset refs: normalized $migrated documents to storage keys")
    val messages = MessageCatalog(mongo)
    val push = PushService(config, mongo, messages)
    println(if (push.enabled) "Push: FCM HTTP v1 enabled (${push.projectId})" else "Push: disabled (set FCM_SERVICE_ACCOUNT_FILE or FCM_SERVICE_ACCOUNT_JSON)")
    push.probe()
    val assetJanitor = org.bhargav.jansho.server.storage.AssetJanitor(mongo, storage, assetRefs)
    val store = AppStore(config, security, mongo, storage, assetRefs, push, assetJanitor)
    val support = SupportService(mongo, assetRefs, push)
    val credit = org.bhargav.jansho.server.service.CreditService(mongo, assetRefs, store.repayGateway(), assetJanitor)
    store.onRepaymentWebhook = credit::onGatewayWebhook
    val registration = ShopRegistrationService(mongo, security, store, push, SmsGateway(config))
    val engagement = EngagementService(mongo, push, assetJanitor)
    val sponsor = org.bhargav.jansho.server.service.SponsorService(mongo, security)

    embeddedServer(Netty, port = config.port, host = "0.0.0.0") {
        // CORS first so preflight + error responses always include ACAO (web localhost → API).
        install(CORS) {
            allowMethod(HttpMethod.Options)
            allowMethod(HttpMethod.Get)
            allowMethod(HttpMethod.Post)
            allowMethod(HttpMethod.Put)
            allowMethod(HttpMethod.Patch)
            allowMethod(HttpMethod.Delete)
            allowHeader(HttpHeaders.Authorization)
            allowHeader(HttpHeaders.ContentType)
            allowHeader(HttpHeaders.Accept)
            allowHeader(RequestLanguage.HEADER)
            allowNonSimpleContentTypes = true
            anyHost()
            maxAgeInSeconds = 86_400
        }
        // Store uses the blocking Mongo driver; keep Netty's small call group free for I/O.
        intercept(ApplicationCallPipeline.Setup) {
            withContext(Dispatchers.IO + RequestLanguage.element(context.request.headers[RequestLanguage.HEADER])) { proceed() }
        }
        install(Compression) {
            gzip { priority = 1.0; minimumSize(1024) }
            deflate { priority = 0.9; minimumSize(1024) }
        }
        install(CallLogging) { level = Level.DEBUG }
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false; isLenient = true })
        }
        install(WebSockets)
        install(StatusPages) {
            exception<org.bhargav.jansho.server.service.OtpException> { call, cause ->
                cause.retryAfterSec?.let { call.response.headers.append("Retry-After", it.toString()) }
                call.respond(
                    HttpStatusCode.fromValue(cause.status),
                    ApiErrorBody(messages.localize(cause.message ?: "OTP error"), cause.code),
                )
            }
            exception<org.bhargav.jansho.server.security.LoginLockedException> { call, cause ->
                call.response.headers.append("Retry-After", cause.retryAfterSec.toString())
                call.respond(
                    HttpStatusCode.TooManyRequests,
                    ApiErrorBody(messages.localize(cause.message ?: "Too many failed login attempts"), LOGIN_LOCKED_CODE),
                )
            }
            exception<org.bhargav.jansho.server.service.ShopRegistrationException> { call, cause ->
                val status = if (cause.code == ShopRegistrationService.CODE_ALREADY_REGISTERED) HttpStatusCode.Conflict else HttpStatusCode.BadRequest
                call.respond(status, ApiErrorBody(messages.localize(cause.message ?: "Registration failed"), cause.code))
            }
            exception<io.ktor.server.plugins.BadRequestException> { call, cause ->
                call.respond(HttpStatusCode.BadRequest, ApiErrorBody(messages.localize(cause.message ?: "Invalid request body")))
            }
            exception<IllegalStateException> { call, cause ->
                val message = cause.message ?: "Bad request"
                val status = when {
                    message.contains("Invalid credentials") || message.contains("Invalid OTP") -> HttpStatusCode.Unauthorized
                    message.startsWith("Forbidden") -> HttpStatusCode.Forbidden
                    else -> HttpStatusCode.BadRequest
                }
                call.respond(status, ApiErrorBody(messages.localize(message)))
            }
            exception<IllegalArgumentException> { call, cause ->
                call.respond(HttpStatusCode.BadRequest, ApiErrorBody(messages.localize(cause.message ?: "Bad request")))
            }
            exception<Throwable> { call, cause ->
                val message = cause.message ?: "Server error"
                val status = when {
                    message.contains("Unauthorized") -> HttpStatusCode.Unauthorized
                    message.contains("Forbidden") -> HttpStatusCode.Forbidden
                    message.contains("not found", ignoreCase = true) -> HttpStatusCode.NotFound
                    message.contains("Invalid credentials") -> HttpStatusCode.Unauthorized
                    else -> HttpStatusCode.InternalServerError
                }
                call.respond(status, ApiErrorBody(messages.localize(message)))
            }
        }
        install(Authentication) {
            jwt("auth-jwt") {
                verifier(security.verifier())
                validate { credential ->
                    val role = credential.payload.getClaim("role").asString()
                    // Onboarding tokens only open the /shop-register endpoints.
                    if (role.isNullOrBlank() || role == ROLE_SHOP_REGISTRANT) null
                    else io.ktor.server.auth.jwt.JWTPrincipal(credential.payload)
                }
                challenge { _, _ ->
                    call.respond(HttpStatusCode.Unauthorized, ApiErrorBody(messages.localize("Token missing or invalid")))
                }
            }
            jwt("auth-registrant") {
                verifier(security.verifier())
                validate { credential ->
                    if (credential.payload.getClaim("role").asString() != ROLE_SHOP_REGISTRANT) null
                    else io.ktor.server.auth.jwt.JWTPrincipal(credential.payload)
                }
                challenge { _, _ ->
                    call.respond(HttpStatusCode.Unauthorized, ApiErrorBody(messages.localize("Token missing or invalid")))
                }
            }
        }
        routing {
            apiRoutes(config, store, push, support, credit, messages, engagement, sponsor)
            shopRegistrationRoutes(registration, store)
        }
        launch(Dispatchers.IO) {
            var lastAccountPurge = 0L
            var lastRegistrationReminder = 0L
            var lastUdhaarReminder = 0L
            while (isActive) {
                if (System.currentTimeMillis() - lastUdhaarReminder >= UDHAAR_REMINDER_INTERVAL_MS) {
                    lastUdhaarReminder = System.currentTimeMillis()
                    runCatching { credit.sendAutoReminders(push) }
                        .onSuccess { if (it > 0) println("Udhaar: sent $it automatic reminders") }
                        .onFailure { println("Udhaar reminder sweep failed: ${it.message}") }
                    runCatching { store.retryFailedRefunds() }
                        .onSuccess { if (it > 0) println("Refunds: retried $it failed gateway refunds") }
                        .onFailure { println("Refund retry sweep failed: ${it.message}") }
                }
                if (System.currentTimeMillis() - lastRegistrationReminder >= REGISTRATION_REMINDER_INTERVAL_MS) {
                    lastRegistrationReminder = System.currentTimeMillis()
                    runCatching { registration.sendReminders() }
                        .onSuccess { if (it > 0) println("Shop registration: sent $it reminders") }
                        .onFailure { println("Registration reminder sweep failed: ${it.message}") }
                }
                if (System.currentTimeMillis() - lastAccountPurge >= ACCOUNT_PURGE_INTERVAL_MS) {
                    lastAccountPurge = System.currentTimeMillis()
                    runCatching { store.purgeDeletedCustomers() }
                        .onSuccess { if (it > 0) println("Account deletion: purged $it customer accounts") }
                        .onFailure { println("Account purge failed: ${it.message}") }
                    runCatching { store.closeDeletedBusinessAccounts() }
                        .onSuccess { if (it > 0) println("Account deletion: closed $it shop/partner accounts") }
                        .onFailure { println("Business account close failed: ${it.message}") }
                }
                runCatching { store.cancelExpiredOnlineOrders() }
                    .onSuccess { if (it > 0) println("Online orders: auto-cancelled $it open orders after 24 hours") }
                    .onFailure { println("Online order auto-cancel failed: ${it.message}") }
                runCatching { store.expireStaleOffers() }
                    .onSuccess { if (it > 0) println("Delivery offers: expired $it unpicked offers") }
                    .onFailure { println("Delivery offer sweep failed: ${it.message}") }
                runCatching { store.expirePaymentIntents() }
                    .onFailure { println("Payment sweep failed: ${it.message}") }
                runCatching { credit.expireRepayments() }
                    .onFailure { println("Repayment sweep failed: ${it.message}") }
                runCatching { engagement.sweep() }
                    .onFailure { println("Engagement sweep failed: ${it.message}") }
                delay(OFFER_SWEEP_INTERVAL_MS)
            }
        }
    }.start(wait = true)
}
