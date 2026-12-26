package org.bhargav.jansho.server.service

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.mongodb.client.model.Filters.and
import com.mongodb.client.model.Filters.eq
import com.mongodb.client.model.Filters.`in`
import com.mongodb.client.model.Filters.ne
import com.mongodb.client.model.Filters.or
import com.mongodb.client.model.ReplaceOptions
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.bhargav.jansho.server.ServerConfig
import org.bhargav.jansho.server.db.DeviceTokenDoc
import org.bhargav.jansho.server.db.MongoApp
import org.bhargav.jansho.server.db.ShopUserDoc
import org.bhargav.jansho.server.dto.PushTestDevice
import org.bhargav.jansho.server.dto.PushTestResponse
import org.bhargav.jansho.server.i18n.MessageCatalog
import org.bhargav.jansho.server.i18n.RequestLanguage
import java.security.KeyFactory
import java.security.interfaces.RSAPrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.util.Date

private const val FCM_SCOPE = "https://www.googleapis.com/auth/firebase.messaging"
private const val DEFAULT_TOKEN_URI = "https://oauth2.googleapis.com/token"
private const val ACCESS_TOKEN_TTL_S = 3_600L
private const val ACCESS_TOKEN_REFRESH_MARGIN_MS = 120_000L
private const val PUSH_TTL = "3600s"
/** Must match Android `NotificationGateway` channel `jansho_default`. */
private const val ANDROID_CHANNEL_ID = "jansho_default"
/** Must match `AppConstants.Push.EVENT_REGISTRATION_REMINDER` in shared. */
private const val EVENT_REGISTRATION_REMINDER = "REGISTRATION_REMINDER"
/** Customer JWTs carry role `CUSTOMER`; `USER` kept for tokens registered by older builds. */
private val CUSTOMER_ROLES = listOf("CUSTOMER", "USER")

/** Payload contract shared with the app (`AppConstants.Push` in shared). */
private object PushContract {
    const val EVENT_ORDER_UPDATE = "ORDER_UPDATE"
    const val EVENT_DELIVERY_OFFER = "DELIVERY_OFFER"
    const val EVENT_PAYMENT_UPDATE = "PAYMENT_UPDATE"
    const val EVENT_PAYMENT_CONFIRM = "PAYMENT_CONFIRM"
    /** Followed by the intent status: PAYMENT_SUCCESS, PAYMENT_FAILED, PAYMENT_REFUNDED. */
    const val ALERT_PAYMENT_PREFIX = "PAYMENT_"
    const val ALERT_PAYMENT_CONFIRM = "PAYMENT_CONFIRM"
    const val ALERT_DELIVERY_OFFER = "DELIVERY_OFFER"
    const val ALERT_ORDER_NEW = "ORDER_NEW"
    const val ALERT_PARTNER_TIMEOUT = "PARTNER_TIMEOUT"
    const val ALERT_ACCEPTED = "ACCEPTED"
    const val ALERT_ON_THE_WAY = "ON_THE_WAY"
    const val ALERT_DELIVERED = "DELIVERED"
    const val ALERT_CANCELLED = "CANCELLED"
    const val ALERT_RETURNING = "RETURNING_TO_SHOP"
    const val ALERT_RETURNED = "RETURNED_TO_SHOP"
    const val ALERT_RETURN_VERIFY = "RETURN_VERIFY"
    const val ALERT_READY_FOR_PICKUP = "READY_FOR_PICKUP"
    const val KEY_PREFIX_STATUS = "ORDER_STATUS"
    const val EVENT_ISSUE_UPDATE = "ISSUE_UPDATE"
    const val ALERT_ISSUE_RESOLVED = "ISSUE_RESOLVED"
    const val EVENT_UDHAAR_REMINDER = "UDHAAR_REMINDER"
    const val EVENT_ENGAGEMENT = "ENGAGEMENT"
}

/** Snapshot of an order right after a status write, published to its shop and customer. */
data class OrderUpdate(
    val orderId: String,
    val shopId: String,
    val customerId: String?,
    val previousStatus: String?,
    val status: String,
    val shopName: String,
    val customerName: String,
    val partnerTimeout: Boolean = false,
    val readyForPickup: Boolean = false,
)

private class Alert(
    val kind: String,
    /** Same key replaces an earlier notification for this order/alert instead of stacking. */
    val key: String,
    /**
     * APNs alert text (iOS shows it when the app is closed); Android builds localized text itself.
     * English [MessageCatalog] templates, translated per device language with [bodyArgs] filled in.
     */
    val title: String,
    val body: String,
    val bodyArgs: List<Any> = emptyList(),
)

private class PushMessage(
    val orderId: String,
    val data: Map<String, String>,
    /** Null → silent data push that only refreshes open screens. */
    val alert: Alert?,
)

/**
 * FCM HTTP v1 sender. All sends are fire-and-forget on an IO scope so request latency is unaffected;
 * tokens FCM reports as unregistered are pruned.
 */
class PushService(
    config: ServerConfig,
    mongo: MongoApp,
    private val messages: MessageCatalog,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val expectedProjectId = config.firebaseProjectId
    private val tokenCol = mongo.db.getCollection<DeviceTokenDoc>("device_tokens")
    private val shopUserCol = mongo.db.getCollection<ShopUserDoc>("shop_users")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val account = parseServiceAccount(config.fcmServiceAccountJson)
    private val http = HttpClient(CIO) {
        install(HttpTimeout) {
            connectTimeoutMillis = 8_000
            requestTimeoutMillis = 12_000
            socketTimeoutMillis = 12_000
        }
    }
    private val tokenMutex = Mutex()
    @Volatile private var accessToken: String? = null
    @Volatile private var accessTokenExpiresAt: Long = 0

    val enabled: Boolean get() = account != null
    val projectId: String get() = account?.projectId.orEmpty()

    /**
     * Confirms the service account can call FCM HTTP v1. [enabled] only means the JSON parsed;
     * a CI key without `cloudmessaging.messages.create` still leaves every order push undelivered.
     */
    fun probe() {
        if (!enabled) return
        if (expectedProjectId.isNotBlank() && projectId != expectedProjectId) {
            println("FCM project mismatch: credentials=$projectId expected=$expectedProjectId")
        }
        scope.launch {
            val bearer = runCatching { oauthToken() }.getOrElse {
                println("FCM probe auth failed: ${it.message}")
                return@launch
            }
            val sa = account ?: return@launch
            val payload = """{"validate_only":true,"message":{"token":"jansho-fcm-probe","data":{"event":"PROBE"}}}"""
            runCatching {
                val response = http.post("https://fcm.googleapis.com/v1/projects/${sa.projectId}/messages:send") {
                    bearerAuth(bearer)
                    contentType(ContentType.Application.Json)
                    setBody(payload)
                }
                val text = response.bodyAsText()
                when {
                    response.status.value == 401 || response.status.value == 403 ||
                        text.contains("PERMISSION_DENIED") ||
                        text.contains("cloudmessaging.messages.create") ->
                        println("FCM probe failed: ${fcmError(response.status.value, text)}")
                    else ->
                        println("FCM probe: credentials can call messages:send (${response.status.value})")
                }
            }.onFailure { println("FCM probe error: ${it.message}") }
        }
    }

    fun register(
        token: String,
        principalId: String,
        role: String,
        shopId: String?,
        platform: String,
        deviceId: String? = null,
    ) {
        require(token.isNotBlank() && token.length <= 4_096) { "Invalid push token" }
        val device = deviceId?.takeIf { it.isNotBlank() }?.take(64)
        val resolvedShopId = shopId?.takeIf { it.isNotBlank() && it != "null" }
            ?: shopUserCol.find(eq("_id", principalId)).firstOrNull()?.shopId
        if (device != null) {
            tokenCol.deleteMany(and(eq("deviceId", device), ne("_id", token)))
        }
        tokenCol.replaceOne(
            eq("_id", token),
            DeviceTokenDoc(
                token = token,
                principalId = principalId,
                role = role,
                shopId = resolvedShopId,
                platform = platform.take(16),
                updatedAt = System.currentTimeMillis(),
                deviceId = device,
                language = RequestLanguage.current(),
            ),
            ReplaceOptions().upsert(true),
        )
        println("FCM registered role=$role shop=${!resolvedShopId.isNullOrBlank()} platform=${platform.take(16)}")
    }

    fun unregister(token: String) {
        if (token.isBlank()) return
        tokenCol.deleteOne(eq("_id", token))
    }

    fun unregisterPrincipal(principalId: String) {
        tokenCol.deleteMany(eq("principalId", principalId))
    }

    /**
     * Every order status change is pushed to the shop and the customer so open screens update without
     * polling. Only meaningful transitions carry a tray alert; the rest are silent data pushes.
     */
    fun orderUpdated(update: OrderUpdate) {
        if (!enabled) return
        val data = mapOf(
            "event" to PushContract.EVENT_ORDER_UPDATE,
            "orderId" to update.orderId,
            "status" to update.status,
            "shopName" to update.shopName,
            "customerName" to update.customerName,
        )
        send(
            shopTokenFilter(update.shopId),
            PushMessage(update.orderId, data, shopAlert(update)),
        )
        if (!update.customerId.isNullOrBlank() && update.previousStatus != null) {
            send(
                and(`in`("role", CUSTOMER_ROLES), eq("principalId", update.customerId)),
                PushMessage(update.orderId, data, customerAlert(update)),
            )
        }
    }

    /** New job offer for nearby online partners; reaches them when the app is backgrounded or killed. */
    fun deliveryOffer(
        partnerIds: List<String>,
        offerId: String,
        orderId: String,
        shopName: String,
        payoutInr: Double,
    ) {
        if (!enabled || partnerIds.isEmpty()) return
        val payout = payoutInr.toInt().toString()
        val data = mapOf(
            "event" to PushContract.EVENT_DELIVERY_OFFER,
            "orderId" to orderId,
            "offerId" to offerId,
            "shopName" to shopName,
            "payout" to payout,
        )
        val alert = Alert(
            kind = PushContract.ALERT_DELIVERY_OFFER,
            key = "${PushContract.ALERT_DELIVERY_OFFER}:$offerId",
            title = "New delivery job",
            body = "{0} · ₹{1}",
            bodyArgs = listOf(shopName, payout),
        )
        send(
            and(eq("role", "PARTNER"), `in`("principalId", partnerIds)),
            PushMessage(orderId, data, alert),
        )
    }

    /**
     * Payment transaction [intentId] changed. SUCCESS / FAILED / REFUNDED raise a tray alert for the customer
     * (tap opens the payment screen); PENDING is silent and only refreshes an open screen.
     */
    fun paymentResult(
        customerId: String,
        intentId: String,
        orderId: String,
        status: String,
        shopName: String,
        amountInr: Double,
    ) {
        if (!enabled) return
        val amount = "₹" + String.format(java.util.Locale.US, "%.2f", amountInr)
        val data = mapOf(
            "event" to PushContract.EVENT_PAYMENT_UPDATE,
            "intentId" to intentId,
            "orderId" to orderId,
            "status" to status,
            "shopName" to shopName,
            "amount" to amount,
        )
        val text = when (status) {
            "SUCCESS" -> Triple("Payment successful", "{0} paid to {1}. Order {2} is placed.", listOf(amount, shopName, orderId))
            "FAILED" -> Triple("Payment failed", "{0} to {1} was not received. Tap to retry.", listOf(amount, shopName))
            "REFUNDED" -> Triple("Payment refunded", "Order {0} could not be placed; {1} is being refunded.", listOf(orderId, amount))
            else -> null
        }
        val alert = text?.let { (title, body, args) ->
            Alert(PushContract.ALERT_PAYMENT_PREFIX + status, "${PushContract.EVENT_PAYMENT_UPDATE}:$intentId", title, body, args)
        }
        send(and(`in`("role", CUSTOMER_ROLES), eq("principalId", customerId)), PushMessage(intentId, data, alert))
    }

    /** DIRECT_UPI money goes straight to the shop, so the shop must confirm it arrived. */
    fun paymentToConfirm(shopId: String, intentId: String, customerName: String, amountInr: Double, utr: String?) {
        if (!enabled) return
        val amount = "₹" + String.format(java.util.Locale.US, "%.2f", amountInr)
        val data = mapOf(
            "event" to PushContract.EVENT_PAYMENT_CONFIRM,
            "intentId" to intentId,
            "orderId" to intentId,
            "amount" to amount,
            "customerName" to customerName,
        )
        val payer = customerName.ifBlank { "a customer" }
        val alert = Alert(
            PushContract.ALERT_PAYMENT_CONFIRM,
            "${PushContract.ALERT_PAYMENT_CONFIRM}:$intentId",
            "Check UPI payment",
            if (utr.isNullOrBlank()) {
                "{0} from {1} ({2}). Confirm once it reaches your bank."
            } else {
                "{0} from {1} ({2}). UTR {3}. Confirm once it reaches your bank."
            },
            listOfNotNull(amount, payer, intentId, utr?.takeIf { it.isNotBlank() }),
        )
        send(shopTokenFilter(shopId), PushMessage(intentId, data, alert))
    }

    /** Automatic udhaar reminder to a borrower who uses the customer app. */
    fun udhaarReminder(customerId: String, shopId: String, shopName: String, amountLabel: String) {
        if (!enabled) return
        val data = mapOf(
            "event" to PushContract.EVENT_UDHAAR_REMINDER,
            "shopId" to shopId,
            "shopName" to shopName,
            "amount" to amountLabel,
        )
        val alert = Alert(
            kind = PushContract.EVENT_UDHAAR_REMINDER,
            key = "${PushContract.EVENT_UDHAAR_REMINDER}:$shopId",
            title = "Udhaar payment due",
            body = "{0} is due at {1}. Tap to pay.",
            bodyArgs = listOf(amountLabel, shopName),
        )
        send(and(`in`("role", CUSTOMER_ROLES), eq("principalId", customerId)), PushMessage(shopId, data, alert))
    }

    /** Tells the reporter (any app) that Master marked their issue fixed, and in which build. */
    fun issueResolved(reporterId: String, issueId: String, featureLabel: String, fixedInVersion: String) {
        if (!enabled) return
        val data = mapOf(
            "event" to PushContract.EVENT_ISSUE_UPDATE,
            "issueId" to issueId,
            "feature" to featureLabel,
            "fixedIn" to fixedInVersion,
        )
        val body = if (fixedInVersion.isBlank()) {
            "Your reported issue ({0}) is fixed."
        } else {
            "Your reported issue ({0}) is fixed in version {1}. Please update the app."
        }
        val alert = Alert(
            kind = PushContract.ALERT_ISSUE_RESOLVED,
            key = "${PushContract.ALERT_ISSUE_RESOLVED}:$issueId",
            title = "Issue resolved",
            body = body,
            bodyArgs = listOf(featureLabel, fixedInVersion),
        )
        send(eq("principalId", reporterId), PushMessage(issueId, data, alert))
    }

    /**
     * Retention / campaign alert. Returns how many device tokens matched [filter].
     * [kind] `CAMPAIGN` sends the master-authored title and body; cart and onboarding kinds are localized in the app.
     */
    fun engagement(
        filter: org.bson.conversions.Bson,
        kind: String,
        key: String,
        title: String,
        body: String,
        target: String,
        refId: String,
        imageUrl: String,
    ): Int {
        if (!enabled) return 0
        val data = buildMap {
            put("event", PushContract.EVENT_ENGAGEMENT)
            put("target", target)
            put("shopId", refId)
            put("imageUrl", imageUrl)
            if (kind == "CAMPAIGN") {
                put("title", title)
                put("body", body)
            }
        }
        val alert = Alert(kind, key, title, body)
        val tokens = runCatching { tokenCol.find(filter).toList() }.getOrDefault(emptyList())
        if (tokens.isEmpty()) return 0
        send(filter, PushMessage(refId.ifBlank { key }, data, alert))
        return tokens.size
    }

    /** Nudges an owner who left shop onboarding unfinished; [token] belongs to a device without a session. */
    fun registrationReminder(token: String, phone: String) {
        if (!enabled || token.isBlank()) return
        val data = mapOf("event" to EVENT_REGISTRATION_REMINDER)
        val alert = Alert(
            kind = EVENT_REGISTRATION_REMINDER,
            key = "$EVENT_REGISTRATION_REMINDER:$phone",
            title = "Finish registering your shop",
            body = "Your Jansho shop registration is almost done. Open the app to continue.",
        )
        scope.launch {
            val bearer = runCatching { oauthToken() }.getOrElse {
                println("FCM auth failed: ${it.message}")
                return@launch
            }
            sendOne(bearer, token, PushMessage(phone, data, alert).localized(RequestLanguage.ENGLISH)).result
        }
    }

    private fun shopAlert(u: OrderUpdate): Alert? {
        val short = u.orderId.takeLast(6)
        return when {
            u.partnerTimeout -> Alert(
                kind = PushContract.ALERT_PARTNER_TIMEOUT,
                key = "${PushContract.ALERT_PARTNER_TIMEOUT}:${u.orderId}",
                title = "No delivery partner found",
                body = "No partner accepted order {0} in 5 minutes. Request a delivery partner again.",
                bodyArgs = listOf(short),
            )
            u.status == "RECEIVED" && u.previousStatus == null -> Alert(
                kind = PushContract.ALERT_ORDER_NEW,
                key = "${PushContract.ALERT_ORDER_NEW}:${u.orderId}",
                title = "New online order",
                body = "Order {0} from {1}",
                bodyArgs = listOf(short, u.customerName.ifBlank { u.orderId }),
            )
            u.status == "RETURNING_TO_SHOP" && u.previousStatus != u.status -> Alert(
                kind = PushContract.ALERT_RETURN_VERIFY,
                key = "${PushContract.ALERT_RETURN_VERIFY}:${u.orderId}",
                title = "Order coming back",
                body = "Order {0} could not be delivered. Verify the parcel and accept the return.",
                bodyArgs = listOf(short),
            )
            else -> null
        }
    }

    private fun customerAlert(u: OrderUpdate): Alert? {
        val shop = u.shopName
        if (u.readyForPickup) {
            val kind = PushContract.ALERT_READY_FOR_PICKUP
            return Alert(
                kind,
                "${PushContract.KEY_PREFIX_STATUS}:${u.orderId}:$kind",
                "Ready to collect",
                "Your order at {0} is ready. Show your OTP at the counter to collect it.",
                listOf(shop),
            )
        }
        if (u.previousStatus == u.status) return null
        val (kind, text) = when (u.status) {
            "ACCEPTED" -> if (u.previousStatus == "RECEIVED") {
                PushContract.ALERT_ACCEPTED to ("Order accepted" to "{0} is preparing your order.")
            } else {
                return null
            }
            "ON_THE_WAY" -> PushContract.ALERT_ON_THE_WAY to ("On the way" to "Your order from {0} is on the way.")
            "DELIVERED" -> PushContract.ALERT_DELIVERED to ("Delivered" to "Order from {0} was delivered.")
            "CANCELLED", "REJECTED" ->
                PushContract.ALERT_CANCELLED to ("Order cancelled" to "Your order from {0} was cancelled.")
            "RETURNING_TO_SHOP" -> PushContract.ALERT_RETURNING to
                ("Delivery unsuccessful" to "We couldn't reach you, so your order is going back to {0}.")
            "RETURNED_TO_SHOP" -> PushContract.ALERT_RETURNED to
                ("Order returned to shop" to "Your order has been returned to {0}. Please collect it from there.")
            else -> return null
        }
        return Alert(kind, "${PushContract.KEY_PREFIX_STATUS}:${u.orderId}:$kind", text.first, text.second, listOf(shop))
    }

    private fun shopTokenFilter(shopId: String): org.bson.conversions.Bson {
        val staffIds = runCatching {
            shopUserCol.find(eq("shopId", shopId)).toList().map { it.id }
        }.getOrDefault(emptyList())
        val byShop = and(eq("role", "SHOP"), eq("shopId", shopId))
        return if (staffIds.isEmpty()) byShop
        else or(byShop, and(eq("role", "SHOP"), `in`("principalId", staffIds)))
    }

    private fun send(filter: org.bson.conversions.Bson, message: PushMessage) {
        if (!enabled) {
            println("FCM skipped: push is disabled")
            return
        }
        scope.launch {
            val tokens = runCatching { tokenCol.find(filter).toList() }.onFailure {
                println("FCM token lookup failed: ${it.message}")
            }.getOrDefault(emptyList())
            if (tokens.isEmpty()) {
                println("FCM: no device tokens matched this event")
                return@launch
            }
            println("FCM: sending to ${tokens.size} device(s)")
            val bearer = runCatching { oauthToken() }.getOrElse {
                println("FCM auth failed: ${it.message}")
                return@launch
            }
            var sent = 0
            val dead = tokens.filter { doc ->
                when (sendOne(bearer, doc.token, message.localized(doc.language)).result) {
                    SendResult.OK -> {
                        sent++
                        false
                    }
                    SendResult.DEAD_TOKEN -> true
                    SendResult.FAILED -> false
                }
            }
            println("FCM: sent $sent/${tokens.size}")
            if (dead.isNotEmpty()) runCatching { tokenCol.deleteMany(`in`("_id", dead.map { it.token })) }
        }
    }

    private fun PushMessage.localized(language: String): PushMessage {
        val lang = RequestLanguage.normalize(language)
        val alert = alert ?: return this
        val args = alert.bodyArgs.map { messages.localize(it.toString(), lang) }.toTypedArray()
        return PushMessage(
            orderId,
            data,
            Alert(alert.kind, alert.key, messages.format(alert.title, lang), messages.format(alert.body, lang, *args)),
        )
    }

    /**
     * Sends a tray alert to every device registered for [principalId] and waits for FCM.
     * Used by `POST /push/test` so a caller can see token match, send counts, and the FCM error.
     */
    suspend fun sendTest(principalId: String, title: String?, body: String?): PushTestResponse {
        val devices = runCatching { tokenCol.find(eq("principalId", principalId)).toList() }
            .getOrDefault(emptyList())
        val listed = devices.map { PushTestDevice(it.role, it.platform, !it.shopId.isNullOrBlank()) }
        if (!enabled) {
            return PushTestResponse(false, false, projectId, devices.size, 0, 0, 0, listed, "FCM is not configured")
        }
        if (devices.isEmpty()) {
            return PushTestResponse(false, true, projectId, 0, 0, 0, 0, listed, "No device tokens registered for this login")
        }
        val bearer = runCatching { oauthToken() }.getOrElse {
            return PushTestResponse(false, true, projectId, devices.size, 0, devices.size, 0, listed, "FCM auth failed: ${it.message}")
        }
        val alertTitle = title?.trim()?.takeIf { it.isNotEmpty() } ?: "Jansho test"
        val alertBody = body?.trim()?.takeIf { it.isNotEmpty() } ?: "Server push reached this device."
        val data = mapOf("event" to "PUSH_TEST")
        var sent = 0
        var failed = 0
        var dead = 0
        var lastError: String? = null
        val deadTokens = mutableListOf<String>()
        for (doc in devices) {
            val message = PushMessage(
                "push-test",
                data,
                Alert("PUSH_TEST", "PUSH_TEST:$principalId", alertTitle, alertBody),
            ).localized(doc.language)
            val outcome = sendOne(bearer, doc.token, message)
            when (outcome.result) {
                SendResult.OK -> sent++
                SendResult.DEAD_TOKEN -> {
                    dead++
                    deadTokens += doc.token
                    lastError = outcome.error
                }
                SendResult.FAILED -> {
                    failed++
                    lastError = outcome.error
                }
            }
        }
        if (deadTokens.isNotEmpty()) runCatching { tokenCol.deleteMany(`in`("_id", deadTokens)) }
        println("FCM test: sent $sent/${devices.size} failed=$failed dead=$dead")
        return PushTestResponse(
            ok = sent > 0 && failed == 0 && dead == 0,
            enabled = true,
            projectId = projectId,
            tokens = devices.size,
            sent = sent,
            failed = failed,
            dead = dead,
            devices = listed,
            error = lastError,
        )
    }

    private enum class SendResult { OK, DEAD_TOKEN, FAILED }

    private data class SendOutcome(val result: SendResult, val error: String? = null)

    private suspend fun sendOne(bearer: String, token: String, message: PushMessage): SendOutcome {
        val sa = account ?: return SendOutcome(SendResult.FAILED, "FCM is not configured")
        val alert = message.alert
        val collapse = (alert?.key ?: "${PushContract.EVENT_ORDER_UPDATE}:${message.orderId}").take(64)
        val payload = buildJsonObject {
            putJsonObject("message") {
                put("token", token)
                putJsonObject("data") {
                    message.data.forEach { (k, v) -> put(k, v) }
                    if (alert != null) {
                        put("alert", alert.kind)
                        put("key", alert.key)
                    }
                }
                // Campaign tests proved the phones can show FCM tray alerts. Data-only order pushes
                // never used that OS path, so backgrounded apps stayed silent. Alert pushes now carry
                // the same notification tray payload; data still updates open screens in the foreground.
                if (alert != null) {
                    putJsonObject("notification") {
                        put("title", alert.title)
                        put("body", alert.body)
                    }
                }
                putJsonObject("android") {
                    put("priority", "HIGH")
                    put("ttl", PUSH_TTL)
                    put("collapse_key", collapse)
                    if (alert != null) {
                        putJsonObject("notification") {
                            put("channel_id", ANDROID_CHANNEL_ID)
                            put("sound", "default")
                            put("notification_priority", "PRIORITY_HIGH")
                        }
                    }
                }
                putJsonObject("apns") {
                    putJsonObject("headers") {
                        if (alert != null) {
                            put("apns-push-type", "alert")
                            put("apns-priority", "10")
                            put("apns-collapse-id", collapse)
                        } else {
                            put("apns-push-type", "background")
                            put("apns-priority", "10")
                        }
                    }
                    putJsonObject("payload") {
                        putJsonObject("aps") {
                            if (alert != null) {
                                putJsonObject("alert") {
                                    put("title", alert.title)
                                    put("body", alert.body)
                                }
                                put("sound", "default")
                            }
                            put("content-available", 1)
                        }
                    }
                }
            }
        }
        return runCatching {
            val response = http.post("https://fcm.googleapis.com/v1/projects/${sa.projectId}/messages:send") {
                bearerAuth(bearer)
                contentType(ContentType.Application.Json)
                setBody(payload.toString())
            }
            when {
                response.status.isSuccess() -> SendOutcome(SendResult.OK)
                else -> {
                    val text = response.bodyAsText()
                    val dead = response.status.value == 404 || text.contains("UNREGISTERED")
                    val error = fcmError(response.status.value, text)
                    if (!dead) println("FCM send failed: $error")
                    SendOutcome(if (dead) SendResult.DEAD_TOKEN else SendResult.FAILED, error)
                }
            }
        }.getOrElse {
            println("FCM send error: ${it.message}")
            SendOutcome(SendResult.FAILED, it.message)
        }
    }

    /** Status + FCM error code/message only; strips long token-like strings. */
    private fun fcmError(status: Int, body: String): String {
        val err = runCatching { json.parseToJsonElement(body).jsonObject["error"]?.jsonObject }.getOrNull()
        val code = err?.get("status")?.jsonPrimitive?.content
        val message = err?.get("message")?.jsonPrimitive?.content
            ?.replace(Regex("[A-Za-z0-9_:-]{40,}"), "[redacted]")
            ?.take(180)
        return listOfNotNull("HTTP $status", code, message).joinToString(" ")
    }

    private suspend fun oauthToken(): String {
        val now = System.currentTimeMillis()
        accessToken?.takeIf { now < accessTokenExpiresAt - ACCESS_TOKEN_REFRESH_MARGIN_MS }?.let { return it }
        return tokenMutex.withLock {
            accessToken?.takeIf { System.currentTimeMillis() < accessTokenExpiresAt - ACCESS_TOKEN_REFRESH_MARGIN_MS }
                ?.let { return@withLock it }
            val sa = account ?: error("FCM not configured")
            val issued = System.currentTimeMillis()
            val assertion = JWT.create()
                .withIssuer(sa.clientEmail)
                .withAudience(sa.tokenUri)
                .withClaim("scope", FCM_SCOPE)
                .withIssuedAt(Date(issued))
                .withExpiresAt(Date(issued + ACCESS_TOKEN_TTL_S * 1_000))
                .sign(Algorithm.RSA256(null, sa.privateKey))
            val response = http.submitForm(
                url = sa.tokenUri,
                formParameters = parameters {
                    append("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer")
                    append("assertion", assertion)
                },
            )
            val text = response.bodyAsText()
            check(response.status.isSuccess()) { "token endpoint ${response.status.value}: ${text.take(200)}" }
            val obj = json.parseToJsonElement(text).jsonObject
            val token = obj["access_token"]?.jsonPrimitive?.content ?: error("No access_token")
            val expiresIn = obj["expires_in"]?.jsonPrimitive?.long ?: ACCESS_TOKEN_TTL_S
            accessToken = token
            accessTokenExpiresAt = issued + expiresIn * 1_000
            token
        }
    }

    private class ServiceAccount(
        val projectId: String,
        val clientEmail: String,
        val tokenUri: String,
        val privateKey: RSAPrivateKey,
    )

    private fun parseServiceAccount(raw: String): ServiceAccount? {
        if (raw.isBlank()) return null
        return runCatching {
            val obj = json.parseToJsonElement(raw.trim().trimStart('\uFEFF')).jsonObject
            val pem = obj.getValue("private_key").jsonPrimitive.content
            val der = Base64.getDecoder().decode(
                pem.replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replace("\\n", "")
                    .replace(Regex("\\s"), ""),
            )
            val key = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(der)) as RSAPrivateKey
            ServiceAccount(
                projectId = obj.getValue("project_id").jsonPrimitive.content,
                clientEmail = obj.getValue("client_email").jsonPrimitive.content,
                tokenUri = obj["token_uri"]?.jsonPrimitive?.content ?: DEFAULT_TOKEN_URI,
                privateKey = key,
            )
        }.onFailure { println("FCM service account invalid: ${it.message}") }.getOrNull()
    }
}
