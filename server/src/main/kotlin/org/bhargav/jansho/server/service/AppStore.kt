package org.bhargav.jansho.server.service

import com.mongodb.client.model.Filters.and
import com.mongodb.client.model.Filters.exists
import com.mongodb.client.model.Filters.eq
import com.mongodb.client.model.Filters.regex
import com.mongodb.client.model.Filters.elemMatch
import com.mongodb.client.model.Filters.gt
import com.mongodb.client.model.Filters.gte
import com.mongodb.client.model.Updates.inc
import com.mongodb.client.model.Filters.`in`
import com.mongodb.client.model.Filters.ne
import com.mongodb.client.model.Filters.nin
import com.mongodb.client.model.Filters.or
import com.mongodb.client.model.Filters.lt
import com.mongodb.client.model.Projections.exclude
import com.mongodb.client.model.Projections.include
import com.mongodb.client.model.ReplaceOptions
import com.mongodb.client.model.Sorts
import com.mongodb.client.model.Updates.combine
import com.mongodb.client.model.Updates.set
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.bson.Document
import org.bson.conversions.Bson
import org.bhargav.jansho.server.ServerConfig
import org.bhargav.jansho.server.db.AdminUserDoc
import org.bhargav.jansho.server.db.MasterLoginChallengeDoc
import org.bhargav.jansho.server.db.CategoryDoc
import org.bhargav.jansho.server.db.CategoryPriorityDoc
import org.bhargav.jansho.server.dto.CategoryTranslationRequest
import org.bhargav.jansho.server.dto.ProductFieldsTranslationRequest
import org.bhargav.jansho.server.dto.ProductTranslationsRequest
import org.bhargav.jansho.server.dto.ProductTranslationsResult
import org.bhargav.jansho.server.i18n.RequestLanguage
import org.bhargav.jansho.server.i18n.localized
import org.bhargav.jansho.server.dto.ShopCategoryOrderDto
import org.bhargav.jansho.server.dto.ShopCategoryOrderItemDto
import org.bhargav.jansho.server.dto.OtpConfigResponse
import org.bhargav.jansho.server.dto.UsernameAvailabilityDto
import org.bhargav.jansho.server.dto.AccountDeletionDto
import org.bhargav.jansho.server.dto.PAYMENT_FLOW_INTENT
import org.bhargav.jansho.server.security.OtpAppProof
import org.bhargav.jansho.server.db.CustomerAddressDoc
import org.bhargav.jansho.server.db.CustomerDoc
import org.bhargav.jansho.server.db.DeliveryOfferDoc
import org.bhargav.jansho.server.db.MasterProductDoc
import org.bhargav.jansho.server.db.ProductVariantDoc
import org.bhargav.jansho.server.db.MongoApp
import org.bhargav.jansho.server.db.OfferDoc
import org.bhargav.jansho.server.db.CustomerRatingDoc
import org.bhargav.jansho.server.db.OrderDoc
import org.bhargav.jansho.server.db.OtpDoc
import org.bhargav.jansho.server.db.PartnerDoc
import org.bhargav.jansho.server.db.PlatformSettingsDoc
import org.bhargav.jansho.server.dto.PlatformSettingsDto
import org.bhargav.jansho.server.dto.ProductOfferDto
import org.bhargav.jansho.server.db.ProductDoc
import org.bhargav.jansho.server.db.ShopDoc
import org.bhargav.jansho.server.db.ShopFeaturesDoc
import org.bhargav.jansho.server.db.ShopHoursDayDoc
import org.bhargav.jansho.server.db.ShopTypeDoc
import org.bhargav.jansho.server.db.ShopUserDoc
import org.bhargav.jansho.server.db.ShopPartnerDoc
import org.bhargav.jansho.server.dto.ShopPartnerDto
import org.bhargav.jansho.server.dto.ShopPartnerRequest
import org.bhargav.jansho.server.dto.ShopPartnerLedgerEntryDto
import org.bhargav.jansho.server.dto.ShopPartnerLedgerDto
import org.bhargav.jansho.server.dto.ShopPartnerPayoutRequest
import org.bhargav.jansho.server.dto.ShopPartnerUpdateRequest
import org.bhargav.jansho.server.db.ShopVisitDoc
import org.bhargav.jansho.server.db.TxnDoc
import org.bhargav.jansho.server.dto.AdminShopPatch
import org.bhargav.jansho.server.dto.ShopOfferDto
import org.bhargav.jansho.server.dto.ShopProfileDto
import org.bhargav.jansho.server.dto.ShopStaffDto
import org.bhargav.jansho.server.dto.ShopStaffUpsert
import org.bhargav.jansho.server.dto.VisitorStatsDto
import org.bhargav.jansho.server.dto.AdminChartPointDto
import org.bhargav.jansho.server.dto.AdminDashboardDto
import org.bhargav.jansho.server.dto.AdminPartnerDetailDto
import org.bhargav.jansho.server.dto.AdminPartnerDto
import org.bhargav.jansho.server.dto.AdminShopDetailDto
import org.bhargav.jansho.server.dto.AdminShopDto
import org.bhargav.jansho.server.dto.UdhaarReminderDto
import org.bhargav.jansho.server.dto.UdhaarReminderPatch
import org.bhargav.jansho.server.dto.AdminTxnDto
import org.bhargav.jansho.server.dto.AdminTxnSummaryDto
import org.bhargav.jansho.server.dto.AdminUserDetailDto
import org.bhargav.jansho.server.dto.AdminUserDto
import org.bhargav.jansho.server.dto.CreateRazorpayRequest
import org.bhargav.jansho.server.payment.CashfreeGateway
import org.bhargav.jansho.server.payment.IntentStatus
import org.bhargav.jansho.server.payment.PaymentMethod
import org.bhargav.jansho.server.payment.PaymentMode
import org.bhargav.jansho.server.payment.SettlementStatus
import org.bhargav.jansho.server.db.PaymentAttemptDoc
import org.bhargav.jansho.server.db.PaymentIntentDoc
import org.bhargav.jansho.server.db.SettlementDoc
import org.bhargav.jansho.server.db.ShopBillingDoc
import org.bhargav.jansho.server.dto.BillingModel
import org.bhargav.jansho.server.dto.PaymentIntentDto
import com.mongodb.ErrorCategory
import com.mongodb.MongoWriteException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import org.bhargav.jansho.server.dto.CustomerDto
import org.bhargav.jansho.server.dto.DeliveryOfferDto
import org.bhargav.jansho.server.dto.MasterCategoryDto
import org.bhargav.jansho.server.dto.MasterCategoryUpsert
import org.bhargav.jansho.server.dto.MasterProductDto
import org.bhargav.jansho.server.dto.MasterProductUpsert
import org.bhargav.jansho.server.dto.ProductVariantDto
import org.bhargav.jansho.server.dto.MasterProductPageDto
import org.bhargav.jansho.server.dto.OfferDto
import org.bhargav.jansho.server.dto.CustomerRatingDto
import org.bhargav.jansho.server.dto.CustomerRatingPageDto
import org.bhargav.jansho.server.dto.OrderDto
import org.bhargav.jansho.server.dto.OrderPageDto
import org.bhargav.jansho.server.dto.OrderItemDto
import org.bhargav.jansho.server.dto.OtpSessionResponse
import org.bhargav.jansho.server.dto.PartnerDailyEarningDto
import org.bhargav.jansho.server.dto.ShopHoursDayDto
import org.bhargav.jansho.server.dto.PartnerDashboardDto
import org.bhargav.jansho.server.dto.PartnerEarningsDto
import org.bhargav.jansho.server.dto.PartnerProfileDto
import org.bhargav.jansho.server.dto.PartnerRegisterRequest
import org.bhargav.jansho.server.dto.PlaceOrderItemDto
import org.bhargav.jansho.server.dto.PlaceOrderRequest
import org.bhargav.jansho.server.dto.ProductDto
import org.bhargav.jansho.server.dto.FileLinkDto
import org.bhargav.jansho.server.dto.ProductImportErrorDto
import org.bhargav.jansho.server.dto.ProductImportReportDto
import org.bhargav.jansho.server.dto.CatalogSectionDto
import org.bhargav.jansho.server.dto.ProductDetailDto
import org.bhargav.jansho.server.dto.PricePointDto
import org.bhargav.jansho.server.db.PriceHistoryDoc
import org.bhargav.jansho.server.dto.ProductPageDto
import org.bhargav.jansho.server.dto.AddFromMasterRequest
import org.bhargav.jansho.server.dto.ShopProductEdit
import org.bhargav.jansho.server.dto.ShopStockSummaryDto
import org.bhargav.jansho.server.dto.StockUpdateRequest
import org.bhargav.jansho.server.dto.QuoteDto
import org.bhargav.jansho.server.dto.QuoteRequest
import org.bhargav.jansho.server.dto.RazorpayOrderDto
import org.bhargav.jansho.server.dto.SaveAddressRequest
import org.bhargav.jansho.server.dto.SavedAddressDto
import org.bhargav.jansho.server.dto.ShopDto
import org.bhargav.jansho.server.dto.ShopFeaturesDto
import org.bhargav.jansho.server.dto.ShopReviewDto
import org.bhargav.jansho.server.dto.ShopTypeDto
import org.bhargav.jansho.server.dto.ShopTypeUpsert
import org.bhargav.jansho.server.dto.OfflineOrderAck
import org.bhargav.jansho.server.dto.SyncPullResponse
import org.bhargav.jansho.server.dto.SyncPushRequest
import org.bhargav.jansho.server.dto.SyncPushResponse
import org.bhargav.jansho.server.dto.SyncOrdersPage
import org.bhargav.jansho.server.dto.ShopPaymentInfoDto
import org.bhargav.jansho.server.dto.PosLoginResponse
import org.bhargav.jansho.server.dto.PosPhoneOtpStatus
import org.bhargav.jansho.server.dto.PosMasterOtpChallengeDto
import org.bhargav.jansho.server.dto.TokenResponse
import org.bhargav.jansho.server.dto.TxnDto
import org.bhargav.jansho.server.dto.UploadResultDto
import org.bhargav.jansho.server.security.Security
import org.bhargav.jansho.server.storage.AssetJanitor
import org.bhargav.jansho.server.storage.AssetRefs
import org.bhargav.jansho.server.storage.AssetStorage
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import com.mongodb.client.model.Filters.lte
import com.mongodb.client.model.Updates.unset
import org.bhargav.jansho.server.dto.SpendItemDto
import org.bhargav.jansho.server.dto.SpendOrderDto
import org.bhargav.jansho.server.dto.SpendReportDto
import com.mongodb.client.model.Accumulators
import com.mongodb.client.model.Aggregates

private const val QUERY_MAX_MS = 8_000L
private val UPI_ID_REGEX = Regex("^[A-Za-z0-9._-]{2,256}@[A-Za-z][A-Za-z0-9.-]{1,63}$")
private const val PRICE_HISTORY_WINDOW_MS = 366L * 24 * 60 * 60 * 1000
private const val POS_SYNC_PAGE_MAX = 500
private const val MAX_CATALOG_PAGE_SIZE = 50
private const val DEFAULT_SHOP_CATEGORY = "GENERAL_GROCERY"
private val SHOP_CATEGORIES = setOf("FORTUNE_BRANDED", "GENERAL_GROCERY", "PUJA_SAMAGRI", "STANDARD_SPICES", "HIGH_VALUE_SPICES")
private const val DEFAULT_IMPORT_CATEGORY = "Uncategorized"
/** Catalog section/page key for shop products without a master category; must match the app's AppConstants. */
private const val UNCATEGORIZED_CATEGORY_ID = "uncategorized"
private const val CATEGORY_SORT_PRIORITY = "PRIORITY"
private const val CATEGORY_SORT_NAME = "NAME"
private const val EXPORT_LINK_TTL_MS = 10 * 60 * 1000L
private const val MAX_ORDER_PAGE_SIZE = 20
/** Self-service account deletion waits this long so the customer can change their mind. */
private const val ACCOUNT_DELETION_GRACE_MS = 2L * 24 * 60 * 60 * 1000
private const val DELETED_CUSTOMER_NAME = "Deleted user"
/** A pending deletion only runs once every order of the customer is in one of these states. */
private val ACCOUNT_PURGE_DONE_STATUSES = listOf("DELIVERED", "COMPLETED", "CANCELLED", "REJECTED", "DRAFT", "RETURNED_TO_SHOP")
private val SPEND_EXCLUDED_STATUSES = listOf("CANCELLED", "REJECTED", "DRAFT", "PAYMENT_PENDING")
private const val MAX_MASTER_PAGE_SIZE = 100
private const val HINDI = RequestLanguage.HINDI
/** Product name languages besides English; mirrors the app's `AppLanguage` codes. */
private val PRODUCT_LANGUAGES = RequestLanguage.TRANSLATED
private const val TOP_OFFERS_ON_CARD = 3
/** Shops are in India; delivery cutoffs are wall-clock times there regardless of server zone. */
private val SHOP_ZONE: java.time.ZoneId = java.time.ZoneId.of("Asia/Kolkata")
private const val VARIANT_PACK = "PACK"
private const val VARIANT_LOOSE = "LOOSE"
private const val VARIANT_BUNDLE = "BUNDLE"
private val VARIANT_SELL_MODES = setOf(VARIANT_PACK, VARIANT_LOOSE, VARIANT_BUNDLE)
private const val DEFAULT_LOOSE_STEP = 0.05
private const val QTY_EPSILON = 1e-6
private const val CAS_RETRIES = 5
private const val MAX_PAYMENT_WINDOW_MIN = 5
private const val MAX_RETURN_REASON = 200
private const val MAX_ROLE_TITLE = 40
private const val RETURN_REASON_UNREACHABLE = "CUSTOMER_UNREACHABLE"
/** Prepaid methods the server can refund back to the customer's original instrument. */
private val GATEWAY_METHODS = setOf(PaymentMethod.RAZORPAY, PaymentMethod.CASHFREE)
private const val REFUND_RETRY_WINDOW_MS = 7L * 24 * 60 * 60_000
/** DIRECT_UPI: a shop may still confirm a payment that arrived after the window, for this long. */
private const val LATE_CONFIRM_MS = 24 * 60 * 60_000L
private const val SHOP_INTENT_LIMIT = 50
/** `<intentId>_<attemptNo>`, as sent to Cashfree. */
private val GATEWAY_ORDER_ID = Regex("^[A-Za-z0-9]{1,45}_[0-9]{1,3}$")
/** Unpaid / failed checkouts stay in the customer's orders list this long. */
private const val CUSTOMER_INTENT_WINDOW_MS = 3L * 24 * 60 * 60_000
private const val CUSTOMER_INTENT_LIMIT = 20
private const val GATEWAY_POLL_AFTER_MS = 20_000L
private const val FAIL_NOT_RECEIVED = "PAYMENT_NOT_RECEIVED"
private const val FAIL_SHOP_NOT_RECEIVED = "SHOP_NOT_RECEIVED"
private const val FAIL_OUT_OF_STOCK = "OUT_OF_STOCK"
private const val NOTE_DUPLICATE = "DUPLICATE_PAYMENT"
private val UTR_STATUSES = setOf(IntentStatus.PENDING, IntentStatus.FAILED)
private val SETTLE_STATUSES = listOf("DELIVERED", "COMPLETED")
private const val MAX_SPLIT_ATTEMPTS = 5
private const val SPLIT_RETRY_MS = 2 * 60_000L
private const val SETTLEMENT_SCAN_MS = 10 * 60_000L
private const val SETTLEMENT_LOOKBACK_MS = 7 * 24 * 60 * 60_000L
private const val VENDOR_ID_MAX = 50
private const val MAX_SHOP_ORDER_LIMIT_INR = 100_000.0
private val LOOSE_UNITS = setOf("KG", "LITRE", "GRAM")
private const val PLATFORM_SETTINGS_ID = "global"
private const val PLATFORM_SETTINGS_CACHE_MS = 30_000L
/** Must stay below the user app's max search radius (50 km). */
private const val MAX_MIN_USER_SEARCH_RADIUS_KM = 49.0
private const val DEFAULT_MAP_LAT = 28.6139
private const val DEFAULT_MAP_LNG = 77.2090
private const val MIN_SHOP_PASSWORD = 4
private const val MAX_RIDER_PAYOUT_INR = 10_000.0
private const val MAX_PAYOUT_NOTE = 200
private const val MIN_ADMIN_PASSWORD = 6
private const val LOGIN_SCOPE_SHOP = "shop"
private const val LOGIN_SCOPE_ADMIN = "admin"
private const val POS_LOGIN_SHOP = "SHOP"
private const val POS_LOGIN_MASTER_PROOF = "MASTER_PROOF_REQUIRED"
private const val POS_PHONE_MASTER = "MASTER"
private const val POS_PHONE_SHOP = "SHOP"
private const val POS_PHONE_CHOICE = "CHOICE"
private const val POS_PHONE_REGISTER = "REGISTER"
private const val POS_PHONE_TICKET_MS = 10 * 60 * 1_000L
private const val APP_TOKEN_TTL_SECONDS = 7L * 24 * 60 * 60
/** Browser sessions (master console, POS web) are shorter-lived than the native apps. */
private const val WEB_TOKEN_TTL_SECONDS = 12L * 60 * 60
private const val DAY_MS = 86_400_000L
private val LOGIN_USERNAME_REGEX = Regex("^[a-z0-9._@-]{3,40}$")
private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

private fun PartnerDoc.hasGpsFix(): Boolean {
    val latitude = lat ?: return false
    val longitude = lng ?: return false
    return latitude != 0.0 || longitude != 0.0
}

class AppStore(
    private val config: ServerConfig,
    private val security: Security,
    mongo: MongoApp,
    storage: AssetStorage,
    private val assets: AssetRefs,
    private val push: PushService,
    private val assetJanitor: AssetJanitor,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val cashfree = CashfreeGateway(config)
    /** Receives Cashfree webhooks for udhaar repayment orders ([REPAY_GATEWAY_PREFIX]). */
    var onRepaymentWebhook: (suspend (String) -> Unit)? = null

    fun repayGateway() = RepayGateway(
        cashfree = cashfree,
        paymentMode = { platform().paymentMode },
        windowMs = { platform().paymentWindowMinutes.coerceIn(1, MAX_PAYMENT_WINDOW_MIN) * 60_000L },
        defaultShopUpi = config.defaultShopUpi,
    )
    private val sockets = ConcurrentHashMap<String, WebSocketSession>()
    private val posPhoneTickets = ConcurrentHashMap<String, PosPhoneTicket>()
    private val acceptLocks = ConcurrentHashMap<String, Any>()
    private val shopCol = mongo.db.getCollection<ShopDoc>("shops")
    private val shopUserCol = mongo.db.getCollection<ShopUserDoc>("shop_users")
    private val shopPartnerCol = mongo.db.getCollection<ShopPartnerDoc>("shop_partners")
    private val shopPartnerPayoutCol = mongo.db.getCollection<org.bhargav.jansho.server.db.ShopPartnerPayoutDoc>("shop_partner_payouts")
    private val customerCol = mongo.db.getCollection<CustomerDoc>("customers")
    private val partnerCol = mongo.db.getCollection<PartnerDoc>("partners")
    private val categoryCol = mongo.db.getCollection<CategoryDoc>("master_categories")
    private val masterProductCol = mongo.db.getCollection<MasterProductDoc>("master_products")
    private val shopTypeCol = mongo.db.getCollection<ShopTypeDoc>("master_shop_types")
    private val assetStore = AssetStore(storage)
    private val productCol = mongo.db.getCollection<ProductDoc>("products")
    private val priceHistoryCol = mongo.db.getCollection<PriceHistoryDoc>("price_history")
    private val offerCol = mongo.db.getCollection<OfferDoc>("offers")
    private val customerRatingCol = mongo.db.getCollection<CustomerRatingDoc>("customer_ratings")
    private val orderCol = mongo.db.getCollection<OrderDoc>("orders")
    /** Raw orders collection for id-only projections (OrderDoc codec rejects partial docs). */
    private val orderIdCol = mongo.db.getCollection<Document>("orders")
    private val txnCol = mongo.db.getCollection<TxnDoc>("transactions")
    private val intentCol = mongo.db.getCollection<PaymentIntentDoc>("payment_intents")
    private val settlementCol = mongo.db.getCollection<SettlementDoc>("settlements")
    private val billingCol = mongo.db.getCollection<ShopBillingDoc>("shop_billing")
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _paymentEvents = MutableSharedFlow<PaymentIntentDto>(extraBufferCapacity = 256)
    /** Every payment transaction change; `/ws/payments/{id}` streams the matching ones. */
    val paymentEvents: SharedFlow<PaymentIntentDto> = _paymentEvents
    private val deliveryOfferCol = mongo.db.getCollection<DeliveryOfferDoc>("delivery_offers")
    private val offerPayoutCol = mongo.db.getCollection<Document>("delivery_offers")
    private val otpCol = mongo.db.getCollection<OtpDoc>("otp_challenges")
    private val otp = OtpService(config, security, otpCol)
    private val loginGuard = org.bhargav.jansho.server.security.LoginGuard()
    private val adminUserCol = mongo.db.getCollection<AdminUserDoc>("admin_users")
    private val masterLoginChallengeCol = mongo.db.getCollection<MasterLoginChallengeDoc>("master_login_challenges")
    private val shopVisitCol = mongo.db.getCollection<ShopVisitDoc>("shop_visits")
    private val platformSettingsCol = mongo.db.getCollection<PlatformSettingsDoc>("platform_settings")
    private val deviceLanguageCol = mongo.db.getCollection<org.bhargav.jansho.server.db.DeviceLanguageDoc>("device_languages")
    val billing = SubscriptionService(config, security, mongo)
    @Volatile private var platformCache: Pair<Long, PlatformSettingsDoc>? = null
    private val partnerLiteProjection = exclude(
        "platePhoto",
        "vehiclePhoto",
        "profilePhoto",
        "dlPhoto",
        "idPhoto",
    )
    /** List endpoints: pickup photo refs are only needed on the order detail. */
    private val orderListProjection = exclude("pickupPhotos")
    /** Home/profile: keep avatar, drop document/vehicle photo refs. */
    private val partnerProfileProjection = exclude(
        "platePhoto",
        "vehiclePhoto",
        "dlPhoto",
        "idPhoto",
    )

    fun registerSocket(partnerId: String, session: WebSocketSession) {
        sockets[partnerId] = session
    }

    fun unregisterSocket(partnerId: String, session: WebSocketSession) {
        sockets.remove(partnerId, session)
    }

    fun shopLogin(username: String, password: String, clientIp: String? = null, webClient: Boolean = false): TokenResponse {
        val key = username.trim()
        require(key.isNotEmpty() && password.isNotBlank()) { "Username and password are required" }
        loginGuard.check(LOGIN_SCOPE_SHOP, key, clientIp)
        val row = runCatching {
            val found = shopUserCol.find(eq("username", key)).firstOrNull()
                ?: shopUserCol.find(eq("username", key.lowercase())).firstOrNull()
                ?: shopUserCol.find(usernameFilter(key)).firstOrNull()
                ?: error("Invalid credentials")
            verifyAndMigratePassword(found.passwordHash, password) { hash ->
                shopUserCol.updateOne(eq("_id", found.id), set("passwordHash", hash))
            }
            found
        }.onFailure { loginGuard.onFailure(LOGIN_SCOPE_SHOP, key, clientIp) }.getOrThrow()
        loginGuard.onSuccess(LOGIN_SCOPE_SHOP, key)
        require(row.active) { "This login is disabled. Contact your shop admin." }
        val ttl = if (webClient) WEB_TOKEN_TTL_SECONDS else APP_TOKEN_TTL_SECONDS
        val token = security.issueJwt(row.id, "SHOP", row.shopId, row.displayName, ttlSeconds = ttl)
        return TokenResponse(
            token, null, "SHOP", row.id, row.shopId, row.displayName,
            shopRole = row.role,
            permissions = effectivePermissions(row),
            roleTitle = row.roleTitle,
        )
    }

    fun adminLogin(username: String, password: String, clientIp: String? = null): TokenResponse {
        val key = username.trim()
        require(key.isNotEmpty() && password.isNotBlank()) { "Username and password are required" }
        loginGuard.check(LOGIN_SCOPE_ADMIN, key, clientIp)
        val row = runCatching {
            val found = adminUserCol.find(eq("username", key)).firstOrNull()
                ?: adminUserCol.find(usernameFilter(key)).firstOrNull()
                ?: error("Invalid credentials")
            verifyAndMigratePassword(found.passwordHash, password) { hash ->
                adminUserCol.updateOne(eq("_id", found.id), set("passwordHash", hash))
            }
            found
        }.onFailure { loginGuard.onFailure(LOGIN_SCOPE_ADMIN, key, clientIp) }.getOrThrow()
        loginGuard.onSuccess(LOGIN_SCOPE_ADMIN, key)
        val token = security.issueJwt(row.id, "ADMIN", displayName = "Admin", ttlSeconds = WEB_TOKEN_TTL_SECONDS)
        return TokenResponse(token, null, "ADMIN", row.id, null, "Admin")
    }

    /**
     * POS sign-in: shop users first. Master is tried only when no shop login owns [username]
     * and the device left master login enabled. A matching master password never returns a JWT
     * here — the client must complete OTP sent to `auth_contact`.
     */
    fun posLogin(
        username: String,
        password: String,
        allowMaster: Boolean,
        clientIp: String? = null,
        webClient: Boolean = false,
    ): PosLoginResponse {
        val key = username.trim()
        require(key.isNotEmpty() && password.isNotBlank()) { "Username and password are required" }
        if (allowMaster) {
            loginGuard.check(LOGIN_SCOPE_ADMIN, key, clientIp)
            val admin = runCatching { requireMasterPassword(key, password) }
                .onFailure { loginGuard.onFailure(LOGIN_SCOPE_ADMIN, key, clientIp) }
                .getOrThrow()
            masterAuthPhone(admin)
            return PosLoginResponse(kind = POS_LOGIN_MASTER_PROOF)
        }
        if (findShopUser(key) != null) {
            return PosLoginResponse(kind = POS_LOGIN_SHOP, token = shopLogin(key, password, clientIp, webClient))
        }
        loginGuard.check(LOGIN_SCOPE_SHOP, key, clientIp)
        loginGuard.onFailure(LOGIN_SCOPE_SHOP, key, clientIp)
        error("Invalid credentials")
    }

    fun posPhoneOtpVerify(phone: String, code: String, sessionId: String?): PosPhoneOtpStatus {
        val normalized = otp.verify(phone, code, sessionId)
        val admin = adminUserCol.find().toList().firstOrNull {
            runCatching { Security.normalizePhone(it.authContact) }.getOrNull() == normalized
        }
        val shopUser = findShopUserByPhone(normalized)
        val now = System.currentTimeMillis()
        posPhoneTickets.entries.removeIf { it.value.expiresAt < now }
        val ticket = security.randomId("pot")
        posPhoneTickets[ticket] = PosPhoneTicket(
            phone = normalized,
            adminId = admin?.id,
            shopUserId = shopUser?.id,
            expiresAt = now + POS_PHONE_TICKET_MS,
        )
        val kind = when {
            admin != null && shopUser != null -> POS_PHONE_CHOICE
            admin != null -> POS_PHONE_MASTER
            shopUser != null -> POS_PHONE_SHOP
            else -> POS_PHONE_REGISTER
        }
        return PosPhoneOtpStatus(kind = kind, ticket = ticket)
    }

    fun posPhoneOtpSelect(ticket: String, role: String, webClient: Boolean = false): TokenResponse {
        val row = posPhoneTickets[ticket.trim()] ?: error("Invalid credentials")
        if (row.expiresAt < System.currentTimeMillis()) {
            posPhoneTickets.remove(ticket)
            error("Invalid credentials")
        }
        val token = when (role) {
            POS_PHONE_MASTER -> {
                val admin = adminUserCol.find(eq("_id", row.adminId)).firstOrNull() ?: error("Invalid credentials")
                TokenResponse(
                    security.issueJwt(admin.id, "ADMIN", displayName = "Admin"),
                    null,
                    "ADMIN",
                    admin.id,
                    null,
                    "Admin",
                )
            }
            POS_PHONE_SHOP -> {
                val user = shopUserCol.find(eq("_id", row.shopUserId)).firstOrNull() ?: error("Invalid credentials")
                require(user.active) { "This login is disabled. Contact your shop admin." }
                issueShopToken(user, webClient)
            }
            else -> error("Invalid credentials")
        }
        posPhoneTickets.remove(ticket)
        return token
    }

    private fun findShopUserByPhone(phone: String): ShopUserDoc? {
        val byUsername = shopUserCol.find(eq("username", phone)).firstOrNull()
            ?: shopUserCol.find(eq("username", "91$phone")).firstOrNull()
            ?: shopUserCol.find(eq("username", phone.lowercase())).firstOrNull()
        if (byUsername?.active == true) return byUsername
        val shop = shopCol.find(eq("ownerPhone", phone)).firstOrNull()
            ?: shopCol.find(eq("ownerPhone", "91$phone")).firstOrNull()
            ?: shopCol.find(eq("ownerPhone", "+91$phone")).firstOrNull()
            ?: return null
        return shopUserCol.find(and(eq("shopId", shop.id), eq("role", "SHOP"), eq("active", true))).firstOrNull()
            ?: shopUserCol.find(and(eq("shopId", shop.id), eq("active", true))).firstOrNull()
    }

    private fun issueShopToken(row: ShopUserDoc, webClient: Boolean): TokenResponse {
        val ttl = if (webClient) WEB_TOKEN_TTL_SECONDS else APP_TOKEN_TTL_SECONDS
        val token = security.issueJwt(row.id, "SHOP", row.shopId, row.displayName, ttlSeconds = ttl)
        return TokenResponse(
            token, null, "SHOP", row.id, row.shopId, row.displayName,
            shopRole = row.role,
            permissions = effectivePermissions(row),
            roleTitle = row.roleTitle,
        )
    }

    fun startPosMasterOtp(
        username: String,
        password: String,
        clientIp: String?,
        proof: OtpAppProof,
    ): PosMasterOtpChallengeDto {
        val key = username.trim()
        require(key.isNotEmpty() && password.isNotBlank()) { "Username and password are required" }
        loginGuard.check(LOGIN_SCOPE_ADMIN, key, clientIp)
        val admin = runCatching { requireMasterPassword(key, password) }
            .onFailure { loginGuard.onFailure(LOGIN_SCOPE_ADMIN, key, clientIp) }
            .getOrThrow()
        val phone = masterAuthPhone(admin)
        val otpSession = otp.request(phone, clientIp, proof)
        val now = System.currentTimeMillis()
        val challengeId = security.randomId("mlc")
        masterLoginChallengeCol.deleteMany(eq("adminId", admin.id))
        masterLoginChallengeCol.insertOne(
            MasterLoginChallengeDoc(
                id = challengeId,
                adminId = admin.id,
                phone = phone,
                otpSessionId = otpSession.sessionId,
                expiresAt = now + otpSession.expiresInSec * 1_000L,
                createdAt = now,
            ),
        )
        return PosMasterOtpChallengeDto(
            challengeId = challengeId,
            sessionId = otpSession.sessionId,
            maskedPhone = otpSession.maskedPhone,
            expiresInSec = otpSession.expiresInSec,
            resendAfterSec = otpSession.resendAfterSec,
        )
    }

    fun resendPosMasterOtp(challengeId: String, clientIp: String?, proof: OtpAppProof): PosMasterOtpChallengeDto {
        val challenge = requireOpenMasterChallenge(challengeId)
        val otpSession = otp.request(challenge.phone, clientIp, proof)
        val now = System.currentTimeMillis()
        masterLoginChallengeCol.replaceOne(
            eq("_id", challenge.id),
            challenge.copy(
                otpSessionId = otpSession.sessionId,
                expiresAt = now + otpSession.expiresInSec * 1_000L,
            ),
        )
        return PosMasterOtpChallengeDto(
            challengeId = challenge.id,
            sessionId = otpSession.sessionId,
            maskedPhone = otpSession.maskedPhone,
            expiresInSec = otpSession.expiresInSec,
            resendAfterSec = otpSession.resendAfterSec,
        )
    }

    fun verifyPosMasterOtp(challengeId: String, code: String): TokenResponse {
        val challenge = requireOpenMasterChallenge(challengeId)
        val phone = otp.verify(challenge.phone, code, challenge.otpSessionId)
        require(phone == challenge.phone) { "Invalid credentials" }
        masterLoginChallengeCol.deleteOne(eq("_id", challenge.id))
        val admin = adminUserCol.find(eq("_id", challenge.adminId)).firstOrNull() ?: error("Invalid credentials")
        loginGuard.onSuccess(LOGIN_SCOPE_ADMIN, admin.username)
        val token = security.issueJwt(admin.id, "ADMIN", displayName = "Admin", ttlSeconds = WEB_TOKEN_TTL_SECONDS)
        return TokenResponse(token, null, "ADMIN", admin.id, null, "Admin")
    }

    private fun findShopUser(username: String) =
        shopUserCol.find(eq("username", username)).firstOrNull()
            ?: shopUserCol.find(eq("username", username.lowercase())).firstOrNull()
            ?: shopUserCol.find(usernameFilter(username)).firstOrNull()

    private fun requireMasterPassword(username: String, password: String): AdminUserDoc {
        val found = adminUserCol.find(eq("username", username)).firstOrNull()
            ?: adminUserCol.find(usernameFilter(username)).firstOrNull()
            ?: error("Invalid credentials")
        verifyAndMigratePassword(found.passwordHash, password) { hash ->
            adminUserCol.updateOne(eq("_id", found.id), set("passwordHash", hash))
        }
        return found
    }

    private fun masterAuthPhone(admin: AdminUserDoc): String {
        val phone = Security.normalizePhone(admin.authContact)
        require(phone.length == 10) { "Master login is not available" }
        return phone
    }

    private fun requireOpenMasterChallenge(challengeId: String): MasterLoginChallengeDoc {
        val id = challengeId.trim()
        require(id.isNotEmpty()) { "Invalid credentials" }
        val challenge = masterLoginChallengeCol.find(eq("_id", id)).firstOrNull()
            ?: error("No active OTP. Please request a new one")
        if (challenge.expiresAt < System.currentTimeMillis()) {
            masterLoginChallengeCol.deleteOne(eq("_id", challenge.id))
            error("OTP expired. Please request a new one")
        }
        return challenge
    }

    fun changeAdminPassword(adminId: String, currentPassword: String, newPassword: String) {
        val row = adminUserCol.find(eq("_id", adminId)).firstOrNull() ?: error("Admin not found")
        require(security.passwordMatches(currentPassword.trim(), row.passwordHash)) { "Current password is incorrect" }
        val next = newPassword.trim()
        require(next.length >= MIN_ADMIN_PASSWORD) { "New password must be at least $MIN_ADMIN_PASSWORD characters" }
        adminUserCol.updateOne(eq("_id", adminId), set("passwordHash", security.hashPassword(next)))
    }

    /**
     * Forgot password for a POS login: the code goes to the shop owner's mobile, or to the login itself when the
     * username is a mobile number. The OTP is checked before the phone match so usernames cannot be probed.
     */
    fun resetShopPassword(username: String, rawPhone: String, code: String, sessionId: String?, newPassword: String) {
        val next = newPassword.trim()
        require(next.length >= MIN_SHOP_PASSWORD) { "New password must be at least $MIN_SHOP_PASSWORD characters" }
        val phone = otp.verify(rawPhone, code, sessionId)
        val key = username.trim()
        val row = shopUserCol.find(eq("username", key)).firstOrNull()
            ?: shopUserCol.find(usernameFilter(key)).firstOrNull()
            ?: error("Mobile number does not match this login")
        val ownerPhone = shopCol.find(eq("_id", row.shopId)).firstOrNull()?.ownerPhone.orEmpty()
        val allowed = setOf(Security.normalizePhone(ownerPhone), Security.normalizePhone(row.username)).filter { it.length == 10 }
        require(phone in allowed) { "Mobile number does not match this login" }
        shopUserCol.updateOne(eq("_id", row.id), set("passwordHash", security.hashPassword(next)))
        loginGuard.onSuccess(LOGIN_SCOPE_SHOP, key)
    }

    fun changeShopPassword(userId: String, currentPassword: String, newPassword: String) {
        val row = shopUserCol.find(eq("_id", userId)).firstOrNull() ?: error("User not found")
        require(security.passwordMatches(currentPassword.trim(), row.passwordHash)) { "Current password is incorrect" }
        val next = newPassword.trim()
        require(next.length >= MIN_SHOP_PASSWORD) { "New password must be at least $MIN_SHOP_PASSWORD characters" }
        shopUserCol.updateOne(eq("_id", userId), set("passwordHash", security.hashPassword(next)))
    }

    /** Cached for [PLATFORM_SETTINGS_CACHE_MS]; quote/checkout hit this on every request. */
    private fun platform(): PlatformSettingsDoc {
        val now = System.currentTimeMillis()
        platformCache?.let { (at, doc) -> if (now - at < PLATFORM_SETTINGS_CACHE_MS) return doc }
        val doc = platformSettingsCol.find(eq("_id", PLATFORM_SETTINGS_ID)).firstOrNull() ?: PlatformSettingsDoc()
        platformCache = now to doc
        return doc
    }

    /** Language previously chosen on this device, or null when onboarding has not run. */
    fun deviceLanguage(deviceId: String): String? {
        val id = deviceId.trim().take(64)
        if (id.isEmpty()) return null
        return deviceLanguageCol.find(eq("_id", id)).firstOrNull()?.language?.takeIf { it.isNotBlank() }
    }

    fun saveDeviceLanguage(deviceId: String, language: String) {
        val id = deviceId.trim().take(64)
        require(id.isNotEmpty()) { "deviceId required" }
        deviceLanguageCol.replaceOne(
            eq("_id", id),
            org.bhargav.jansho.server.db.DeviceLanguageDoc(id, RequestLanguage.appCode(language), System.currentTimeMillis()),
            ReplaceOptions().upsert(true),
        )
    }

    fun platformSettings(): PlatformSettingsDto = platform().toDto()

    fun savePlatformSettings(body: PlatformSettingsDto): PlatformSettingsDto {
        fun money(v: Double, label: String) = require(v in 0.0..100_000.0) { "$label must be 0-100000" }
        money(body.platformFeeInr, "Platform fee")
        money(body.deliveryBasePerKmInr, "Delivery per km")
        money(body.minDeliveryChargeInr, "Min delivery charge")
        money(body.maxDeliveryChargeInr, "Max delivery charge")
        money(body.freeDeliveryAboveInr, "Free delivery above")
        money(body.minOrderValueInr, "Min order value")
        money(body.partnerPayoutPerKmInr, "Partner payout per km")
        money(body.heavyOrderPerKgInr, "Heavy order charge per kg")
        money(body.heavyOrderMaxInr, "Heavy order charge cap")
        require(body.heavyOrderThresholdKg in 0.0..1000.0) { "Heavy order weight must be 0-1000 kg" }
        require(body.deliverySurchargePercent in 0.0..500.0) { "Surcharge must be 0-500%" }
        require(body.maxDeliveryChargeInr == 0.0 || body.maxDeliveryChargeInr >= body.minDeliveryChargeInr) {
            "Max delivery charge must be at least the min"
        }
        require(body.partnerRingKm in 1.0..100.0) { "Partner range must be 1-100 km" }
        require(body.offerTtlMinutes in 1..120) { "Offer expiry must be 1-120 minutes" }
        require(body.defaultShopDeliveryRadiusKm in 1.0..100.0) { "Delivery radius must be 1-100 km" }
        require(body.minUserSearchRadiusKm in 1.0..MAX_MIN_USER_SEARCH_RADIUS_KM) {
            "Minimum search radius must be 1-${MAX_MIN_USER_SEARCH_RADIUS_KM.toInt()} km"
        }
        money(body.sponsorMaxChargeInr, "Sponsor top charge")
        money(body.sponsorStepDownInr, "Sponsor step down")
        require(body.sponsorMinDays in 1..365 && body.sponsorMaxDays in body.sponsorMinDays..365) {
            "Sponsor days must be 1-365 and the maximum must be at least the minimum"
        }
        val current = platformSettingsCol.find(eq("_id", PLATFORM_SETTINGS_ID)).firstOrNull() ?: PlatformSettingsDoc()
        val doc = PlatformSettingsDoc(
            id = PLATFORM_SETTINGS_ID,
            platformFeeInr = body.platformFeeInr,
            deliveryBasePerKmInr = body.deliveryBasePerKmInr,
            deliverySurchargePercent = body.deliverySurchargePercent,
            minDeliveryChargeInr = body.minDeliveryChargeInr,
            maxDeliveryChargeInr = body.maxDeliveryChargeInr,
            freeDeliveryAboveInr = body.freeDeliveryAboveInr,
            minOrderValueInr = body.minOrderValueInr,
            heavyOrderThresholdKg = body.heavyOrderThresholdKg,
            heavyOrderPerKgInr = body.heavyOrderPerKgInr,
            heavyOrderMaxInr = body.heavyOrderMaxInr,
            partnerPayoutPerKmInr = body.partnerPayoutPerKmInr,
            partnerRingKm = body.partnerRingKm,
            offerTtlMinutes = body.offerTtlMinutes,
            defaultShopDeliveryRadiusKm = body.defaultShopDeliveryRadiusKm,
            minUserSearchRadiusKm = body.minUserSearchRadiusKm,
            onlineOrderingEnabled = body.onlineOrderingEnabled,
            orderingPausedMessage = body.orderingPausedMessage.trim().take(200),
            partnerRegistrationEnabled = body.partnerRegistrationEnabled,
            paymentMode = current.paymentMode,
            paymentWindowMinutes = current.paymentWindowMinutes,
            sponsorMaxChargeInr = body.sponsorMaxChargeInr,
            sponsorStepDownInr = body.sponsorStepDownInr,
            sponsorMinDays = body.sponsorMinDays,
            sponsorMaxDays = body.sponsorMaxDays,
            updatedAt = System.currentTimeMillis(),
        )
        platformSettingsCol.replaceOne(eq("_id", PLATFORM_SETTINGS_ID), doc, ReplaceOptions().upsert(true))
        platformCache = System.currentTimeMillis() to doc
        return doc.toDto()
    }

    /** Payment fields only, so pricing / control screens saving stale copies can't flip the mode. */
    fun savePaymentSettings(paymentMode: String, paymentWindowMinutes: Int): PlatformSettingsDto {
        require(paymentMode in PaymentMode.ALL) { "Unknown payment mode" }
        require(paymentMode != PaymentMode.CASHFREE || cashfree.enabled) {
            "Cashfree keys are not set on the server (CASHFREE_APP_ID / CASHFREE_SECRET_KEY)"
        }
        require(paymentWindowMinutes in 1..MAX_PAYMENT_WINDOW_MIN) { "Payment window must be 1-$MAX_PAYMENT_WINDOW_MIN minutes" }
        val current = platformSettingsCol.find(eq("_id", PLATFORM_SETTINGS_ID)).firstOrNull() ?: PlatformSettingsDoc()
        val doc = current.copy(
            id = PLATFORM_SETTINGS_ID,
            paymentMode = paymentMode,
            paymentWindowMinutes = paymentWindowMinutes,
            updatedAt = System.currentTimeMillis(),
        )
        platformSettingsCol.replaceOne(eq("_id", PLATFORM_SETTINGS_ID), doc, ReplaceOptions().upsert(true))
        platformCache = System.currentTimeMillis() to doc
        return doc.toDto()
    }

    private fun PlatformSettingsDoc.toDto() = PlatformSettingsDto(
        platformFeeInr = platformFeeInr,
        deliveryBasePerKmInr = deliveryBasePerKmInr,
        deliverySurchargePercent = deliverySurchargePercent,
        minDeliveryChargeInr = minDeliveryChargeInr,
        maxDeliveryChargeInr = maxDeliveryChargeInr,
        freeDeliveryAboveInr = freeDeliveryAboveInr,
        minOrderValueInr = minOrderValueInr,
        heavyOrderThresholdKg = heavyOrderThresholdKg,
        heavyOrderPerKgInr = heavyOrderPerKgInr,
        heavyOrderMaxInr = heavyOrderMaxInr,
        partnerPayoutPerKmInr = partnerPayoutPerKmInr,
        partnerRingKm = partnerRingKm,
        offerTtlMinutes = offerTtlMinutes,
        defaultShopDeliveryRadiusKm = defaultShopDeliveryRadiusKm,
        minUserSearchRadiusKm = minUserSearchRadiusKm,
        onlineOrderingEnabled = onlineOrderingEnabled,
        orderingPausedMessage = orderingPausedMessage,
        partnerRegistrationEnabled = partnerRegistrationEnabled,
        paymentMode = paymentMode,
        paymentWindowMinutes = paymentWindowMinutes.coerceIn(1, MAX_PAYMENT_WINDOW_MIN),
        sponsorMaxChargeInr = sponsorMaxChargeInr,
        sponsorStepDownInr = sponsorStepDownInr,
        sponsorMinDays = sponsorMinDays,
        sponsorMaxDays = sponsorMaxDays,
        cashfreeConfigured = cashfree.enabled,
        razorpayConfigured = config.paymentsEnabled,
        updatedAt = updatedAt,
    )

    private fun PlatformSettingsDoc.deliveryCharge(distanceKm: Double, subtotalAfterDiscount: Double): Double {
        if (freeDeliveryAboveInr > 0 && subtotalAfterDiscount >= freeDeliveryAboveInr) return 0.0
        val base = deliveryBasePerKmInr * distanceKm
        val charge = (base + base * deliverySurchargePercent / 100.0).coerceAtLeast(minDeliveryChargeInr)
        return if (maxDeliveryChargeInr > 0) charge.coerceAtMost(maxDeliveryChargeInr) else charge
    }

    /** Extra delivery charge for weight above [PlatformSettingsDoc.heavyOrderThresholdKg]; whole rupees. */
    private fun PlatformSettingsDoc.heavySurcharge(weightKg: Double): Double {
        if (heavyOrderThresholdKg <= 0.0 || heavyOrderPerKgInr <= 0.0 || weightKg <= heavyOrderThresholdKg) return 0.0
        val extraKg = kotlin.math.ceil(weightKg - heavyOrderThresholdKg - QTY_EPSILON).coerceAtLeast(0.0)
        val charge = extraKg * heavyOrderPerKgInr
        return if (heavyOrderMaxInr > 0) charge.coerceAtMost(heavyOrderMaxInr) else charge
    }

    /** Partner earns the plain per-km delivery fee (no surcharge, platform fee or free-delivery waiver), whole rupees. */
    private fun PlatformSettingsDoc.partnerDeliveryFee(dropKm: Double): Double {
        val base = (deliveryBasePerKmInr * dropKm).coerceAtLeast(minDeliveryChargeInr)
        val capped = if (maxDeliveryChargeInr > 0) base.coerceAtMost(maxDeliveryChargeInr) else base
        return kotlin.math.round(capped)
    }

    private val PlatformSettingsDoc.offerTtlMs: Long get() = offerTtlMinutes * 60_000L

    private fun usernameFilter(username: String) =
        regex("username", "^${Regex.escape(username.trim())}$", "i")

    private fun verifyAndMigratePassword(
        storedHash: String,
        password: String,
        persist: (String) -> Unit,
    ) {
        val raw = password.trim()
        if (!security.passwordMatches(raw, storedHash)) error("Invalid credentials")
        val current = security.hashPassword(raw)
        if (storedHash != current) persist(current)
    }

    fun loginFirebase(idToken: String): TokenResponse {
        val phone = security.verifyFirebaseOrDev(idToken)
        val partner = partnerCol.find(eq("phone", phone)).projection(partnerLiteProjection).firstOrNull()
        if (partner != null) {
            require(partner.closedAt == null) { "This delivery partner account was closed." }
            partnerCol.updateOne(eq("_id", partner.id), set("verified", true))
            val token = security.issueJwt(partner.id, "PARTNER", displayName = partner.name)
            return TokenResponse(token, null, "PARTNER", partner.id, null, partner.name, true)
        }
        return upsertCustomerToken(phone)
    }

    fun requestOtp(phone: String, clientIp: String? = null, proof: OtpAppProof = OtpAppProof()): OtpSessionResponse =
        otp.request(phone, clientIp, proof)

    fun otpConfig(): OtpConfigResponse = otp.config()

    fun verifyOtp(phone: String, code: String, sessionId: String?): TokenResponse {
        val normalized = otp.verify(phone, code, sessionId)
        val partner = partnerCol.find(eq("phone", normalized)).firstOrNull()
        if (partner != null) {
            require(partner.closedAt == null) { "This delivery partner account was closed." }
            partnerCol.updateOne(eq("_id", partner.id), set("verified", true))
            val token = security.issueJwt(partner.id, "PARTNER", displayName = partner.name)
            return TokenResponse(token, null, "PARTNER", partner.id, null, partner.name, true)
        }
        return upsertCustomerToken(normalized)
    }

    private fun upsertCustomerToken(phone: String): TokenResponse {
        val existingPartner = partnerCol.find(eq("phone", phone)).firstOrNull()
        require(existingPartner == null) { "Phone registered as delivery partner, use partner login" }
        val existing = customerCol.find(eq("phone", phone)).firstOrNull()
        val id = existing?.id ?: security.randomId("cust")
        if (existing == null) {
            customerCol.insertOne(CustomerDoc(id, phone, "", "", joinedAt = System.currentTimeMillis()))
        }
        val name = existing?.name.orEmpty()
        val complete = name.isNotBlank() && existing?.address?.isNotBlank() == true
        val token = security.issueJwt(id, "CUSTOMER", displayName = name.ifBlank { phone })
        return TokenResponse(token, null, "CUSTOMER", id, null, name.ifBlank { phone }, complete)
    }

    /** A purged account answers 401 ("Invalid credentials") so the app signs out and clears its session. */
    fun me(userId: String): CustomerDto {
        val row = customerCol.find(eq("_id", userId)).firstOrNull() ?: error("Invalid credentials: account not found")
        return row.toCustomerDto()
    }

    fun updateCustomerPhoto(userId: String, imageUrl: String): CustomerDto {
        require(assets.isValidRef(imageUrl)) { "Invalid profile photo URL" }
        val previous = customerCol.find(eq("_id", userId)).firstOrNull()?.imageUrl
        val result = customerCol.updateOne(eq("_id", userId), set("imageUrl", assets.toKey(imageUrl).take(2_048)))
        require(result.matchedCount > 0) { "Customer not found" }
        assetJanitor.retire(listOf(previous), listOf(imageUrl))
        return me(userId)
    }

    /** Moves the account to a new number once the OTP sent to that number checks out. */
    fun changeCustomerPhone(userId: String, rawPhone: String, code: String, sessionId: String?): CustomerDto {
        val current = customerCol.find(eq("_id", userId)).firstOrNull() ?: error("Customer not found")
        val phone = otp.verify(rawPhone, code, sessionId)
        if (phone == current.phone) return current.toCustomerDto()
        require(partnerCol.countDocuments(eq("phone", phone)) == 0L) { "This number is registered as a delivery partner" }
        require(customerCol.countDocuments(and(eq("phone", phone), ne("_id", userId))) == 0L) {
            "This number is already linked to another account"
        }
        customerCol.updateOne(eq("_id", userId), set("phone", phone))
        return me(userId)
    }

    fun requestAccountDeletion(userId: String): CustomerDto {
        val current = customerCol.find(eq("_id", userId)).firstOrNull() ?: error("Customer not found")
        if (current.deletionScheduledAt == null) {
            customerCol.updateOne(
                eq("_id", userId),
                set("deletionScheduledAt", System.currentTimeMillis() + ACCOUNT_DELETION_GRACE_MS),
            )
        }
        return me(userId)
    }

    fun cancelAccountDeletion(userId: String): CustomerDto {
        customerCol.updateOne(eq("_id", userId), unset("deletionScheduledAt"))
        return me(userId)
    }

    private fun requireShopAdmin(userId: String): ShopUserDoc {
        val user = shopUser(userId)
        require(user.active && user.role == "SHOP") { "Only the shop admin can close this account" }
        return user
    }

    fun shopDeletionStatus(userId: String): AccountDeletionDto {
        val shopId = shopUser(userId).shopId
        return AccountDeletionDto(shopCol.find(eq("_id", shopId)).firstOrNull()?.deletionScheduledAt)
    }

    fun requestShopDeletion(userId: String): AccountDeletionDto {
        val shopId = requireShopAdmin(userId).shopId
        val shop = shopCol.find(eq("_id", shopId)).firstOrNull() ?: error("Shop not found")
        if (shop.deletionScheduledAt == null) {
            shopCol.updateOne(eq("_id", shopId), set("deletionScheduledAt", System.currentTimeMillis() + ACCOUNT_DELETION_GRACE_MS))
        }
        return shopDeletionStatus(userId)
    }

    fun cancelShopDeletion(userId: String): AccountDeletionDto {
        shopCol.updateOne(eq("_id", requireShopAdmin(userId).shopId), unset("deletionScheduledAt"))
        return shopDeletionStatus(userId)
    }

    fun partnerDeletionStatus(partnerId: String): AccountDeletionDto =
        AccountDeletionDto(partnerCol.find(eq("_id", partnerId)).firstOrNull()?.deletionScheduledAt)

    fun requestPartnerDeletion(partnerId: String): AccountDeletionDto {
        val partner = partnerCol.find(eq("_id", partnerId)).firstOrNull() ?: error("Partner not found")
        if (partner.deletionScheduledAt == null) {
            partnerCol.updateOne(eq("_id", partnerId), set("deletionScheduledAt", System.currentTimeMillis() + ACCOUNT_DELETION_GRACE_MS))
        }
        return partnerDeletionStatus(partnerId)
    }

    fun cancelPartnerDeletion(partnerId: String): AccountDeletionDto {
        partnerCol.updateOne(eq("_id", partnerId), unset("deletionScheduledAt"))
        return partnerDeletionStatus(partnerId)
    }

    /**
     * Closes shop and partner accounts whose grace period is over: the shop is hidden with its logins
     * disabled, the partner is taken offline and disabled. Accounts with an order in progress wait.
     */
    fun closeDeletedBusinessAccounts(): Int {
        val now = System.currentTimeMillis()
        var closed = 0
        shopCol.find(lte("deletionScheduledAt", now)).toList().forEach { shop ->
            val busy = orderCol.countDocuments(
                and(eq("shopId", shop.id), nin("status", ACCOUNT_PURGE_DONE_STATUSES)),
            ) > 0L
            if (busy) return@forEach
            shopCol.updateOne(
                eq("_id", shop.id),
                combine(set("active", false), set("isOpen", false), set("paymentsEnabled", false), unset("deletionScheduledAt")),
            )
            shopUserCol.updateMany(eq("shopId", shop.id), set("active", false))
            closed++
        }
        partnerCol.find(lte("deletionScheduledAt", now)).toList().forEach { partner ->
            val busy = orderCol.countDocuments(
                and(eq("partnerId", partner.id), nin("status", ACCOUNT_PURGE_DONE_STATUSES)),
            ) > 0L
            if (busy) return@forEach
            partnerCol.updateOne(
                eq("_id", partner.id),
                combine(set("active", false), set("online", false), set("closedAt", now), unset("deletionScheduledAt")),
            )
            closed++
        }
        return closed
    }

    /**
     * Erases accounts whose deletion grace period is over. Orders stay for the shops' books but lose every
     * personal field; accounts with an order still in progress wait for the next sweep.
     */
    fun purgeDeletedCustomers(): Int {
        val now = System.currentTimeMillis()
        val due = customerCol.find(lte("deletionScheduledAt", now)).toList()
        var purged = 0
        due.forEach { customer ->
            val busy = orderCol.countDocuments(
                and(eq("customerId", customer.id), nin("status", ACCOUNT_PURGE_DONE_STATUSES)),
            ) > 0L
            if (busy) return@forEach
            orderCol.updateMany(
                eq("customerId", customer.id),
                combine(
                    set("customerId", null),
                    set("customerName", DELETED_CUSTOMER_NAME),
                    set("customerPhone", null),
                    set("customerLat", null),
                    set("customerLng", null),
                    set("deliveryAddress", null),
                    set("dropoffInstructions", null),
                ),
            )
            intentCol.updateMany(
                eq("customerId", customer.id),
                combine(set("customerName", DELETED_CUSTOMER_NAME), set("customerPhone", "")),
            )
            txnCol.deleteMany(eq("customerId", customer.id))
            customerRatingCol.deleteMany(eq("customerId", customer.id))
            shopVisitCol.deleteMany(eq("visitorId", customer.id))
            push.unregisterPrincipal(customer.id)
            customerCol.deleteOne(eq("_id", customer.id))
            purged++
        }
        return purged
    }

    /** Paid (not cancelled / rejected) orders in [fromMs, toMs) with each line tagged by master category. */
    fun customerSpend(userId: String, fromMs: Long, toMs: Long): SpendReportDto {
        require(toMs > fromMs) { "Invalid date range" }
        val rows = orderCol.find(
            and(
                eq("customerId", userId),
                gte("createdAt", fromMs),
                lt("createdAt", toMs),
                nin("status", SPEND_EXCLUDED_STATUSES),
            ),
        )
            .projection(orderListProjection)
            .sort(Sorts.descending("createdAt"))
            .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
            .toList()
        val productIds = rows.flatMap { row -> row.items.map { it.productId } }.toSet()
        val products: Map<String, Pair<String?, String>> = if (productIds.isEmpty()) emptyMap() else {
            productCol.find(`in`("_id", productIds.toList())).toList()
                .associate { it.id to (it.categoryId?.takeIf(String::isNotBlank) to it.category) }
        }
        val categoryNames = products.values.mapNotNull { it.first }.toSet().takeIf { it.isNotEmpty() }
            ?.let(::categoryNames)
            .orEmpty()
        val shopNames = rows.map { it.shopId }.toSet().takeIf { it.isNotEmpty() }
            ?.let { ids -> shopCol.find(`in`("_id", ids.toList())).toList().associate { it.id to it.name } }
            .orEmpty()
        val orders = rows.map { row ->
            val items = row.items.map { item ->
                val (categoryId, fallback) = products[item.productId] ?: (null to "")
                val name = categoryId?.let(categoryNames::get) ?: fallback.ifBlank { DEFAULT_IMPORT_CATEGORY }
                SpendItemDto(
                    productName = item.productName,
                    categoryId = categoryId ?: name.lowercase(),
                    categoryName = name,
                    quantity = item.quantity,
                    unit = item.unit,
                    amount = item.quantity * item.unitPrice,
                    variantLabel = item.variantLabel,
                )
            }
            SpendOrderDto(
                orderId = row.id,
                shopId = row.shopId,
                shopName = shopNames[row.shopId].orEmpty(),
                createdAtEpochMs = row.createdAt,
                total = row.quote?.payable ?: items.sumOf { it.amount },
                items = items,
            )
        }
        return SpendReportDto(fromMs, toMs, orders)
    }

    fun updateProfile(
        userId: String,
        name: String,
        address: String,
        locality: String?,
        lat: Double?,
        lng: Double?,
    ): CustomerDto {
        require(name.trim().length >= 2) { "Full name is required" }
        require(address.isNotBlank()) { "Address is required" }
        if (lat != null || lng != null) {
            require((lat ?: 0.0) in -90.0..90.0 && (lng ?: 0.0) in -180.0..180.0) { "Invalid location" }
        }
        val current = customerCol.find(eq("_id", userId)).firstOrNull() ?: error("Customer not found")
        val loc = locality.orEmpty()
        val addresses = upsertDefaultAddress(current.addresses, address, loc, lat, lng)
        customerCol.replaceOne(
            eq("_id", userId),
            current.copy(
                name = name,
                address = address,
                locality = loc,
                lat = lat ?: current.lat,
                lng = lng ?: current.lng,
                addresses = addresses,
            ),
        )
        return me(userId)
    }

    fun saveAddress(userId: String, request: SaveAddressRequest): CustomerDto {
        require(request.line.isNotBlank() && request.locality.isNotBlank()) { "Address is required" }
        val current = customerCol.find(eq("_id", userId)).firstOrNull() ?: error("Customer not found")
        val id = security.randomId("addr")
        val next = CustomerAddressDoc(
            id = id,
            line = request.line,
            locality = request.locality,
            lat = request.lat,
            lng = request.lng,
            isDefault = true,
        )
        val addresses = current.addresses.map { it.copy(isDefault = false) } + next
        customerCol.replaceOne(
            eq("_id", userId),
            current.copy(
                address = request.line,
                locality = request.locality,
                lat = request.lat,
                lng = request.lng,
                addresses = addresses,
            ),
        )
        return me(userId)
    }

    fun selectAddress(userId: String, addressId: String): CustomerDto {
        val current = customerCol.find(eq("_id", userId)).firstOrNull() ?: error("Customer not found")
        val chosen = current.addresses.firstOrNull { it.id == addressId } ?: error("Address not found")
        val addresses = current.addresses.map { it.copy(isDefault = it.id == addressId) }
        customerCol.replaceOne(
            eq("_id", userId),
            current.copy(
                address = chosen.line,
                locality = chosen.locality,
                lat = chosen.lat,
                lng = chosen.lng,
                addresses = addresses,
            ),
        )
        return me(userId)
    }

    fun updateCustomerLocation(userId: String, lat: Double, lng: Double) {
        customerCol.updateOne(
            eq("_id", userId),
            combine(set("lat", lat), set("lng", lng)),
        )
    }

    fun nearbyShops(
        lat: Double,
        lng: Double,
        radiusKm: Double,
        query: String,
        categories: Set<String> = emptySet(),
    ): List<ShopDto> {
        val disabledTypes = shopTypeCol.find(eq("active", false)).toList().map { it.id }.toSet()
        val allowedTypes = categories - disabledTypes
        if (categories.isNotEmpty() && allowedTypes.isEmpty()) return emptyList()
        val shopFilter = when {
            allowedTypes.isNotEmpty() -> and(
                eq("active", true),
                or(`in`("shopType", allowedTypes), `in`("shopTypes", allowedTypes)),
            )
            disabledTypes.isNotEmpty() -> and(eq("active", true), nin("shopType", disabledTypes))
            else -> eq("active", true)
        }
        // Customer radius decides visibility; the shop's own delivery radius only flags deliverability,
        // otherwise a shop with a small delivery radius silently disappears from a wider search.
        val shops = shopCol.find(shopFilter).toList()
            .filter { haversine(lat, lng, it.lat, it.lng) <= radiusKm }
            .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
        if (shops.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val liveByShop = offerCol.find(`in`("shopId", shops.map { it.id })).toList()
            .filter { it.isLive(now) }
            .groupBy { it.shopId }
        return shops
            .map { it.toCustomerDto(lat, lng, liveByShop[it.id].orEmpty()) }
            .sortedBy { it.distanceKm }
    }

    fun shopForCustomer(shopId: String, lat: Double, lng: Double): ShopDto =
        shopById(shopId).toCustomerDto(lat, lng, liveOffers(shopId))

    private fun ShopDoc.toCustomerDto(lat: Double, lng: Double, liveOffers: List<OfferDoc>): ShopDto {
        val dist = haversine(lat, lng, this.lat, this.lng)
        return ShopDto(
            id = id,
            name = name,
            imageUrl = assets.toUrlOrNull(imageUrl),
            rating = rating,
            ratingCount = ratingCount,
            distanceKm = dist,
            isOpen = openNow(),
            lat = this.lat,
            lng = this.lng,
            offerCount = liveOffers.size,
            topOffers = liveOffers.sortedByDescending { it.headlineRank() }.take(TOP_OFFERS_ON_CARD).map { it.title },
            discountPercent = discountPercent,
            upiId = directUpi().orEmpty(),
            deliveryRadiusKm = deliveryRadiusKm,
            shopType = shopType,
            shopTypes = allShopTypes(),
            address = address,
            deliversToYou = dist <= deliveryRadiusKm,
            deliveryUntil = deliveryUntil,
            deliveryAvailable = deliveryAvailableNow(),
            minOrderValueInr = effectiveMinOrder(platform()),
            freeDeliveryAboveInr = if (freeDeliveryEnabled) freeDeliveryAboveInr else 0.0,
            selfCollectEnabled = selfCollectEnabled,
            payAtCollectEnabled = payAtCollectEnabled,
        )
    }

    /**
     * Open = active, taking online orders, and inside today's operating hours (shop time). No hours
     * configured means always open; a day missing from a configured week counts as closed.
     */
    private fun ShopDoc.openNow(): Boolean {
        if (!isOpen || !active || !features.onlineOrders) return false
        if (operatingHours.isEmpty()) return true
        val now = java.time.LocalDateTime.now(SHOP_ZONE)
        val today = now.dayOfWeek.name.take(3)
        // A day absent from the list has no hours set (older master edits saved Mon–Fri only); closures use [closed].
        val hours = operatingHours.firstOrNull { it.day.trim().take(3).equals(today, ignoreCase = true) } ?: return true
        if (hours.closed) return false
        val start = parseHhMm(hours.start) ?: return true
        val end = parseHhMm(hours.end) ?: return true
        val time = now.toLocalTime()
        return if (end > start) time >= start && time < end else time >= start || time < end
    }

    private fun ShopDoc.deliveryAvailableNow(): Boolean {
        if (!homeDeliveryEnabled) return false
        val cutoff = parseHhMm(deliveryUntil) ?: return true
        val now = java.time.LocalDateTime.now(SHOP_ZONE)
        val time = now.toLocalTime()
        val today = now.dayOfWeek.name.take(3)
        val opensAt = operatingHours
            .firstOrNull { it.day.trim().take(3).equals(today, ignoreCase = true) && !it.closed }
            ?.let { parseHhMm(it.start) }
        // A cutoff at or before opening time (e.g. 00:30 for a shop opening 08:00) runs past midnight.
        return if (opensAt != null && cutoff <= opensAt) time >= opensAt || time < cutoff else time < cutoff
    }

    private fun parseHhMm(value: String): java.time.LocalTime? =
        value.takeIf { it.isNotBlank() }?.let { runCatching { java.time.LocalTime.parse(it.trim()) }.getOrNull() }

    /** [includeInactive] is for the shop's own devices; customers only see active products. */
    fun catalog(shopId: String, includeInactive: Boolean = false): List<ProductDto> {
        val filter = if (includeInactive) eq("shopId", shopId) else and(eq("shopId", shopId), ne("active", false))
        return productCol.find(filter).toList().map { it.toDto(includeInactiveVariants = includeInactive) }.withOffers(shopId)
    }

    /** Attaches each product's best live PRODUCT offer so every client can show the sale price. */
    private fun List<ProductDto>.withOffers(shopId: String): List<ProductDto> {
        if (isEmpty()) return this
        val offers = liveOffers(shopId).filter { it.scope == OfferScope.PRODUCT }
        if (offers.isEmpty()) return this
        return map { product ->
            val best = offers.bestProductOffer(product.id, product.sellingPrice) ?: return@map product
            product.copy(offer = ProductOfferDto(best.id, best.title, best.discountType, best.value))
        }
    }

    /** [categoryId] is a master category id, or [UNCATEGORIZED_CATEGORY_ID] for products without one. */
    private fun productFilter(shopId: String, categoryId: String?, query: String): Bson {
        val parts = mutableListOf(eq("shopId", shopId), ne("active", false))
        when {
            categoryId.isNullOrBlank() -> Unit
            categoryId == UNCATEGORIZED_CATEGORY_ID -> parts += or(eq("categoryId", null), eq("categoryId", ""))
            else -> parts += eq("categoryId", categoryId)
        }
        val q = query.trim()
        if (q.isNotEmpty()) {
            val pattern = java.util.regex.Pattern.quote(q)
            parts += or(
                regex("name", pattern, "i"),
                regex("nameHi", pattern, "i"),
                *translationRegexes(pattern),
                regex("voiceAlias", pattern, "i"),
                regex("brandName", pattern, "i"),
                eq("barcode", q),
            )
        }
        return and(parts)
    }

    /**
     * Per master-category totals with a small preview, so the shop home never loads the full catalog.
     * Products without a master category are grouped under [UNCATEGORIZED_CATEGORY_ID] with a blank name.
     */
    fun catalogSections(shopId: String, query: String, previewSize: Int): List<CatalogSectionDto> {
        val limit = previewSize.coerceIn(1, MAX_CATALOG_PAGE_SIZE)
        val counts = categoryCounts(productFilter(shopId, null, query))
        if (counts.isEmpty()) return emptyList()
        val names = categoryNames(counts.keys)
        val order = shopCategoryComparator(shopById(shopId), names)
        return counts.keys.sortedWith(order).map { categoryId ->
            val total = counts.getValue(categoryId)
            val preview = productCol.find(productFilter(shopId, categoryId, query))
                .sort(Sorts.ascending("name", "_id"))
                .limit(limit)
                .toList()
                .map { it.toDto() }
                .withOffers(shopId)
            CatalogSectionDto(
                category = categoryId,
                totalCount = total,
                preview = preview,
                categoryName = names[categoryId].orEmpty(),
            )
        }
    }

    /** Product count per master category id ([UNCATEGORIZED_CATEGORY_ID] for none) matching [filter]. */
    private fun categoryCounts(filter: Bson): Map<String, Int> =
        productCol.aggregate(
            listOf(Aggregates.match(filter), Aggregates.group("\$categoryId", Accumulators.sum("n", 1))),
            Document::class.java,
        ).toList()
            .groupBy { row -> row.getString("_id")?.takeIf { it.isNotBlank() } ?: UNCATEGORIZED_CATEGORY_ID }
            .mapValues { (_, rows) -> rows.sumOf { it.getInteger("n") ?: 0 } }

    /** Category names in the calling app's language. */
    private fun categoryNames(ids: Collection<String>): Map<String, String> =
        categoryCol.find(`in`("_id", ids.toList())).toList().associate { it.id to it.translations.localized(it.name) }

    /**
     * Uncategorized always last. PRIORITY: ranked categories by number, then the rest by name; NAME: by name.
     */
    private fun shopCategoryComparator(shop: ShopDoc, names: Map<String, String>): Comparator<String> {
        val priorities = if (shop.categorySort == CATEGORY_SORT_NAME) emptyMap()
        else shop.categoryPriorities.associate { it.categoryId to it.priority }
        return compareBy<String> { it == UNCATEGORIZED_CATEGORY_ID }
            .thenBy { priorities[it] ?: Int.MAX_VALUE }
            .thenBy { names[it].orEmpty().lowercase() }
    }

    /** Root categories the shop sells (incl. inactive products) with its saved order settings. */
    fun shopCategoryOrder(shopId: String): ShopCategoryOrderDto {
        val shop = shopById(shopId)
        val counts = categoryCounts(eq("shopId", shopId)) - UNCATEGORIZED_CATEGORY_ID
        val names = categoryNames(counts.keys)
        val priorities = shop.categoryPriorities.associate { it.categoryId to it.priority }
        val items = counts.keys.sortedWith(shopCategoryComparator(shop, names)).map { id ->
            ShopCategoryOrderItemDto(id, names[id].orEmpty(), priorities[id], counts.getValue(id))
        }
        return ShopCategoryOrderDto(sort = shop.categorySort, items = items)
    }

    fun updateShopCategoryOrder(shopId: String, body: ShopCategoryOrderDto): ShopCategoryOrderDto {
        val sort = body.sort.uppercase().takeIf { it == CATEGORY_SORT_NAME } ?: CATEGORY_SORT_PRIORITY
        val priorities = body.items.mapNotNull { item ->
            item.priority?.takeIf { item.id.isNotBlank() && it >= 0 }?.let { CategoryPriorityDoc(item.id, it) }
        }.distinctBy { it.categoryId }
        shopCol.updateOne(
            eq("_id", shopId),
            combine(set("categorySort", sort), set("categoryPriorities", priorities)),
        )
        return shopCategoryOrder(shopId)
    }

    fun catalogPage(
        shopId: String,
        categoryId: String?,
        query: String,
        page: Int,
        pageSize: Int,
        inStockOnly: Boolean = false,
    ): ProductPageDto {
        val size = pageSize.coerceIn(1, MAX_CATALOG_PAGE_SIZE)
        val safePage = page.coerceAtLeast(0)
        val base = productFilter(shopId, categoryId, query)
        val filter = if (!inStockOnly) base else and(
            base,
            or(gt("stockQty", 0.0), elemMatch("variants", and(gt("stockQty", 0.0), ne("active", false)))),
        )
        val total = productCol.countDocuments(filter).toInt()
        val items = productCol.find(filter)
            .sort(Sorts.ascending("name", "_id"))
            .skip(safePage * size)
            .limit(size)
            .toList()
            .map { it.toDto() }
            .withOffers(shopId)
        return ProductPageDto(
            items = items,
            page = safePage,
            pageSize = size,
            totalCount = total,
            hasMore = (safePage + 1) * size < total,
        )
    }

    /** Admin view of one shop's inventory, including inactive products. [status]: all | active | inactive. */
    fun adminShopProductPage(
        shopId: String,
        query: String,
        category: String?,
        status: String?,
        lowStockOnly: Boolean,
        page: Int,
        pageSize: Int,
    ): ProductPageDto {
        val size = pageSize.coerceIn(1, MAX_CATALOG_PAGE_SIZE)
        val safePage = page.coerceAtLeast(0)
        val parts = mutableListOf(eq("shopId", shopId))
        when {
            category.isNullOrBlank() -> Unit
            category in SHOP_CATEGORIES -> parts += eq("category", category)
            else -> parts += or(eq("categoryId", category), eq("subCategoryId", category))
        }
        when (status?.lowercase()) {
            "active" -> parts += ne("active", false)
            "inactive" -> parts += eq("active", false)
        }
        if (lowStockOnly) parts += lowStockExpr()
        val q = query.trim()
        if (q.isNotEmpty()) {
            val pattern = java.util.regex.Pattern.quote(q)
            parts += or(
                eq("_id", q),
                eq("barcode", q),
                eq("masterProductId", q),
                regex("name", pattern, "i"),
                regex("nameHi", pattern, "i"),
                *translationRegexes(pattern),
                regex("brandName", pattern, "i"),
                regex("voiceAlias", pattern, "i"),
            )
        }
        val filter = and(parts)
        val total = productCol.countDocuments(filter).toInt()
        val items = productCol.find(filter)
            .sort(Sorts.ascending("name", "_id"))
            .skip(safePage * size)
            .limit(size)
            .toList()
            .map { it.toDto() }
        return ProductPageDto(items, safePage, size, total, (safePage + 1) * size < total)
    }

    fun adminShopStockSummary(shopId: String): ShopStockSummaryDto {
        val shop = eq("shopId", shopId)
        val inactive = productCol.countDocuments(and(shop, eq("active", false))).toInt()
        val total = productCol.countDocuments(shop).toInt()
        return ShopStockSummaryDto(
            total = total,
            active = total - inactive,
            inactive = inactive,
            outOfStock = productCol.countDocuments(and(shop, lte("stockQty", 0.0))).toInt(),
            lowStock = productCol.countDocuments(and(shop, gt("stockQty", 0.0), lowStockExpr())).toInt(),
        )
    }

    /** masterProductId → shop productId for the given master ids already in [shopId]. */
    fun adminShopMasterLinks(shopId: String, masterIds: List<String>): Map<String, String> {
        if (masterIds.isEmpty()) return emptyMap()
        return productCol.find(and(eq("shopId", shopId), `in`("masterProductId", masterIds.take(MAX_CATALOG_PAGE_SIZE))))
            .toList()
            .mapNotNull { p -> p.masterProductId?.let { it to p.id } }
            .toMap()
    }

    fun adminAddShopProductFromMaster(shopId: String, body: AddFromMasterRequest): ProductDto {
        shopCol.find(eq("_id", shopId)).firstOrNull() ?: error("Shop not found")
        val master = masterProductCol.find(eq("_id", body.masterProductId)).firstOrNull()
            ?: error("Master product not found")
        if (productCol.find(and(eq("shopId", shopId), eq("masterProductId", master.id))).firstOrNull() != null) {
            error("${master.name} is already in this shop")
        }
        val doc = ProductDoc(
            id = "prod_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            shopId = shopId,
            name = master.name,
            nameHi = master.nameHi,
            translations = master.translations,
            brandTranslations = master.brandTranslations,
            category = body.category?.takeIf { it.isNotBlank() } ?: DEFAULT_SHOP_CATEGORY,
            unit = master.unit,
            barcode = master.barcode?.takeIf { it.isNotBlank() },
            sellingPrice = (body.sellingPrice ?: master.salePrice).coerceAtLeast(0.0),
            costPrice = (body.costPrice ?: master.cost).coerceAtLeast(0.0),
            stockQty = body.stockQty.coerceAtLeast(0.0),
            lowStockThreshold = (body.lowStockThreshold ?: master.lowStockThreshold).coerceAtLeast(0.0),
            imageUrls = normalizeProductImageUrls(master.imageUrls, master.imageUrl, master.thumbnailUrl),
            variants = master.variants.filter { it.active },
            brandName = master.brandName,
            masterProductId = master.id,
            categoryId = body.categoryId?.takeIf { it.isNotBlank() } ?: master.categoryId.takeIf { it.isNotBlank() },
            subCategoryId = body.subCategoryId?.takeIf { it.isNotBlank() } ?: master.subcategoryId,
        )
        productCol.insertOne(doc)
        recordPriceChange(null, doc)
        return doc.toDto()
    }

    fun adminUpdateShopProductStock(shopId: String, productId: String, body: StockUpdateRequest): ProductDto {
        val byId = and(eq("_id", productId), eq("shopId", shopId))
        val set = body.set
        val delta = body.delta
        when {
            set != null -> {
                require(set >= 0.0) { "Stock can't be negative" }
                if (productCol.updateOne(byId, set("stockQty", set)).matchedCount == 0L) error("Product not found")
            }
            delta != null && delta != 0.0 -> {
                // Atomic: a stock-out only applies while enough stock remains.
                val guard = if (delta < 0.0) and(byId, gte("stockQty", -delta)) else byId
                if (productCol.updateOne(guard, inc("stockQty", delta)).matchedCount == 0L) {
                    productCol.find(byId).firstOrNull() ?: error("Product not found")
                    error("Not enough stock to remove ${-delta}")
                }
            }
            else -> error("Nothing to update")
        }
        return productCol.find(byId).firstOrNull()?.toDto() ?: error("Product not found")
    }

    fun adminSetShopProductActive(shopId: String, productId: String, active: Boolean): ProductDto {
        val byId = and(eq("_id", productId), eq("shopId", shopId))
        if (productCol.updateOne(byId, set("active", active)).matchedCount == 0L) error("Product not found")
        return productCol.find(byId).firstOrNull()!!.toDto()
    }

    fun adminEditShopProduct(shopId: String, productId: String, body: ShopProductEdit): ProductDto {
        val byId = and(eq("_id", productId), eq("shopId", shopId))
        val existing = productCol.find(byId).firstOrNull() ?: error("Product not found")
        require(body.name.isNotBlank()) { "Name is required" }
        require(body.sellingPrice >= 0.0 && body.costPrice >= 0.0 && body.lowStockThreshold >= 0.0) {
            "Prices and low-stock level can't be negative"
        }
        val next = existing.copy(
            name = body.name.trim(),
            nameHi = body.nameHi.trim(),
            translations = body.translations?.let { cleanTranslations(it, body.nameHi) } ?: existing.translations,
            category = body.category.ifBlank { existing.category },
            categoryId = body.categoryId?.let { it.ifBlank { null } } ?: existing.categoryId,
            subCategoryId = if (body.categoryId != null) body.subCategoryId?.ifBlank { null } else existing.subCategoryId,
            brandName = body.brandName.trim(),
            barcode = body.barcode?.trim()?.takeIf { it.isNotEmpty() },
            sellingPrice = body.sellingPrice,
            costPrice = body.costPrice,
            lowStockThreshold = body.lowStockThreshold,
        )
        productCol.replaceOne(byId, next)
        recordPriceChange(existing, next)
        return next.toDto()
    }

    private fun lowStockExpr(): Bson = Document("\$expr", Document("\$lte", listOf("\$stockQty", "\$lowStockThreshold")))

    fun shopProductDetail(shopId: String, productId: String): ProductDetailDto {
        val product = productCol.find(and(eq("_id", productId), eq("shopId", shopId), ne("active", false)))
            .firstOrNull() ?: error("Product not found")
        val master = product.masterProductId?.let { masterProductCol.find(eq("_id", it)).firstOrNull() }
            ?: product.barcode?.takeIf { it.isNotBlank() }
                ?.let { masterProductCol.find(eq("barcode", it)).firstOrNull() }
            ?: masterProductCol.find(
                regex("name", "^${java.util.regex.Pattern.quote(product.name.trim())}$", "i"),
            ).firstOrNull()
        val dto = listOf(product.toDto()).withOffers(shopId).first()
        val images = dto.imageUrls.ifEmpty {
            master?.let { assets.toUrls(normalizeProductImageUrls(it.imageUrls, it.imageUrl, it.thumbnailUrl)) }
                .orEmpty()
        }
        return ProductDetailDto(
            product = dto.copy(imageUrls = images),
            brandName = master?.let { it.brandTranslations.localized(it.brandName) }.orEmpty(),
            companyName = master?.let { it.companyTranslations.localized(it.companyName) }.orEmpty(),
            description = master?.let { it.descriptionTranslations.localized(it.description) }.orEmpty(),
            sku = master?.sku.orEmpty(),
            tags = master?.tags.orEmpty(),
            weightKg = master?.weightKg ?: 0.0,
            dimensions = master?.dimensions.orEmpty(),
            variants = dto.variants,
            priceHistory = priceHistory(product),
            categoryName = (product.categoryId?.takeIf { it.isNotBlank() } ?: master?.categoryId?.takeIf { it.isNotBlank() })
                ?.let { id -> categoryCol.find(eq("_id", id)).firstOrNull()?.let { it.translations.localized(it.name) } }
                .orEmpty(),
        )
    }

    private fun priceHistory(product: ProductDoc, now: Long = System.currentTimeMillis()): List<PricePointDto> {
        val since = now - PRICE_HISTORY_WINDOW_MS
        val baseline = priceHistoryCol.find(and(eq("productId", product.id), lt("at", since)))
            .sort(Sorts.descending("at")).limit(1).firstOrNull()
        val inWindow = priceHistoryCol.find(and(eq("productId", product.id), gte("at", since)))
            .sort(Sorts.ascending("at")).toList()
        val points = listOfNotNull(baseline?.let { PricePointDto(since, it.price) }) +
            inWindow.map { PricePointDto(it.at, it.price) }
        val current = product.displayPrice()
        return if (points.lastOrNull()?.price == current) points else points + PricePointDto(now, current)
    }

    private fun ProductDoc.displayPrice(): Double =
        variants.filter { it.active && it.price > 0.0 }.minOfOrNull { it.price } ?: sellingPrice

    private fun recordPriceChange(previous: ProductDoc?, next: ProductDoc) {
        val price = next.displayPrice()
        if (previous != null && previous.displayPrice() == price) return
        priceHistoryCol.insertOne(
            PriceHistoryDoc(security.randomId("ph"), next.shopId, next.id, price, System.currentTimeMillis()),
        )
    }

    fun offers(shopId: String): List<OfferDto> {
        val live = liveOffers(shopId).sortedByDescending { it.headlineRank() }
        val productIds = live.filter { it.scope == OfferScope.PRODUCT }.flatMap { it.productIds }.toSet()
        val products = if (productIds.isEmpty()) {
            emptyMap()
        } else {
            productCol.find(and(eq("shopId", shopId), `in`("_id", productIds), ne("active", false))).toList()
                .map { it.toDto() }
                .withOffers(shopId)
                .associateBy { it.id }
        }
        return live.map {
            OfferDto(
                id = it.id,
                title = it.title,
                description = it.description,
                discountPercent = if (it.discountType == OfferType.PERCENT) it.value else 0.0,
                scope = it.scope,
                discountType = it.discountType,
                value = it.value,
                minBillAmount = it.minBillAmount,
                endsAtEpochMs = it.endsAt,
                products = if (it.scope == OfferScope.PRODUCT) it.productIds.mapNotNull(products::get) else emptyList(),
            )
        }
    }

    /** Percent-equivalent size for ranking offers; a FLAT offer is measured against its minimum bill when set. */
    private fun OfferDoc.headlineRank(): Double = when {
        discountType != OfferType.FLAT -> value
        minBillAmount > 0.0 -> value * 100.0 / minBillAmount
        else -> value
    }

    private fun liveOffers(shopId: String, now: Long = System.currentTimeMillis()): List<OfferDoc> =
        offerCol.find(eq("shopId", shopId)).toList().filter { it.isLive(now) }

    /** The stricter of the platform-wide and the shop's own minimum. */
    private fun ShopDoc.effectiveMinOrder(settings: PlatformSettingsDoc): Double =
        maxOf(settings.minOrderValueInr, minOrderValueInr)

    fun quote(userId: String, request: QuoteRequest): QuoteDto {
        me(userId)
        val shop = shopById(request.shopId)
        val resolved = resolveLines(request.shopId, request.items)
        val lines = resolved.map { PricedLine(it.product.id, it.unitPrice, it.quantity) }
        val subtotal = lines.sumOf { it.lineTotal }
        val dist = haversine(request.userLat, request.userLng, shop.lat, shop.lng)
        val discount = offerDiscount(liveOffers(request.shopId), lines, shop.discountPercent)
        val settings = platform()
        val freeByShop = shop.freeDeliveryEnabled && subtotal - discount + QTY_EPSILON >= shop.freeDeliveryAboveInr
        val weightKg = resolved.sumOf { it.weightKg() }
        // Free delivery waives the distance charge only; carrying a heavy order still costs the rider.
        val heavy = if (request.selfPickup) 0.0 else settings.heavySurcharge(weightKg)
        val delivery = heavy + if (request.selfPickup || freeByShop) 0.0 else settings.deliveryCharge(dist, subtotal - discount)
        val fee = settings.platformFeeInr
        return QuoteDto(
            itemsSubtotal = subtotal,
            discount = discount,
            platformFee = fee,
            deliveryCharge = delivery,
            payable = (subtotal - discount + fee + delivery).coerceAtLeast(0.0),
            deliveryDistanceKm = dist,
            paymentMode = if (request.paymentFlow >= PAYMENT_FLOW_INTENT) settings.paymentMode else PaymentMode.RAZORPAY,
            weightKg = weightKg,
            heavySurcharge = heavy,
        )
    }

    /** Non-payment checks (profile, cart, stock, delivery radius). Call before creating a Razorpay order. */
    fun validateCheckout(userId: String, request: PlaceOrderRequest): CustomerDto {
        require(request.items.isNotEmpty()) { "Cart is empty" }
        val settings = platform()
        require(settings.onlineOrderingEnabled) {
            settings.orderingPausedMessage.ifBlank { "Online ordering is paused. Please try again later." }
        }
        val customer = me(userId)
        require(customer.name.isNotBlank() && customer.address.isNotBlank()) { "Complete your profile" }
        val shop = shopById(request.shopId)
        require(shop.openNow()) { "${shop.name} is closed and not taking orders right now." }
        if (request.payAtCollect) {
            require(request.selfPickup && shop.payAtCollectEnabled) { "Pay at collection is not available for this shop" }
        } else {
            require(shop.paymentsEnabled) { "${shop.name} is not accepting online payments right now." }
            when (settings.paymentMode) {
                PaymentMode.DIRECT_UPI -> require(shop.directUpi() != null) { "${shop.name} has not set up UPI payments yet." }
                PaymentMode.CASHFREE -> require(cashfree.enabled || shop.directUpi() != null) {
                    "Online payments are not available right now."
                }
            }
        }
        if (request.selfPickup) {
            require(shop.selfCollectEnabled || !shop.deliveryAvailableNow()) { "This shop does not offer self-collection" }
        } else {
            require(shop.deliveryAvailableNow()) {
                "This shop is not delivering right now. Order for pickup and collect at the shop."
            }
            val drop = resolveDrop(customer, request)
            val dist = haversine(drop.lat, drop.lng, shop.lat, shop.lng)
            require(dist <= shop.deliveryRadiusKm) { "Out of shop delivery range" }
        }
        val lines = resolveLines(request.shopId, request.items)
        val minOrder = shop.effectiveMinOrder(settings)
        if (minOrder > 0) {
            require(lines.sumOf { it.lineTotal } + QTY_EPSILON >= minOrder) {
                "Minimum order value is ₹${minOrder.toLong()}"
            }
        }
        lines
            .groupBy { it.product.id to it.stockVariant?.id }
            .values
            .forEach { group ->
                val first = group.first()
                require(first.available + QTY_EPSILON >= group.sumOf { it.stockUnits }) { "${first.displayName} is out of stock" }
            }
        return customer
    }

    private data class ResolvedLine(val product: ProductDoc, val variant: ProductVariantDoc?, val quantity: Double) {
        val unitPrice: Double get() = variant?.price ?: product.sellingPrice
        val lineTotal: Double get() = unitPrice * quantity
        /** A bundle linked to a pack variant (carton of 24) holds no stock of its own; the pack does. */
        val stockVariant: ProductVariantDoc? get() = variant
            ?.takeIf { it.sellMode == VARIANT_BUNDLE && it.bundleCount > 0 && it.baseVariantId.isNotBlank() }
            ?.let { bundle -> product.variants.firstOrNull { it.id == bundle.baseVariantId } }
            ?: variant
        /** Approximate kg (litre ≈ kg); pieces without a pack size weigh 0. */
        fun weightKg(): Double {
            fun kg(amount: Double, unit: String) = when (unit.uppercase()) {
                "KG", "LITRE" -> amount
                "GRAM" -> amount / 1000.0
                else -> 0.0
            }
            val v = variant ?: return kg(quantity, product.unit)
            val pack = stockVariant ?: v
            return when {
                v.sellMode == VARIANT_LOOSE -> kg(quantity, v.baseUnit.ifBlank { "KG" })
                pack !== v -> stockUnits * kg(pack.packSize, pack.packUnit)
                else -> quantity * kg(v.packSize, v.packUnit)
            }
        }
        /** Quantity in [stockVariant] units: packs for a linked bundle, else the line quantity. */
        val stockUnits: Double get() = if (stockVariant !== variant) quantity * (variant?.bundleCount ?: 1) else quantity
        val available: Double get() = stockVariant?.stockQty ?: product.stockQty
        val displayName: String get() = variant?.let { "${product.name} (${it.name})" } ?: product.name
    }

    /** Prices every cart line from the shop's own catalog; [PlaceOrderItemDto.variantId] picks the option. */
    private fun resolveLines(shopId: String, items: List<PlaceOrderItemDto>): List<ResolvedLine> {
        val ids = items.map { it.productId }.distinct()
        val products = productCol.find(and(eq("shopId", shopId), `in`("_id", ids))).toList().associateBy { it.id }
        return items.map { line ->
            val product = products[line.productId] ?: error("Unknown product")
            require(product.active) { "${product.name}: currently unavailable" }
            val variant = line.variantId?.takeIf { it.isNotBlank() }?.let { vid ->
                product.variants.firstOrNull { it.id == vid && it.active } ?: error("${product.name}: option unavailable")
            }
            require(line.quantity > 0) { "Invalid quantity" }
            val loose = variant?.sellMode == VARIANT_LOOSE || (variant == null && isLooseUnit(product.unit))
            if (loose && variant != null) {
                require(line.quantity + QTY_EPSILON >= variant.minQty) { "${product.name}: below minimum quantity" }
                require(variant.maxQty <= 0 || line.quantity <= variant.maxQty + QTY_EPSILON) {
                    "${product.name}: above maximum quantity"
                }
            } else if (!loose) {
                require(kotlin.math.abs(line.quantity - kotlin.math.round(line.quantity)) < QTY_EPSILON) { "Invalid quantity" }
            }
            ResolvedLine(product, variant, line.quantity)
        }.also { resolved ->
            resolved.groupBy { it.product.id }.values.forEach { group ->
                val product = group.first().product
                val limit = product.maxPerOrder
                require(limit <= 0 || group.sumOf { it.quantity } <= limit + QTY_EPSILON) {
                    "${product.name}: you can order at most ${formatQty(limit)} ${product.unit.lowercase()} per order."
                }
            }
        }
    }

    private fun formatQty(value: Double): String =
        if (kotlin.math.abs(value - kotlin.math.round(value)) < QTY_EPSILON) kotlin.math.round(value).toLong().toString() else value.toString()

    private fun isLooseUnit(unit: String): Boolean = unit.uppercase() in LOOSE_UNITS

    private fun deductStock(lines: List<ResolvedLine>) {
        lines.groupBy { it.product.id to it.stockVariant?.id }.values.forEach { group ->
            val first = group.first()
            val left = (first.available - group.sumOf { it.stockUnits }).coerceAtLeast(0.0)
            val variant = first.stockVariant
            if (variant == null) {
                productCol.updateOne(eq("_id", first.product.id), set("stockQty", left))
            } else {
                productCol.updateOne(
                    and(eq("_id", first.product.id), eq("variants.id", variant.id)),
                    set("variants.$.stockQty", left),
                )
            }
        }
    }

    suspend fun createRazorpay(userId: String, request: CreateRazorpayRequest): RazorpayOrderDto {
        require(request.amountPaise > 0) { "Invalid amount" }
        val shop = shopById(request.shopId)
        require(shop.paymentsEnabled) { "Payments are disabled for this shop" }
        val shopUpi = shop.upiId.ifBlank { config.defaultShopUpi }
        val orderId = security.createRazorpayOrder(
            request.amountPaise,
            "u_${userId.take(8)}_${System.currentTimeMillis()}",
            notes = mapOf(
                "shop_id" to shop.id,
                "shop_upi" to shopUpi,
            ),
        )
        return RazorpayOrderDto(orderId, request.amountPaise, "INR", config.razorpayKeyId)
    }

    fun verifyPayment(orderId: String, paymentId: String, signature: String): Boolean =
        security.verifyRazorpaySignature(orderId, paymentId, signature)

    suspend fun placeOrder(userId: String, request: PlaceOrderRequest): OrderDto {
        if (request.payAtCollect) return placePayAtCollectOrder(userId, request)
        val settings = platform()
        // Older apps always pay through Razorpay first; honour that payment whatever the current mode.
        val mode = if (request.razorpayPaymentId.isNullOrBlank()) settings.paymentMode else PaymentMode.RAZORPAY
        if (mode == PaymentMode.RAZORPAY) {
            if (config.paymentsEnabled) {
                val orderId = request.razorpayOrderId ?: error("Missing Razorpay order id")
                val paymentId = request.razorpayPaymentId ?: error("Missing Razorpay payment id")
                val signature = request.razorpaySignature ?: error("Missing Razorpay signature")
                require(security.verifyRazorpaySignature(orderId, paymentId, signature)) { "Payment signature mismatch" }
            } else if (!config.devAuth) {
                error("Payments are not configured")
            }
        }
        require(mode == PaymentMode.RAZORPAY) { "Payment not completed. Please try again." }
        val customer = validateCheckout(userId, request)
        val drop = resolveDrop(customer, request)
        val shop = shopById(request.shopId)
        val shopUpi = shop.upiId.ifBlank { config.defaultShopUpi }
        val q = quote(userId, QuoteRequest(request.shopId, request.items, drop.lat, drop.lng, request.selfPickup))
        val resolved = resolveLines(request.shopId, request.items)
        val id = security.newOrderId()
        val now = System.currentTimeMillis()
        val paymentMethod = if (request.razorpayPaymentId.isNullOrBlank()) PaymentMethod.COD else PaymentMethod.RAZORPAY
        deductStock(resolved)
        orderCol.insertOne(
            newOnlineOrder(
                id = id,
                userId = userId,
                customer = customer,
                drop = drop,
                shop = shop,
                request = request,
                resolved = resolved,
                quote = q,
                now = now,
            ).copy(
                paymentId = request.razorpayPaymentId ?: "pay_dev",
                paymentMethod = paymentMethod,
                razorpayOrderId = request.razorpayOrderId,
                shopUpi = shopUpi,
            ),
        )
        txnCol.insertOne(TxnDoc(security.randomId("txn"), id, userId, q.payable, "Order $id", now))
        publishOrderUpdate(id, previousStatus = null)
        if (config.paymentsEnabled) {
            runCatching {
                security.transferToShopUpi(
                    shopName = shop.name,
                    upiId = shopUpi,
                    amountPaise = (q.payable * 100).toLong(),
                    paymentId = request.razorpayPaymentId.orEmpty(),
                )
            }
        }
        return getOrder(id)
    }

    /** Self-collection order with no online payment: the shop takes cash/UPI at the counter on pickup. */
    private fun placePayAtCollectOrder(userId: String, request: PlaceOrderRequest): OrderDto {
        val customer = validateCheckout(userId, request)
        val drop = resolveDrop(customer, request)
        val shop = shopById(request.shopId)
        val q = quote(userId, QuoteRequest(request.shopId, request.items, drop.lat, drop.lng, selfPickup = true))
        val resolved = resolveLines(request.shopId, request.items)
        val id = security.newOrderId()
        deductStock(resolved)
        orderCol.insertOne(
            newOnlineOrder(id, userId, customer, drop, shop, request, resolved, q, System.currentTimeMillis())
                .copy(paymentMethod = PaymentMethod.PAY_AT_SHOP),
        )
        publishOrderUpdate(id, previousStatus = null)
        return getOrder(id)
    }

    /** Shop packed a self-collection order: flags it and tells the customer to come with the OTP. */
    fun markReadyForPickup(shopId: String, orderId: String): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.shopId == shopId) { "Forbidden" }
        require(row.selfPickup && row.status in setOf("ACCEPTED", "PACKING")) { "Order is not a pickup order" }
        orderCol.updateOne(eq("_id", orderId), combine(set("readyForPickup", true), set("status", "PACKING")))
        publishOrderUpdate(orderId, row.status, always = true, readyForPickup = true)
        return getOrder(orderId)
    }

    /** RECEIVED online order built from server-priced [resolved] lines; payment fields are set by the caller. */
    private fun newOnlineOrder(
        id: String,
        userId: String,
        customer: CustomerDto,
        drop: DropPoint,
        shop: ShopDoc,
        request: PlaceOrderRequest,
        resolved: List<ResolvedLine>,
        quote: QuoteDto,
        now: Long,
    ): OrderDoc {
        val items = resolved.map { line ->
            val image = (line.variant?.imageUrls.orEmpty() + line.product.imageUrls).firstOrNull { assets.isValidRef(it) }
            OrderItemDto(
                productId = line.product.id,
                productName = line.product.name,
                unit = line.variant?.baseUnit?.takeIf { line.variant.sellMode == VARIANT_LOOSE } ?: line.product.unit,
                quantity = line.quantity,
                unitPrice = line.unitPrice,
                imageUrl = image?.let { assets.toUrl(it) },
                variantId = line.variant?.id,
                variantLabel = line.variant?.name,
                sellMode = line.variant?.sellMode,
            )
        }
        return OrderDoc(
            id = id,
            shopId = request.shopId,
            customerId = userId,
            status = "RECEIVED",
            channel = "ONLINE",
            customerName = customer.name,
            customerPhone = customer.phone,
            customerLat = drop.lat,
            customerLng = drop.lng,
            deliveryAddress = if (request.selfPickup) shop.address else drop.formatted,
            dropoffInstructions = if (request.selfPickup) {
                "Customer will collect at the shop"
            } else {
                "Drop at doorstep unless customer says otherwise"
            },
            selfPickup = request.selfPickup,
            deliveryOtp = security.deliveryOtp(),
            createdAt = now,
            items = items,
            quote = quote,
        )
    }

    fun getOrder(orderId: String): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        return row.toDto()
    }

    // ---- Payment transactions (DIRECT_UPI / CASHFREE): pay first, order created only on success ----

    /**
     * Starts (or retries under the same id) a payment transaction: prices the cart, holds stock and
     * returns the UPI link to open. The shop order is created only once the payment succeeds.
     */
    suspend fun createPaymentIntent(userId: String, request: PlaceOrderRequest): PaymentIntentDto {
        val settings = platform()
        require(settings.paymentMode != PaymentMode.RAZORPAY) { "Please pay with online checkout" }
        val retry = request.retryIntentId?.takeIf { it.isNotBlank() }?.let { id ->
            val row = intentCol.find(eq("_id", id)).firstOrNull() ?: error("Payment not found")
            require(row.customerId == userId) { "Forbidden" }
            when (row.status) {
                IntentStatus.PENDING, IntentStatus.SUCCESS -> return row.toDto()
                IntentStatus.FAILED -> row
                else -> null
            }
        }
        val customer = validateCheckout(userId, request)
        val drop = resolveDrop(customer, request)
        val shop = shopById(request.shopId)
        val q = quote(userId, QuoteRequest(request.shopId, request.items, drop.lat, drop.lng, request.selfPickup))
        val resolved = resolveLines(request.shopId, request.items)
        val now = System.currentTimeMillis()
        val id = retry?.id ?: newIntentId()
        val attempt = newAttempt(id, (retry?.attempts?.size ?: 0) + 1, q.payable, shop, customer, settings, now)
        val next = PaymentIntentDoc(
            id = id,
            orderId = retry?.orderId ?: security.newOrderId(),
            customerId = userId,
            customerName = customer.name,
            customerPhone = customer.phone,
            shopId = shop.id,
            shopName = shop.name,
            payeeUpi = if (attempt.method == PaymentMethod.UPI_DIRECT) shop.directUpi() else null,
            request = request.copy(retryIntentId = null, razorpayOrderId = null, razorpayPaymentId = null, razorpaySignature = null),
            order = newOnlineOrder(retry?.orderId ?: "", userId, customer, drop, shop, request, resolved, q, now),
            amountInr = q.payable,
            status = IntentStatus.PENDING,
            stockHeld = true,
            attempts = retry?.attempts.orEmpty() + attempt,
            refundId = retry?.refundId,
            createdAt = retry?.createdAt ?: now,
            updatedAt = retry?.nextStamp() ?: now,
        ).let { it.copy(order = it.order.copy(id = it.orderId)) }
        deductStock(resolved)
        val saved = if (retry == null) {
            runCatching { intentCol.insertOne(next) }.isSuccess
        } else {
            casIntent(retry, next)
        }
        if (!saved) {
            restoreStock(next.order.items)
            error("This payment is already being processed. Please wait.")
        }
        notifyIntent(next)
        if (attempt.method == PaymentMethod.UPI_DIRECT) {
            push.paymentToConfirm(shop.id, id, customer.name, q.payable, utr = null)
        }
        return next.toDto()
    }

    fun paymentIntent(userId: String, intentId: String): PaymentIntentDto {
        val row = intentCol.find(eq("_id", intentId)).firstOrNull() ?: error("Payment not found")
        require(row.customerId == userId) { "Forbidden" }
        return row.toDto()
    }

    /** Re-checks Cashfree (webhooks can lag or be unreachable); no-op for DIRECT_UPI. */
    suspend fun refreshPaymentIntent(userId: String, intentId: String): PaymentIntentDto {
        val row = intentCol.find(eq("_id", intentId)).firstOrNull() ?: error("Payment not found")
        require(row.customerId == userId) { "Forbidden" }
        val fresh = syncGateway(row)
        val last = fresh.attempts.lastOrNull()
        if (fresh.status == IntentStatus.PENDING && (last == null || last.expiresAt <= System.currentTimeMillis())) {
            failIntent(fresh, FAIL_NOT_RECEIVED)
            return intentCol.find(eq("_id", intentId)).firstOrNull()?.toDto() ?: fresh.toDto()
        }
        return fresh.toDto()
    }

    /** Customer's checkouts that did not become an order (pending, failed, refunded); successful ones show as orders. */
    fun customerPaymentIntents(userId: String): List<PaymentIntentDto> {
        val since = System.currentTimeMillis() - CUSTOMER_INTENT_WINDOW_MS
        return intentCol.find(
            and(eq("customerId", userId), gt("createdAt", since), ne("status", IntentStatus.SUCCESS)),
        ).sort(Sorts.descending("createdAt")).limit(CUSTOMER_INTENT_LIMIT).toList().map { it.toDto() }
    }

    /** Customer reports the UPI reference (UTR) of a DIRECT_UPI payment; the shop matches it in its bank app. */
    fun submitIntentUtr(userId: String, intentId: String, utr: String): PaymentIntentDto {
        val ref = utr.trim().uppercase()
        require(ref.length in 6..35 && ref.all { it.isLetterOrDigit() }) { "Enter the 12-digit UPI reference number (UTR)" }
        repeat(CAS_RETRIES) {
            val row = intentCol.find(eq("_id", intentId)).firstOrNull() ?: error("Payment not found")
            require(row.customerId == userId) { "Forbidden" }
            val last = row.attempts.lastOrNull()
            require(last?.method == PaymentMethod.UPI_DIRECT && row.status in UTR_STATUSES) {
                "This payment is not waiting for a UPI reference"
            }
            val next = row.copy(
                attempts = row.attempts.dropLast(1) + last!!.copy(utr = ref),
                updatedAt = row.nextStamp(),
            )
            if (casIntent(row, next)) {
                notifyIntent(next, pushCustomer = false)
                push.paymentToConfirm(row.shopId, row.id, row.customerName, row.amountInr, ref)
                return next.toDto()
            }
        }
        error("Please try again")
    }

    /** DIRECT_UPI transactions the shop still has to confirm (pending, or failed in the last day with a UTR). */
    fun shopPaymentIntents(shopId: String): List<PaymentIntentDto> {
        val since = System.currentTimeMillis() - LATE_CONFIRM_MS
        return intentCol.find(
            and(
                eq("shopId", shopId),
                or(eq("status", IntentStatus.PENDING), and(eq("status", IntentStatus.FAILED), gt("updatedAt", since))),
            ),
        ).sort(Sorts.descending("createdAt")).limit(SHOP_INTENT_LIMIT).toList()
            .filter { row ->
                val last = row.attempts.lastOrNull()
                last?.method == PaymentMethod.UPI_DIRECT &&
                    (row.status == IntentStatus.PENDING || !last.utr.isNullOrBlank())
            }
            .map { it.toDto() }
    }

    /** Shop saw the money in its own bank / UPI app; creates the order (also for late payments). */
    suspend fun shopConfirmIntent(shopId: String, intentId: String): PaymentIntentDto {
        val row = intentCol.find(eq("_id", intentId)).firstOrNull() ?: error("Payment not found")
        require(row.shopId == shopId) { "Forbidden" }
        val last = row.attempts.lastOrNull()
        require(last?.method == PaymentMethod.UPI_DIRECT) { "This payment is confirmed automatically" }
        require(row.status in UTR_STATUSES) { "This payment is already closed" }
        val ref = last!!.utr?.let { "utr_$it" } ?: "upi_${row.id}_${last.no}"
        return (succeedIntent(row.id, last.no, ref) ?: row).toDto()
    }

    fun shopRejectIntent(shopId: String, intentId: String): PaymentIntentDto {
        val row = intentCol.find(eq("_id", intentId)).firstOrNull() ?: error("Payment not found")
        require(row.shopId == shopId) { "Forbidden" }
        require(row.status == IntentStatus.PENDING) { "This payment is already closed" }
        failIntent(row, FAIL_SHOP_NOT_RECEIVED)
        return intentCol.find(eq("_id", intentId)).first().toDto()
    }

    /** Signature-checked; the payment status is re-read from Cashfree instead of trusting the body. */
    suspend fun handleCashfreeWebhook(timestamp: String, rawBody: String, signature: String): Boolean {
        if (!cashfree.verifyWebhook(timestamp, rawBody, signature)) return false
        val gatewayOrderId = cashfree.webhookOrderId(rawBody) ?: return true
        if (gatewayOrderId.startsWith(REPAY_GATEWAY_PREFIX)) {
            onRepaymentWebhook?.invoke(gatewayOrderId)
            return true
        }
        val intentId = gatewayOrderId.substringBeforeLast('_')
        val attemptNo = gatewayOrderId.substringAfterLast('_').toIntOrNull() ?: return true
        if (cashfree.orderStatus(gatewayOrderId) == CashfreeGateway.ORDER_PAID) {
            succeedIntent(intentId, attemptNo, "cf_$gatewayOrderId")
        }
        return true
    }

    /**
     * Browser came back from Cashfree checkout: re-check the gateway now (webhooks can lag) and return the
     * payment transaction id to hand back to the app, or null for an unknown order.
     */
    suspend fun cashfreeReturn(gatewayOrderId: String): String? {
        if (!GATEWAY_ORDER_ID.matches(gatewayOrderId)) return null
        val row = intentCol.find(eq("_id", gatewayOrderId.substringBeforeLast('_'))).firstOrNull() ?: return null
        if (row.status == IntentStatus.PENDING) runCatching { syncGateway(row) }
            .onFailure { println("Cashfree return check failed for ${row.id}: ${it.message}") }
        return row.id
    }

    /**
     * Sweeper: fails transactions whose window passed (after a last Cashfree check), finishes order
     * inserts interrupted by a crash, and retries settlements.
     */
    suspend fun expirePaymentIntents() {
        val now = System.currentTimeMillis()
        intentCol.find(eq("status", IntentStatus.PENDING)).toList().forEach { row ->
            runCatching {
                val last = row.attempts.lastOrNull()
                val fresh = if (last?.gatewayOrderId != null && now - last.startedAt > GATEWAY_POLL_AFTER_MS) {
                    syncGateway(row)
                } else {
                    row
                }
                if (fresh.status == IntentStatus.PENDING && (last == null || last.expiresAt <= now)) {
                    failIntent(fresh, FAIL_NOT_RECEIVED)
                }
            }.onFailure { println("Payment sweep failed for ${row.id}: ${it.message}") }
        }
        intentCol.find(and(eq("status", IntentStatus.SUCCESS), eq("orderPlaced", false))).toList().forEach { row ->
            runCatching { placeIntentOrder(row) }.onFailure { println("Order insert retry failed for ${row.id}: ${it.message}") }
        }
        runCatching { retrySettlements(now) }.onFailure { println("Settlement sweep failed: ${it.message}") }
    }

    private suspend fun newAttempt(
        intentId: String,
        no: Int,
        amountInr: Double,
        shop: ShopDoc,
        customer: CustomerDto,
        settings: PlatformSettingsDoc,
        now: Long,
    ): PaymentAttemptDoc {
        val expiresAt = now + settings.paymentWindowMinutes.coerceIn(1, MAX_PAYMENT_WINDOW_MIN) * 60_000L
        if (settings.paymentMode == PaymentMode.CASHFREE && cashfree.enabled) {
            val gatewayOrderId = "${intentId}_$no"
            val uri = runCatching {
                cashfree.createUpiIntent(
                    gatewayOrderId = gatewayOrderId,
                    amountInr = amountInr,
                    customerId = customer.id,
                    customerName = customer.name,
                    customerPhone = customer.phone,
                    note = "Jansho ${shop.name} $intentId",
                    expiresAtMs = expiresAt,
                )
            }.onFailure { println("Cashfree UPI intent failed for $gatewayOrderId: ${it.message}") }.getOrNull()
            if (uri != null) {
                return PaymentAttemptDoc(no, PaymentMethod.CASHFREE, gatewayOrderId, uri, now, expiresAt)
            }
        }
        val payee = shop.directUpi() ?: error("Online payments are not available right now.")
        return PaymentAttemptDoc(
            no = no,
            method = PaymentMethod.UPI_DIRECT,
            upiPayUri = upiPayUri(payee, shop.name, amountInr, intentId),
            startedAt = now,
            expiresAt = expiresAt,
        )
    }

    private suspend fun syncGateway(row: PaymentIntentDoc): PaymentIntentDoc {
        if (row.status !in UTR_STATUSES) return row
        val last = row.attempts.lastOrNull() ?: return row
        val gatewayOrderId = last.gatewayOrderId ?: return row
        if (cashfree.orderStatus(gatewayOrderId) != CashfreeGateway.ORDER_PAID) return row
        return succeedIntent(row.id, last.no, "cf_$gatewayOrderId") ?: row
    }

    /**
     * Idempotent: the first paid attempt flips the transaction to SUCCESS (compare-and-swap) and the order
     * is inserted under the reserved id. A payment after expiry re-takes stock, or is refunded if it is gone;
     * a second paid attempt is refunded.
     */
    private suspend fun succeedIntent(intentId: String, attemptNo: Int, paymentRef: String): PaymentIntentDoc? {
        repeat(CAS_RETRIES) {
            val row = intentCol.find(eq("_id", intentId)).firstOrNull() ?: return null
            val attempt = row.attempts.firstOrNull { it.no == attemptNo } ?: return row
            if (row.status == IntentStatus.SUCCESS || row.status == IntentStatus.REFUNDED) {
                val paid = row.attempts.firstOrNull { it.status == IntentStatus.ATTEMPT_PAID }
                if (paid != null && paid.no != attemptNo && attempt.status != IntentStatus.ATTEMPT_PAID) {
                    val marked = row.copy(
                        attempts = row.attempts.map {
                            if (it.no == attemptNo) it.copy(status = IntentStatus.ATTEMPT_PAID, note = NOTE_DUPLICATE) else it
                        },
                        updatedAt = row.nextStamp(),
                    )
                    if (casIntent(row, marked)) refundAttempt(marked, attempt, NOTE_DUPLICATE)
                }
                return row
            }
            val attempts = row.attempts.map {
                if (it.no == attemptNo) it.copy(status = IntentStatus.ATTEMPT_PAID, gatewayPaymentId = paymentRef) else it
            }
            val stockOk = row.stockHeld || stockAvailable(row.shopId, row.order.items)
            if (!stockOk) {
                val refunded = row.copy(
                    status = IntentStatus.REFUNDED,
                    attempts = attempts,
                    failureReason = FAIL_OUT_OF_STOCK,
                    updatedAt = row.nextStamp(),
                )
                if (!casIntent(row, refunded)) return@repeat
                val refundId = refundAttempt(refunded, attempt, FAIL_OUT_OF_STOCK)
                val done = intentCol.find(eq("_id", intentId)).firstOrNull() ?: refunded
                notifyIntent(done.copy(refundId = refundId ?: done.refundId))
                return done
            }
            val next = row.copy(
                status = IntentStatus.SUCCESS,
                attempts = attempts,
                stockHeld = true,
                failureReason = null,
                updatedAt = row.nextStamp(),
            )
            if (!casIntent(row, next)) return@repeat
            if (!row.stockHeld) deductStock(resolveLines(row.shopId, row.order.items.toPlaceItems()))
            placeIntentOrder(next)
            return next
        }
        return intentCol.find(eq("_id", intentId)).firstOrNull()
    }

    /** Inserts the paid order (duplicate inserts are ignored) and tells the shop and the customer. */
    private fun placeIntentOrder(intent: PaymentIntentDoc) {
        val attempt = intent.attempts.firstOrNull { it.status == IntentStatus.ATTEMPT_PAID } ?: intent.attempts.last()
        val now = System.currentTimeMillis()
        val inserted = runCatching {
            orderCol.insertOne(
                intent.order.copy(
                    id = intent.orderId,
                    paymentId = attempt.gatewayPaymentId ?: intent.id,
                    paymentMethod = attempt.method,
                    paymentIntentId = intent.id,
                    paymentUtr = attempt.utr,
                    gatewayOrderId = attempt.gatewayOrderId,
                    shopUpi = intent.payeeUpi,
                    createdAt = now,
                ),
            )
        }.fold(
            onSuccess = { true },
            onFailure = { e ->
                if ((e as? MongoWriteException)?.error?.category != ErrorCategory.DUPLICATE_KEY) throw e
                false
            },
        )
        if (inserted) {
            txnCol.insertOne(
                TxnDoc(security.randomId("txn"), intent.orderId, intent.customerId, intent.amountInr, "Order ${intent.orderId}", now),
            )
            publishOrderUpdate(intent.orderId, previousStatus = null)
        }
        intentCol.updateOne(eq("_id", intent.id), set("orderPlaced", true))
        notifyIntent(intent.copy(orderPlaced = true))
    }

    private fun failIntent(row: PaymentIntentDoc, reason: String): Boolean {
        val next = row.copy(
            status = IntentStatus.FAILED,
            stockHeld = false,
            attempts = row.attempts.mapIndexed { i, a ->
                if (i == row.attempts.lastIndex && a.status == IntentStatus.PENDING) a.copy(status = IntentStatus.FAILED, note = reason) else a
            },
            failureReason = reason,
            updatedAt = row.nextStamp(),
        )
        if (!casIntent(row, next)) return false
        if (row.stockHeld) restoreStock(row.order.items)
        notifyIntent(next)
        return true
    }

    /** Gateway refund for one paid attempt; DIRECT_UPI money is with the shop, which refunds by UPI. */
    private suspend fun refundAttempt(row: PaymentIntentDoc, attempt: PaymentAttemptDoc, reason: String): String? {
        val gatewayOrderId = attempt.gatewayOrderId ?: return null
        val refundId = runCatching { cashfree.refund(gatewayOrderId, row.amountInr, "rf_$gatewayOrderId", reason) }
            .onFailure { println("Cashfree refund failed for $gatewayOrderId: ${it.message}") }
            .getOrNull() ?: return null
        intentCol.updateOne(eq("_id", row.id), set("refundId", refundId))
        return refundId
    }

    private fun stockAvailable(shopId: String, items: List<OrderItemDto>): Boolean = runCatching {
        resolveLines(shopId, items.toPlaceItems())
            .groupBy { it.product.id to it.stockVariant?.id }
            .values
            .all { group -> group.first().available + QTY_EPSILON >= group.sumOf { it.stockUnits } }
    }.getOrDefault(false)

    private fun List<OrderItemDto>.toPlaceItems() = map { PlaceOrderItemDto(it.productId, it.quantity, it.variantId) }

    private fun notifyIntent(row: PaymentIntentDoc, pushCustomer: Boolean = true) {
        _paymentEvents.tryEmit(row.toDto())
        if (pushCustomer) push.paymentResult(row.customerId, row.id, row.orderId, row.status, row.shopName, row.amountInr)
    }

    private fun casIntent(old: PaymentIntentDoc, new: PaymentIntentDoc): Boolean =
        intentCol.replaceOne(
            and(eq("_id", old.id), eq("status", old.status), eq("updatedAt", old.updatedAt)),
            new,
        ).modifiedCount > 0

    private fun PaymentIntentDoc.nextStamp(): Long = maxOf(System.currentTimeMillis(), updatedAt + 1)

    private fun newIntentId(): String =
        "PTX" + System.currentTimeMillis().toString(36).uppercase() + security.randomId("p").takeLast(6).uppercase()

    /** Real UPI ID for direct payments; the seeded Razorpay test VPA does not count. */
    private fun ShopDoc.directUpi(): String? = upiId.trim().takeIf { it.contains('@') && it != config.defaultShopUpi }

    private fun upiPayUri(payee: String, payeeName: String, amountInr: Double, ref: String): String {
        fun enc(v: String) = java.net.URLEncoder.encode(v, Charsets.UTF_8).replace("+", "%20")
        val amount = String.format(java.util.Locale.US, "%.2f", amountInr)
        return "upi://pay?pa=${enc(payee)}&pn=${enc(payeeName.take(40))}&am=$amount&cu=INR&tr=${enc(ref)}&tn=${enc("Jansho $ref")}"
    }

    private fun PaymentIntentDoc.toDto(): PaymentIntentDto {
        val last = attempts.lastOrNull()
        return PaymentIntentDto(
            id = id,
            orderId = orderId,
            status = status,
            method = last?.method ?: PaymentMethod.UPI_DIRECT,
            amountInr = amountInr,
            shopId = shopId,
            shopName = shopName,
            customerName = customerName,
            customerPhone = customerPhone,
            payeeUpi = payeeUpi.takeIf { last?.method == PaymentMethod.UPI_DIRECT },
            upiPayUri = last?.upiPayUri?.takeIf { status == IntentStatus.PENDING },
            attemptNo = last?.no ?: 0,
            attemptStartedAtEpochMs = last?.startedAt ?: createdAt,
            expiresAtEpochMs = last?.expiresAt ?: createdAt,
            serverNowEpochMs = System.currentTimeMillis(),
            utr = last?.utr,
            failureReason = failureReason,
            refundId = refundId,
            items = order.items,
            quote = order.quote,
            selfPickup = request.selfPickup,
            addressId = request.addressId,
            deliveryAddress = order.deliveryAddress.orEmpty(),
            createdAtEpochMs = createdAt,
            updatedAtEpochMs = updatedAt,
        )
    }

    // ---- Cashfree Easy Split: shop + partner shares released once the order is delivered ----

    private fun scheduleSettlement(orderId: String) {
        backgroundScope.launch {
            runCatching { settleOrder(orderId) }.onFailure { println("Settlement failed for $orderId: ${it.message}") }
        }
    }

    private suspend fun settleOrder(orderId: String) {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: return
        if (row.paymentMethod != PaymentMethod.CASHFREE || row.gatewayOrderId.isNullOrBlank() || row.status !in SETTLE_STATUSES) return
        val existing = settlementCol.find(eq("_id", orderId)).firstOrNull()
        if (existing != null && existing.status != SettlementStatus.FAILED && existing.status != SettlementStatus.PENDING) return
        val doc = existing ?: newSettlement(row).also { plan ->
            val created = runCatching { settlementCol.insertOne(plan) }.isSuccess
            if (!created) return
        }
        runSplit(doc)
    }

    private fun newSettlement(row: OrderDoc): SettlementDoc {
        val now = System.currentTimeMillis()
        val q = row.quote
        val sale = ((q?.itemsSubtotal ?: 0.0) - (q?.discount ?: 0.0)).coerceAtLeast(0.0)
        val billing = billingCol.find(eq("_id", row.shopId)).firstOrNull()
        val commission = if (billing?.model == BillingModel.COMMISSION) sale * billing.commissionPercent / 100.0 else 0.0
        val shopAmount = (sale - commission).coerceAtLeast(0.0).money()
        val partnerId = row.partnerId?.takeIf { row.deliveryMode == "PARTNER" }
        val partnerAmount = if (partnerId != null) (row.partnerPayoutInr ?: 0.0).coerceAtLeast(0.0).money() else 0.0
        val payable = q?.payable ?: 0.0
        return SettlementDoc(
            orderId = row.id,
            gatewayOrderId = row.gatewayOrderId.orEmpty(),
            shopId = row.shopId,
            shopVendorId = shopCol.find(eq("_id", row.shopId)).firstOrNull()?.cashfreeVendorId.orEmpty(),
            shopAmount = shopAmount,
            partnerId = partnerId,
            partnerVendorId = partnerId?.let { id -> partnerCol.find(eq("_id", id)).firstOrNull()?.cashfreeVendorId }.orEmpty(),
            partnerAmount = partnerAmount,
            platformAmount = (payable - shopAmount - partnerAmount).money(),
            status = SettlementStatus.PENDING,
            createdAt = now,
            updatedAt = now,
        )
    }

    /** Splits what has a vendor id; anything without one is left for a manual payout (status MANUAL). */
    private suspend fun runSplit(doc: SettlementDoc) {
        val now = System.currentTimeMillis()
        val refunded = orderCol.find(eq("_id", doc.orderId)).firstOrNull()?.refundId != null
        val missing = buildList {
            if (doc.shopAmount > 0 && doc.shopVendorId.isBlank()) add("shop")
            if (doc.partnerAmount > 0 && doc.partnerVendorId.isBlank()) add("partner")
        }
        val shares = buildMap {
            if (doc.shopAmount > 0 && doc.shopVendorId.isNotBlank()) put(doc.shopVendorId, doc.shopAmount)
            if (doc.partnerAmount > 0 && doc.partnerVendorId.isNotBlank()) {
                put(doc.partnerVendorId, (this[doc.partnerVendorId] ?: 0.0) + doc.partnerAmount)
            }
        }
        if (refunded || shares.isEmpty()) {
            val note = if (refunded) "Order was refunded; settle manually" else "No Cashfree vendor id for: ${missing.joinToString()}"
            settlementCol.updateOne(
                eq("_id", doc.orderId),
                combine(set("status", SettlementStatus.MANUAL), set("lastError", note), set("updatedAt", now)),
            )
            return
        }
        val result = runCatching { cashfree.split(doc.gatewayOrderId, shares) }
        val update = result.fold(
            onSuccess = {
                combine(
                    set("status", if (missing.isEmpty()) SettlementStatus.SPLIT else SettlementStatus.MANUAL),
                    set("lastError", missing.takeIf { it.isNotEmpty() }?.let { "Pay manually: ${it.joinToString()}" }),
                    set("attempts", doc.attempts + 1),
                    set("updatedAt", now),
                )
            },
            onFailure = {
                combine(
                    set("status", SettlementStatus.FAILED),
                    set("lastError", it.message?.take(300)),
                    set("attempts", doc.attempts + 1),
                    set("updatedAt", now),
                )
            },
        )
        settlementCol.updateOne(eq("_id", doc.orderId), update)
    }

    @Volatile private var lastSettlementScan = 0L

    private suspend fun retrySettlements(now: Long) {
        settlementCol.find(
            and(
                lt("attempts", MAX_SPLIT_ATTEMPTS),
                or(
                    and(eq("status", SettlementStatus.FAILED), lt("updatedAt", now - SPLIT_RETRY_MS)),
                    and(eq("status", SettlementStatus.PENDING), lt("updatedAt", now - SPLIT_RETRY_MS)),
                ),
            ),
        ).toList().forEach { runSplit(it) }
        if (now - lastSettlementScan < SETTLEMENT_SCAN_MS) return
        lastSettlementScan = now
        val due = orderIdCol.find(
            and(
                eq("paymentMethod", PaymentMethod.CASHFREE),
                `in`("status", SETTLE_STATUSES),
                gt("createdAt", now - SETTLEMENT_LOOKBACK_MS),
            ),
        ).projection(include("_id")).map { it.getString("_id") }.toList()
        if (due.isEmpty()) return
        val done = settlementCol.find(`in`("_id", due)).toList().map { it.orderId }.toSet()
        due.filterNot { it in done }.forEach { settleOrder(it) }
    }

    /** Master: Cashfree vendor ids used by Easy Split (vendors are created + KYC'd in the Cashfree dashboard). */
    fun setShopVendorId(shopId: String, vendorId: String) {
        shopById(shopId)
        shopCol.updateOne(eq("_id", shopId), set("cashfreeVendorId", vendorId.trim().take(VENDOR_ID_MAX)))
    }

    fun setPartnerVendorId(partnerId: String, vendorId: String) {
        require(partnerCol.countDocuments(eq("_id", partnerId)) > 0) { "Partner not found" }
        partnerCol.updateOne(eq("_id", partnerId), set("cashfreeVendorId", vendorId.trim().take(VENDOR_ID_MAX)))
    }

    private fun Double.money(): Double = Math.round(this * 100) / 100.0

    /** Inverse of [deductStock] for saved order lines. */
    private fun restoreStock(items: List<OrderItemDto>) {
        items.forEach { item ->
            val product = productCol.find(eq("_id", item.productId)).firstOrNull() ?: return@forEach
            val variant = item.variantId?.let { vid -> product.variants.firstOrNull { it.id == vid } }
            val line = ResolvedLine(product, variant, item.quantity)
            val target = line.stockVariant
            if (target == null) {
                productCol.updateOne(eq("_id", product.id), inc("stockQty", line.stockUnits))
            } else {
                productCol.updateOne(
                    and(eq("_id", product.id), eq("variants.id", target.id)),
                    inc("variants.$.stockQty", line.stockUnits),
                )
            }
        }
    }

    /** Returns the gateway refund id; DIRECT_UPI money sits with the shop, which refunds the customer by UPI. */
    private suspend fun refundPayment(row: OrderDoc, amountPaise: Long, reason: String): String? = when {
        amountPaise <= 0 -> null
        row.paymentMethod == PaymentMethod.UPI_DIRECT -> null
        row.paymentMethod == PaymentMethod.CASHFREE -> runCatching {
            cashfree.refund(row.gatewayOrderId ?: error("Missing gateway order"), amountPaise / 100.0, "rf_${row.id}", reason)
        }.getOrNull()
        else -> runCatching {
            security.refundRazorpayPayment(
                paymentId = row.paymentId.orEmpty(),
                amountPaise = amountPaise,
                notes = mapOf("order_id" to row.id, "reason" to reason),
            )
        }.getOrNull()
    }

    /**
     * Pushes the order's new state to its shop + customer (replaces client polling). No-op when the
     * status did not change unless [always] (partner progress updates shown on the customer screen).
     */
    private fun publishOrderUpdate(
        orderId: String,
        previousStatus: String?,
        partnerTimeout: Boolean = false,
        always: Boolean = false,
        readyForPickup: Boolean = false,
    ) {
        if (previousStatus != null) scheduleSettlement(orderId)
        if (!push.enabled) return
        val row = orderCol.find(eq("_id", orderId)).projection(orderListProjection).firstOrNull() ?: return
        if (row.channel != "ONLINE") return
        if (row.status == previousStatus && !partnerTimeout && !always) return
        push.orderUpdated(
            OrderUpdate(
                orderId = row.id,
                shopId = row.shopId,
                customerId = row.customerId,
                previousStatus = previousStatus,
                status = row.status,
                shopName = shopCol.find(eq("_id", row.shopId)).firstOrNull()?.name.orEmpty(),
                customerName = row.customerName.orEmpty(),
                partnerTimeout = partnerTimeout,
                readyForPickup = readyForPickup,
            ),
        )
    }

    fun customerOrders(userId: String): List<OrderDto> =
        mapOrders(
            orderCol.find(eq("customerId", userId))
                .sort(Sorts.descending("createdAt"))
                .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
                .toList(),
        )

    fun transactions(userId: String): List<TxnDto> {
        val rows = txnCol.find(eq("customerId", userId))
            .sort(Sorts.descending("createdAt"))
            .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
            .toList()
        val orders = rows.map { it.orderId }.distinct().takeIf { it.isNotEmpty() }
            ?.let { ids -> orderCol.find(`in`("_id", ids)).toList().associateBy { it.id } }
            .orEmpty()
        val shopNames = orders.values.map { it.shopId }.distinct().takeIf { it.isNotEmpty() }
            ?.let { ids -> shopCol.find(`in`("_id", ids)).toList().associate { it.id to it.name } }
            .orEmpty()
        return rows.map { txn ->
            val order = orders[txn.orderId]
            TxnDto(
                id = txn.id,
                orderId = txn.orderId,
                amount = txn.amount,
                title = txn.title,
                createdAtEpochMs = txn.createdAt,
                isRefund = txn.title.startsWith("Refund"),
                shopId = order?.shopId,
                shopName = order?.shopId?.let(shopNames::get),
                orderStatus = order?.status,
                paymentMethod = order?.paymentMethod,
                paymentRef = order?.paymentUtr ?: order?.paymentId,
                refundId = order?.refundId,
                itemCount = order?.items?.size ?: 0,
                selfPickup = order?.selfPickup ?: false,
            )
        }
    }

    fun rateOrder(userId: String, orderId: String, stars: Int, comment: String?): OrderDto {
        require(stars in 1..5) { "Stars must be 1-5" }
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.customerId == userId) { "Forbidden" }
        require(row.status in listOf("DELIVERED", "COMPLETED")) { "Rate after delivery" }
        orderCol.replaceOne(eq("_id", orderId), row.copy(ratingStars = stars, ratingComment = comment))
        recalculateShopRating(row.shopId)
        return getOrder(orderId)
    }

    fun shopRatings(shopId: String): List<ShopReviewDto> =
        orderCol.find(
            and(
                eq("shopId", shopId),
                exists("ratingStars", true),
            ),
        )
            .sort(Sorts.descending("createdAt"))
            .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
            .toList()
            .mapNotNull { row ->
                val stars = row.ratingStars ?: return@mapNotNull null
                ShopReviewDto(
                    id = row.id,
                    customerName = row.customerName?.takeIf { it.isNotBlank() } ?: "Customer",
                    stars = stars,
                    comment = row.ratingComment,
                    createdAtEpochMs = row.createdAt,
                    reply = row.ratingReply,
                    replyAtEpochMs = row.ratingReplyAt,
                )
            }

    /** One-way: the shop may set/replace its reply; customers cannot respond to it. */
    fun replyToRating(shopId: String, orderId: String, reply: String): ShopReviewDto {
        val text = reply.trim()
        require(text.isNotEmpty()) { "Reply cannot be empty" }
        require(text.length <= MAX_RATING_REPLY) { "Reply is too long" }
        val row = orderCol.find(and(eq("_id", orderId), eq("shopId", shopId))).firstOrNull()
            ?: error("Rating not found")
        require(row.ratingStars != null) { "Order has no rating" }
        orderCol.updateOne(
            eq("_id", orderId),
            combine(set("ratingReply", text), set("ratingReplyAt", System.currentTimeMillis())),
        )
        return shopRatings(shopId).first { it.id == orderId }
    }

    private fun recalculateShopRating(shopId: String) {
        val rated = orderCol.find(and(eq("shopId", shopId), exists("ratingStars", true))).toList()
        val count = rated.size
        val avg = if (count == 0) 0.0 else rated.mapNotNull { it.ratingStars }.average()
        shopCol.updateOne(
            eq("_id", shopId),
            combine(set("rating", avg), set("ratingCount", count)),
        )
    }

    /** [fromMs] inclusive / [toMs] exclusive bound `createdAt` so reports don't pull the full order history. */
    fun shopOrders(shopId: String, fromMs: Long? = null, toMs: Long? = null): List<OrderDto> =
        mapOrdersWithCustomerRatings(
            orderCol.find(
                and(
                    listOfNotNull(
                        eq("shopId", shopId),
                        eq("channel", "ONLINE"),
                        fromMs?.let { com.mongodb.client.model.Filters.gte("createdAt", it) },
                        toMs?.let { com.mongodb.client.model.Filters.lt("createdAt", it) },
                    ),
                ),
            )
                .sort(Sorts.descending("createdAt"))
                .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
                .toList(),
        )

    /**
     * Paged online orders for the POS. [statuses] empty → all; [query] matches order id, customer
     * name or phone (case-insensitive).
     */
    fun shopOrdersPage(
        shopId: String,
        statuses: List<String>,
        query: String,
        page: Int,
        pageSize: Int,
    ): OrderPageDto {
        val size = pageSize.coerceIn(1, MAX_ORDER_PAGE_SIZE)
        val safePage = page.coerceAtLeast(0)
        val base = and(eq("shopId", shopId), eq("channel", "ONLINE"))
        val parts = mutableListOf(base)
        if (statuses.isNotEmpty()) parts += `in`("status", statuses)
        val q = query.trim()
        if (q.isNotEmpty()) {
            val rx = java.util.regex.Pattern.quote(q)
            parts += com.mongodb.client.model.Filters.or(
                com.mongodb.client.model.Filters.regex("_id", rx, "i"),
                com.mongodb.client.model.Filters.regex("customerName", rx, "i"),
                com.mongodb.client.model.Filters.regex("customerPhone", rx, "i"),
            )
        }
        val filter = and(parts)
        val total = orderCol.countDocuments(filter).toInt()
        val rows = orderCol.find(filter)
            .sort(Sorts.descending("createdAt"))
            .skip(safePage * size)
            .limit(size)
            .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
            .toList()
        val newCount = orderCol.countDocuments(and(base, eq("status", "RECEIVED"))).toInt()
        return OrderPageDto(
            items = mapOrdersWithCustomerRatings(rows),
            page = safePage,
            pageSize = size,
            totalCount = total,
            hasMore = (safePage + 1) * size < total,
            newCount = newCount,
        )
    }

    /** Paged customer order history, newest first. */
    fun customerOrdersPage(userId: String, page: Int, pageSize: Int): OrderPageDto {
        val size = pageSize.coerceIn(1, MAX_ORDER_PAGE_SIZE)
        val safePage = page.coerceAtLeast(0)
        val filter = eq("customerId", userId)
        val total = orderCol.countDocuments(filter).toInt()
        val rows = orderCol.find(filter)
            .sort(Sorts.descending("createdAt"))
            .skip(safePage * size)
            .limit(size)
            .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
            .toList()
        return OrderPageDto(mapOrders(rows), safePage, size, total, (safePage + 1) * size < total)
    }

    suspend fun acceptShopOrder(shopId: String, orderId: String): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.shopId == shopId) { "Forbidden" }
        require(row.status == "RECEIVED" || row.status == "ACCEPTED") { "Cannot accept" }
        orderCol.updateOne(eq("_id", orderId), set("status", "ACCEPTED"))
        publishOrderUpdate(orderId, row.status)
        return getOrder(orderId)
    }

    fun rejectShopOrder(shopId: String, orderId: String, rejectedIds: List<String>, reason: String?): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.shopId == shopId) { "Forbidden" }
        val status: String
        val items = if (rejectedIds.isEmpty()) {
            status = "REJECTED"
            row.items
        } else {
            val kept = row.items.filterNot { it.productId in rejectedIds }
            status = if (kept.isEmpty()) "REJECTED" else "ACCEPTED"
            kept
        }
        orderCol.replaceOne(eq("_id", orderId), row.copy(status = status, items = items, cancelReason = reason))
        publishOrderUpdate(orderId, row.status)
        return getOrder(orderId)
    }

    fun setStatus(shopId: String, orderId: String, status: String): OrderDto {
        val allowed = setOf("ACCEPTED", "PACKING", "LOOKING_FOR_PARTNER", "COMPLETED", "REJECTED")
        require(status in allowed) { "Invalid status" }
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.shopId == shopId) { "Forbidden" }
        if (status == "PACKING") require(row.status == "ACCEPTED" || row.status == "PACKING") { "Accept first" }
        require(row.status != "RETURNED_TO_SHOP") { "Invalid delivery OTP" }
        require(!(status == "COMPLETED" && row.selfPickup && row.channel == "ONLINE")) { "Invalid delivery OTP" }
        orderCol.updateOne(eq("_id", orderId), set("status", status))
        publishOrderUpdate(orderId, row.status)
        return getOrder(orderId)
    }

    /** Still-open online orders older than a day are cancelled, stock restored and a prepaid order refunded. */
    suspend fun cancelExpiredOnlineOrders(now: Long = System.currentTimeMillis()): Int {
        val cutoff = now - 24L * 60L * 60L * 1000L
        val open = listOf("RECEIVED", "ACCEPTED", "PACKING", "LOOKING_FOR_PARTNER", "PAYMENT_PENDING")
        val rows = orderCol.find(
            and(eq("channel", "ONLINE"), `in`("status", open), lt("createdAt", cutoff)),
        ).limit(40).toList()
        var done = 0
        rows.forEach { row ->
            runCatching { cancelShopOrder(row.shopId, row.id, "AUTO_24H") }
                .onSuccess { done++ }
        }
        return done
    }

    suspend fun editShopOrder(shopId: String, orderId: String, body: org.bhargav.jansho.server.dto.EditOrderRequest): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.shopId == shopId) { "Forbidden" }
        require(row.status !in setOf("CANCELLED", "REJECTED")) { "Cannot edit" }
        restoreStock(row.items)
        applyItemStock(body.items, sign = -1.0)
        val itemsTotal = body.items.sumOf { it.quantity * it.unitPrice }
        val quote = row.quote?.let { q ->
            q.copy(
                itemsSubtotal = itemsTotal,
                discount = body.discount,
                payable = (itemsTotal - body.discount + q.platformFee + q.deliveryCharge).coerceAtLeast(0.0),
            )
        }
        var refundId = row.refundId
        if (body.adjustmentAmount < -0.5) {
            val paise = (-body.adjustmentAmount * 100).toLong()
            refundId = refundPayment(row, paise, "ORDER_EDIT") ?: refundId
        }
        orderCol.replaceOne(
            eq("_id", orderId),
            row.copy(
                items = body.items,
                discount = body.discount,
                quote = quote,
                adjustmentAmount = body.adjustmentAmount,
                adjustmentMethod = body.adjustmentMethod,
                adjustedByName = body.adjustedByName,
                paidNow = body.paidNow,
                paidNowMethod = body.paidNowMethod ?: row.paidNowMethod,
                paymentMethod = body.paymentMethod?.takeIf { it.isNotBlank() } ?: row.paymentMethod,
                refundId = refundId,
                syncedAt = System.currentTimeMillis(),
            ),
        )
        publishOrderUpdate(orderId, row.status)
        return getOrder(orderId)
    }

    private fun applyItemStock(items: List<org.bhargav.jansho.server.dto.OrderItemDto>, sign: Double) {
        items.forEach { item ->
            val product = productCol.find(eq("_id", item.productId)).firstOrNull() ?: return@forEach
            val variant = item.variantId?.let { vid -> product.variants.firstOrNull { it.id == vid } }
            val line = ResolvedLine(product, variant, item.quantity)
            val target = line.stockVariant
            val delta = sign * line.stockUnits
            if (target == null) {
                productCol.updateOne(eq("_id", product.id), inc("stockQty", delta))
            } else {
                productCol.updateOne(
                    and(eq("_id", product.id), eq("variants.id", target.id)),
                    inc("variants.$.stockQty", delta),
                )
            }
        }
    }

    suspend fun cancelShopOrder(shopId: String, orderId: String, reason: String?): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.shopId == shopId) { "Forbidden" }
        require(row.status !in setOf("DELIVERED", "COMPLETED", "CANCELLED", "REJECTED")) { "Cannot cancel" }
        val reasonText = reason?.trim().orEmpty().ifBlank { "CANCELLED" }
        val refundPaise = if (row.paymentMethod in GATEWAY_METHODS) refundAmountPaise(row) else 0L
        val refundId = refundPayment(row, refundPaise, reasonText)
        restoreStock(row.items)
        deliveryOfferCol.find(eq("orderId", orderId)).toList().forEach { offer ->
            val keepsReturnEarning = offer.status == "ACCEPTED" && row.returnAcceptedAt != null
            if ((offer.status == "RINGING" || offer.status == "ACCEPTED") && !keepsReturnEarning) {
                deliveryOfferCol.replaceOne(eq("_id", offer.id), offer.copy(status = "CANCELLED"))
            }
        }
        orderCol.replaceOne(
            eq("_id", orderId),
            row.copy(
                status = "CANCELLED",
                cancelReason = reasonText,
                refundId = refundId,
                partnerId = null,
            ),
        )
        if (refundId != null) recordRefundTxn(row, refundPaise)
        publishOrderUpdate(orderId, row.status)
        return getOrder(orderId)
    }

    private fun recordRefundTxn(row: OrderDoc, refundPaise: Long) {
        val customerId = row.customerId ?: return
        if (refundPaise <= 0) return
        txnCol.insertOne(
            TxnDoc(
                security.randomId("txn"),
                row.id,
                customerId,
                refundPaise / 100.0,
                "Refund ${row.id}",
                System.currentTimeMillis(),
            ),
        )
    }

    /** Retries gateway refunds that failed at cancel time; money always goes back to the original payment. */
    suspend fun retryFailedRefunds(): Int {
        val since = System.currentTimeMillis() - REFUND_RETRY_WINDOW_MS
        val pending = orderCol.find(
            and(
                eq("status", "CANCELLED"),
                `in`("paymentMethod", GATEWAY_METHODS.toList()),
                eq("refundId", null),
                gte("createdAt", since),
            ),
        ).toList().filter { !it.paymentId.isNullOrBlank() || !it.gatewayOrderId.isNullOrBlank() }
        var done = 0
        pending.forEach { row ->
            val paise = refundAmountPaise(row)
            val refundId = refundPayment(row, paise, row.cancelReason ?: "CANCELLED") ?: return@forEach
            orderCol.updateOne(eq("_id", row.id), set("refundId", refundId))
            recordRefundTxn(row, paise)
            publishOrderUpdate(row.id, row.status, always = true)
            done++
        }
        return done
    }

    suspend fun requestDelivery(
        shopId: String,
        orderId: String,
        packedProductIds: List<String>? = null,
    ): DeliveryOfferDto {
        val order = getOrder(orderId)
        require(order.shopId == shopId) { "Forbidden" }
        require(!order.selfPickup) { "Pickup order: hand it over at the counter and mark it collected" }
        require(order.status in setOf("PACKING", "LOOKING_FOR_PARTNER")) { "Pack order first" }
        if (packedProductIds != null) {
            val orderItemIds = order.items.map { it.productId }.toSet()
            val packed = packedProductIds.filter { it in orderItemIds }.distinct()
            require(packed.isNotEmpty()) { "Pack at least one item" }
            orderCol.updateOne(eq("_id", orderId), set("packedProductIds", packed))
        }
        val shop = shopById(shopId)
        val now = System.currentTimeMillis()
        val existing = deliveryOfferCol.find(
            and(eq("orderId", orderId), eq("status", "RINGING")),
        ).firstOrNull()
        if (existing != null && existing.expiresAt >= now) {
            orderCol.updateOne(eq("_id", orderId), set("status", "LOOKING_FOR_PARTNER"))
            publishOrderUpdate(orderId, order.status)
            broadcastOffer(existing, shop, order.deliveryAddress.orEmpty())
            return toOfferDto(existing, dummyPartner())
        }
        val expires = now + platform().offerTtlMs
        val offerId = security.randomId("offr")
        val customerLat = order.customerLat ?: shop.lat
        val customerLng = order.customerLng ?: shop.lng
        // Stored drop = shop→customer. Partner→shop is computed per partner in toOfferDto.
        val dropKm = haversine(shop.lat, shop.lng, customerLat, customerLng)
        val payout = platform().partnerDeliveryFee(dropKm)
        val offer = DeliveryOfferDoc(
            id = offerId,
            orderId = orderId,
            shopId = shopId,
            status = "RINGING",
            payout = payout,
            shopDistanceKm = 0.0,
            dropDistanceKm = dropKm,
            expiresAt = expires,
            dropAddress = order.deliveryAddress.orEmpty(),
        )
        orderCol.updateOne(eq("_id", orderId), set("status", "LOOKING_FOR_PARTNER"))
        deliveryOfferCol.insertOne(offer)
        publishOrderUpdate(orderId, order.status)
        broadcastOffer(offer, shop, order.deliveryAddress.orEmpty())
        return toOfferDto(offer, dummyPartner())
    }

    /** Shop delivers the order itself: withdraws any partner offer and marks the order on the way. */
    fun startSelfDelivery(shopId: String, orderId: String, packedProductIds: List<String>?): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.shopId == shopId) { "Forbidden" }
        require(row.partnerId == null) { "A delivery partner already accepted this order" }
        require(row.status in setOf("ACCEPTED", "PACKING", "LOOKING_FOR_PARTNER")) { "Accept and pack the order first" }
        val packed = packedProductIds?.let { ids ->
            val orderItemIds = row.items.map { it.productId }.toSet()
            ids.filter { it in orderItemIds }.distinct().also {
                require(it.isNotEmpty()) { "Pack at least one item" }
            }
        }
        deliveryOfferCol.updateMany(
            and(eq("orderId", orderId), eq("status", "RINGING")),
            set("status", "CANCELLED"),
        )
        val updates = buildList {
            add(set("status", "ON_THE_WAY"))
            add(set("deliveryMode", "SELF"))
            add(set("partnerProgress", "SELF_DELIVERY"))
            if (packed != null) add(set("packedProductIds", packed))
            if (row.deliveryOtp.isNullOrBlank()) add(set("deliveryOtp", security.deliveryOtp()))
        }
        orderCol.updateOne(eq("_id", orderId), combine(updates))
        publishOrderUpdate(orderId, row.status)
        return getOrder(orderId)
    }

    fun shopPartners(shopId: String): List<ShopPartnerDto> {
        val riders = shopPartnerCol.find(eq("shopId", shopId)).sort(Sorts.ascending("name")).toList()
        if (riders.isEmpty()) return emptyList()
        val earned = orderCol.find(and(eq("shopId", shopId), ownRiderPaidFilter())).toList().groupBy { it.ownPartnerId }
        val paid = shopPartnerPayoutCol.find(eq("shopId", shopId)).toList().groupBy { it.shopPartnerId }
        return riders.map { it.toDto(earned[it.id].orEmpty(), paid[it.id].orEmpty().sumOf { p -> p.amountInr }) }
    }

    /** Orders a shop owes its own rider for: delivered, or returned to the shop and accepted there. */
    private fun ownRiderPaidFilter(): Bson = and(
        ne("ownPartnerId", null),
        or(`in`("status", listOf("DELIVERED", "COMPLETED")), ne("returnAcceptedAt", null)),
    )

    private fun shopPartnerSummary(shopId: String, id: String): ShopPartnerDto {
        val rider = shopPartnerCol.find(and(eq("_id", id), eq("shopId", shopId))).firstOrNull()
            ?: error("Delivery partner not found")
        val orders = orderCol.find(and(eq("shopId", shopId), eq("ownPartnerId", id), ownRiderPaidFilter())).toList()
        val paid = shopPartnerPayoutCol.find(and(eq("shopId", shopId), eq("shopPartnerId", id))).toList().sumOf { it.amountInr }
        return rider.toDto(orders, paid)
    }

    fun updateShopPartner(shopId: String, id: String, request: ShopPartnerUpdateRequest): ShopPartnerDto {
        val name = request.name.trim()
        require(name.length >= 2) { "Full name is required" }
        val rate = validRiderPayout(request.payoutPerDeliveryInr)
        val result = shopPartnerCol.updateOne(
            and(eq("_id", id), eq("shopId", shopId)),
            combine(set("name", name), set("vehicleReg", Security.normalizeReg(request.vehicleReg)), set("payoutPerDeliveryInr", rate)),
        )
        require(result.matchedCount > 0) { "Delivery partner not found" }
        return shopPartnerSummary(shopId, id)
    }

    /** Records cash/UPI the shop handed to its rider; cannot exceed what the rider is owed. */
    fun payShopPartner(shopId: String, id: String, request: ShopPartnerPayoutRequest): ShopPartnerDto {
        val amount = request.amountInr
        require(amount.isFinite() && amount > 0.0) { "Enter a valid amount" }
        val before = shopPartnerSummary(shopId, id)
        require(amount <= before.balanceInr + 0.001) { "Amount is more than the rider's pending balance" }
        shopPartnerPayoutCol.insertOne(
            org.bhargav.jansho.server.db.ShopPartnerPayoutDoc(
                id = security.randomId("spp"),
                shopId = shopId,
                shopPartnerId = id,
                amountInr = amount,
                note = request.note.trim().take(MAX_PAYOUT_NOTE),
                createdAt = System.currentTimeMillis(),
            ),
        )
        return shopPartnerSummary(shopId, id)
    }

    fun shopPartnerLedger(shopId: String, id: String): ShopPartnerLedgerDto {
        val summary = shopPartnerSummary(shopId, id)
        val earnings = orderCol.find(and(eq("shopId", shopId), eq("ownPartnerId", id), ownRiderPaidFilter())).toList().map {
            ShopPartnerLedgerEntryDto(
                kind = "EARNING",
                amountInr = it.ownPartnerPayoutInr,
                atEpochMs = it.returnAcceptedAt ?: it.createdAt,
                orderId = it.id,
                returned = it.status == "RETURNED_TO_SHOP",
            )
        }
        val payouts = shopPartnerPayoutCol.find(and(eq("shopId", shopId), eq("shopPartnerId", id))).toList().map {
            ShopPartnerLedgerEntryDto(kind = "PAYOUT", amountInr = it.amountInr, atEpochMs = it.createdAt, note = it.note)
        }
        return ShopPartnerLedgerDto(summary, (earnings + payouts).sortedByDescending { it.atEpochMs })
    }

    private fun validRiderPayout(value: Double): Double {
        require(value.isFinite() && value in 0.0..MAX_RIDER_PAYOUT_INR) { "Enter a valid amount" }
        return value
    }

    /** Adds a rider after the rider's mobile is OTP-verified; links to a partner-app account when one exists. */
    fun addShopPartner(shopId: String, request: ShopPartnerRequest): ShopPartnerDto {
        val name = request.name.trim()
        val phone = Security.normalizePhone(request.phone)
        require(name.length >= 2) { "Full name is required" }
        require(phone.length == 10) { "Enter a valid 10-digit mobile number" }
        require(shopPartnerCol.find(and(eq("shopId", shopId), eq("phone", phone))).firstOrNull() == null) {
            "This delivery partner is already added"
        }
        val rate = validRiderPayout(request.payoutPerDeliveryInr)
        val reg = Security.normalizeReg(request.vehicleReg)
        val address = request.address.trim().take(500)
        require(Security.isValidVehicleReg(reg)) { "Invalid vehicle registration number (e.g. DL01AB1234)" }
        require(address.isNotEmpty()) { "Address is required" }
        val profile = requiredAssetKey("Profile photo", request.profilePhotoUrl)
        val dl = requiredAssetKey("Driving licence photo", request.dlPhotoUrl)
        val vehicle = requiredAssetKey("Vehicle photo", request.vehiclePhotoUrl)
        val addressProof = requiredAssetKey("ID proof photo", request.addressProofUrl)
        val existing = partnerCol.find(eq("phone", phone)).firstOrNull()
        if (existing == null) {
            val takenReg = partnerCol.find(eq("vehicleReg", reg)).firstOrNull()
            require(takenReg == null) { "Vehicle already registered with another partner" }
        } else {
            require(existing.closedAt == null) { "This delivery partner account was closed." }
        }
        otp.verify(phone, request.otp, request.sessionId)
        // Enrol the rider in the partner app: the shop verified their mobile and KYC, so they can log in with OTP.
        val appPartnerId = existing?.id ?: security.randomId("ptr").also { id ->
            partnerCol.insertOne(
                PartnerDoc(
                    id = id,
                    phone = phone,
                    name = name,
                    email = "",
                    address = address,
                    vehicleReg = reg,
                    vehiclePhoto = vehicle,
                    profilePhoto = profile,
                    dlPhoto = dl,
                    idPhoto = addressProof,
                    verified = true,
                ),
            )
        }
        val doc = ShopPartnerDoc(
            id = security.randomId("spt"),
            shopId = shopId,
            name = name,
            phone = phone,
            vehicleReg = reg,
            partnerId = appPartnerId,
            createdAt = System.currentTimeMillis(),
            payoutPerDeliveryInr = rate,
            address = address,
            profilePhoto = profile,
            dlPhoto = dl,
            vehiclePhoto = vehicle,
            addressProofPhoto = addressProof,
        )
        shopPartnerCol.insertOne(doc)
        return doc.toDto()
    }

    private fun requiredAssetKey(label: String, value: String): String {
        val v = value.trim()
        require(v.isNotEmpty()) { "Add the rider's photo, licence, vehicle and ID proof" }
        require(assets.isValidRef(v)) { "$label upload is invalid, please re-upload" }
        return assets.toKey(v).take(2_048)
    }

    fun removeShopPartner(shopId: String, id: String) {
        val summary = runCatching { shopPartnerSummary(shopId, id) }.getOrNull() ?: return
        require(summary.balanceInr <= 0.001) { "Settle the rider's pending balance before removing" }
        shopPartnerCol.deleteOne(and(eq("_id", id), eq("shopId", shopId)))
    }

    /**
     * Hands an order to one of the shop's own riders. Riders on the partner app get it as an active
     * job (PARTNER_ACCEPTED); others are tracked as shop delivery completed with the customer's OTP.
     */
    fun assignShopPartner(shopId: String, orderId: String, shopPartnerId: String, packedProductIds: List<String>?): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.shopId == shopId) { "Forbidden" }
        require(row.partnerId == null) { "A delivery partner already accepted this order" }
        require(row.status in setOf("ACCEPTED", "PACKING", "LOOKING_FOR_PARTNER")) { "Accept and pack the order first" }
        val rider = shopPartnerCol.find(and(eq("_id", shopPartnerId), eq("shopId", shopId))).firstOrNull()
            ?: error("Delivery partner not found")
        // Re-resolve: the rider may have joined the partner app after being added.
        val appPartnerId = rider.partnerId
            ?: partnerCol.find(eq("phone", rider.phone)).projection(partnerLiteProjection).firstOrNull()?.id
                ?.also { shopPartnerCol.updateOne(eq("_id", rider.id), set("partnerId", it)) }
        val packed = packedProductIds?.let { ids ->
            val orderItemIds = row.items.map { it.productId }.toSet()
            ids.filter { it in orderItemIds }.distinct().also { require(it.isNotEmpty()) { "Pack at least one item" } }
        }
        deliveryOfferCol.updateMany(
            and(eq("orderId", orderId), eq("status", "RINGING")),
            set("status", "CANCELLED"),
        )
        val updates = buildList {
            if (appPartnerId != null) {
                add(set("status", "PARTNER_ACCEPTED"))
                add(set("partnerId", appPartnerId))
                add(set("deliveryMode", "SHOP_PARTNER"))
                add(set("partnerProgress", "TO_STORE"))
                add(set("partnerPayoutInr", 0.0))
            } else {
                add(set("status", "ON_THE_WAY"))
                add(set("deliveryMode", "SELF"))
                add(set("partnerProgress", "SELF_DELIVERY"))
            }
            add(set("ownPartnerName", rider.name))
            add(set("ownPartnerId", rider.id))
            add(set("ownPartnerPayoutInr", rider.payoutPerDeliveryInr))
            add(set("ownPartnerPhone", rider.phone))
            add(set("ownPartnerVehicle", rider.vehicleReg))
            if (packed != null) add(set("packedProductIds", packed))
            if (row.deliveryOtp.isNullOrBlank()) add(set("deliveryOtp", security.deliveryOtp()))
        }
        orderCol.updateOne(eq("_id", orderId), combine(updates))
        if (appPartnerId != null) {
            // Shows the shop's fixed rate in the rider's partner-app earnings (paid by the shop, not the platform).
            deliveryOfferCol.replaceOne(
                eq("_id", "own_$orderId"),
                DeliveryOfferDoc(
                    id = "own_$orderId",
                    orderId = orderId,
                    shopId = shopId,
                    status = "ACCEPTED",
                    payout = rider.payoutPerDeliveryInr,
                    shopDistanceKm = 0.0,
                    dropDistanceKm = 0.0,
                    expiresAt = System.currentTimeMillis(),
                    acceptedBy = appPartnerId,
                    dropAddress = row.deliveryAddress.orEmpty(),
                ),
                ReplaceOptions().upsert(true),
            )
        }
        publishOrderUpdate(orderId, row.status)
        return getOrder(orderId)
    }

    private fun ShopPartnerDoc.toDto(paidOrders: List<OrderDoc> = emptyList(), paidInr: Double = 0.0): ShopPartnerDto {
        val earned = paidOrders.sumOf { it.ownPartnerPayoutInr }
        return ShopPartnerDto(
            id, name, phone, vehicleReg,
            onPartnerApp = partnerId != null,
            payoutPerDeliveryInr = payoutPerDeliveryInr,
            deliveries = paidOrders.size,
            earnedInr = earned,
            paidInr = paidInr,
            balanceInr = (earned - paidInr).coerceAtLeast(0.0),
            address = address,
            profilePhotoUrl = assets.toUrlOrNull(profilePhoto).orEmpty(),
            dlPhotoUrl = assets.toUrlOrNull(dlPhoto).orEmpty(),
            vehiclePhotoUrl = assets.toUrlOrNull(vehiclePhoto).orEmpty(),
            addressProofUrl = assets.toUrlOrNull(addressProofPhoto).orEmpty(),
        )
    }

    /** Completes a self-delivered order with the customer's 4-digit delivery OTP. */
    fun completeSelfDelivery(shopId: String, orderId: String, otp: String): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.shopId == shopId) { "Forbidden" }
        val returnPickup = row.status == "RETURNED_TO_SHOP"
        val counterPickup = row.selfPickup && row.status in setOf("ACCEPTED", "PACKING")
        require(returnPickup || counterPickup || (row.deliveryMode == "SELF" && row.status == "ON_THE_WAY")) {
            "Order is not out for self delivery"
        }
        require(otp.trim().length == 4 && row.deliveryOtp == otp.trim()) { "Invalid delivery OTP" }
        if (counterPickup) {
            orderCol.updateOne(eq("_id", orderId), set("status", "COMPLETED"))
            publishOrderUpdate(orderId, row.status)
            return getOrder(orderId)
        }
        if (returnPickup) {
            orderCol.updateOne(eq("_id", orderId), set("status", "DELIVERED"))
            publishOrderUpdate(orderId, row.status)
            return getOrder(orderId)
        }
        val shop = shopById(shopId)
        val distanceKm = haversine(shop.lat, shop.lng, row.customerLat ?: shop.lat, row.customerLng ?: shop.lng)
        val durationMin = ((System.currentTimeMillis() - row.createdAt) / 60_000).toInt().coerceAtLeast(1)
        orderCol.updateOne(
            eq("_id", orderId),
            combine(
                set("status", "DELIVERED"),
                set("totalDistanceKm", distanceKm),
                set("deliveryDurationMin", durationMin),
                set("partnerPayoutInr", 0.0),
            ),
        )
        publishOrderUpdate(orderId, row.status)
        return getOrder(orderId)
    }

    /**
     * Marks unpicked offers past the platform offer TTL as EXPIRED and returns their orders to PACKING
     * so the shop sees "Request delivery" again. Returns the number of offers expired.
     */
    fun expireStaleOffers(now: Long = System.currentTimeMillis()): Int {
        val stale = deliveryOfferCol.find(
            and(eq("status", "RINGING"), lt("expiresAt", now)),
        ).toList()
        stale.forEach { offer ->
            val updated = deliveryOfferCol.updateOne(
                and(eq("_id", offer.id), eq("status", "RINGING")),
                set("status", "EXPIRED"),
            )
            if (updated.modifiedCount == 0L) return@forEach
            val stillRinging = deliveryOfferCol.find(
                and(eq("orderId", offer.orderId), eq("status", "RINGING"), gte("expiresAt", now)),
            ).firstOrNull()
            if (stillRinging == null) {
                val reverted = orderCol.updateOne(
                    and(eq("_id", offer.orderId), eq("status", "LOOKING_FOR_PARTNER")),
                    set("status", "PACKING"),
                )
                if (reverted.modifiedCount > 0) {
                    publishOrderUpdate(offer.orderId, "LOOKING_FOR_PARTNER", partnerTimeout = true)
                }
            }
        }
        return stale.size
    }

    fun incomingForPartner(partnerId: String): DeliveryOfferDto? =
        availableOffersForPartner(partnerId).minByOrNull { it.shopDistanceKm }

    fun availableOffersForPartner(partnerId: String): List<DeliveryOfferDto> {
        val partner = partnerCol.find(eq("_id", partnerId)).projection(partnerLiteProjection).firstOrNull() ?: return emptyList()
        // Online is only for push/socket fan-out; REST listing works while offline too.
        if (!partner.verified || !partner.hasGpsFix()) return emptyList()
        val now = System.currentTimeMillis()
        val ringing = deliveryOfferCol.find(
            and(eq("status", "RINGING"), gte("expiresAt", now)),
        ).toList()
            .filter { it.acceptedBy == null && partnerId !in it.rejectedBy }
        if (ringing.isEmpty()) return emptyList()
        val shops = shopCol.find(`in`("_id", ringing.map { it.shopId }.distinct()))
            .toList()
            .associateBy { it.id }
        val orders = orderCol.find(`in`("_id", ringing.map { it.orderId }.distinct()))
            .toList()
            .associateBy { it.id }
        return ringing
            .mapNotNull { offer ->
                val shop = shops[offer.shopId] ?: return@mapNotNull null
                toOfferDto(offer, partner, shop, orders[offer.orderId])
            }
            .filter { it.shopDistanceKm <= platform().partnerRingKm }
            .sortedBy { it.shopDistanceKm }
    }

    fun offerById(offerId: String, partnerId: String): DeliveryOfferDto {
        val now = System.currentTimeMillis()
        val offer = deliveryOfferCol.find(eq("_id", offerId)).firstOrNull() ?: error("Offer not found")
        val partner = partnerCol.find(eq("_id", partnerId)).projection(partnerLiteProjection).firstOrNull() ?: error("Partner not found")
        val status = when {
            offer.acceptedBy != null && offer.acceptedBy != partnerId -> "TAKEN_BY_OTHER"
            offer.status == "RINGING" && offer.expiresAt < now -> "EXPIRED"
            else -> offer.status
        }
        return toOfferDto(offer, partner).copy(status = status, acceptedByPartnerId = offer.acceptedBy)
    }

    fun acceptOffer(partnerId: String, offerId: String): DeliveryOfferDto {
        val lock = acceptLocks.getOrPut(offerId) { Any() }
        synchronized(lock) {
            val offer = deliveryOfferCol.find(eq("_id", offerId)).firstOrNull() ?: error("Offer not found")
            val partner = partnerCol.find(eq("_id", partnerId)).projection(partnerLiteProjection).firstOrNull() ?: error("Partner not found")
            val now = System.currentTimeMillis()
            if (offer.status != "RINGING" || offer.expiresAt < now) {
                error("ALREADY_TAKEN")
            }
            val dto = toOfferDto(offer, partner)
            require(dto.shopDistanceKm <= platform().partnerRingKm) { "Outside serving area" }
            deliveryOfferCol.updateOne(
                eq("_id", offerId),
                combine(set("status", "ACCEPTED"), set("acceptedBy", partnerId)),
            )
            orderCol.updateOne(
                eq("_id", offer.orderId),
                combine(
                    set("status", "PARTNER_ACCEPTED"),
                    set("partnerId", partnerId),
                    set("partnerPayoutInr", dto.payoutInr),
                    set("totalDistanceKm", dto.totalDistanceKm),
                    set("partnerProgress", "TO_STORE"),
                ),
            )
        }
        val orderId = deliveryOfferCol.find(eq("_id", offerId)).firstOrNull()?.orderId
        if (orderId != null) publishOrderUpdate(orderId, "LOOKING_FOR_PARTNER")
        return offerById(offerId, partnerId)
    }

    fun rejectOffer(partnerId: String, offerId: String): DeliveryOfferDto {
        val offer = deliveryOfferCol.find(eq("_id", offerId)).firstOrNull() ?: error("Offer not found")
        if (offer.status == "RINGING") {
            val rejected = (offer.rejectedBy + partnerId).distinct()
            deliveryOfferCol.replaceOne(eq("_id", offerId), offer.copy(rejectedBy = rejected))
        }
        return offerById(offerId, partnerId)
    }

    fun registerPartner(request: PartnerRegisterRequest): OtpSessionResponse {
        require(platform().partnerRegistrationEnabled) { "New partner registrations are closed right now" }
        val name = request.name.trim()
        val email = request.email.trim()
        val address = request.address.trim()
        val phone = Security.normalizePhone(request.phone)
        val reg = Security.normalizeReg(request.vehicleReg)
        require(name.length >= 2) { "Full name is required" }
        require(phone.length == 10) { "Enter a valid 10-digit mobile number" }
        require(EMAIL_REGEX.matches(email)) { "Enter a valid email address" }
        require(address.isNotEmpty()) { "Address is required" }
        require(Security.isValidVehicleReg(reg)) { "Invalid vehicle registration number (e.g. DL01AB1234)" }
        // Photos are optional; when sent they must be uploaded asset refs, not inline blobs.
        fun photo(label: String, value: String): String {
            val v = value.trim()
            if (v.isEmpty()) return ""
            require(assets.isValidRef(v)) { "$label upload is invalid, please re-upload" }
            return assets.toKey(v).take(2_048)
        }
        val plate = photo("Number plate photo", request.platePhotoUrl)
        val vehicle = photo("Vehicle photo", request.vehiclePhotoUrl)
        val profile = photo("Profile photo", request.profilePhotoUrl)
        val dl = photo("Driving licence photo", request.dlPhotoUrl)
        val idDoc = photo("ID proof photo", request.idPhotoUrl)
        if (request.lat != null || request.lng != null) {
            require((request.lat ?: 0.0) in -90.0..90.0 && (request.lng ?: 0.0) in -180.0..180.0) { "Invalid location" }
        }
        val existing = partnerCol.find(eq("phone", phone)).firstOrNull()
        // Verified partners must log in; an unverified row is a previous attempt whose OTP never completed.
        require(existing == null || !existing.verified) { "Phone already registered as partner, please log in" }
        val takenReg = partnerCol.find(eq("vehicleReg", reg)).firstOrNull()
        require(takenReg == null || takenReg.phone == phone) { "Vehicle already registered with another partner" }
        val doc = PartnerDoc(
            id = existing?.id ?: security.randomId("ptr"),
            phone = phone,
            name = name,
            email = email,
            address = address,
            vehicleReg = reg,
            platePhoto = plate,
            vehiclePhoto = vehicle,
            profilePhoto = profile,
            dlPhoto = dl,
            idPhoto = idDoc,
            lat = request.lat,
            lng = request.lng,
            verified = false,
            joinedAt = existing?.joinedAt ?: System.currentTimeMillis(),
        )
        partnerCol.replaceOne(eq("_id", doc.id), doc, ReplaceOptions().upsert(true))
        assetJanitor.retire(
            listOf(existing?.platePhoto, existing?.vehiclePhoto, existing?.profilePhoto, existing?.dlPhoto, existing?.idPhoto),
            listOf(plate, vehicle, profile, dl, idDoc),
        )
        customerCol.deleteMany(eq("phone", phone))
        // Firebase needs app proof, which only /auth/otp/request carries; an empty session tells the app to call it.
        return if (config.devAuth) requestOtp(phone) else OtpSessionResponse(sessionId = "")
    }

    fun partnerProfile(partnerId: String): PartnerProfileDto {
        val partner = partnerCol.find(eq("_id", partnerId))
            .projection(partnerProfileProjection)
            .firstOrNull() ?: error("Partner not found")
        val start = startOfToday()
        val end = start + 86_400_000
        val deliveredStatuses = listOf("DELIVERED", "COMPLETED")
        val deliveredFilter = and(eq("partnerId", partnerId), `in`("status", deliveredStatuses))
        val paidFilter = partnerPaidJobsFilter(partnerId)
        val todayFilter = and(paidFilter, gte("createdAt", start), lt("createdAt", end))
        val deliveredCount = orderCol.countDocuments(deliveredFilter).toInt()
        val todayOrderIds = orderIdsMatching(todayFilter)
        val todayEarnings = sumPartnerPayout(partnerId, todayOrderIds)
        val allDeliveredIds = orderIdsMatching(paidFilter)
        val totalEarnings = sumPartnerPayout(partnerId, allDeliveredIds)
        return PartnerProfileDto(
            id = partner.id,
            name = partner.name,
            email = partner.email,
            phone = partner.phone,
            address = partner.address,
            vehicleReg = partner.vehicleReg,
            verified = partner.verified,
            online = partner.online,
            joinedAtEpochMs = partner.joinedAt,
            todayEarnings = todayEarnings,
            totalEarnings = totalEarnings,
            deliveredCount = deliveredCount,
            profilePhoto = assets.toUrl(partner.profilePhoto),
        )
    }

    /** Jobs a partner is paid for: delivered, or returned to the shop and accepted there. */
    private fun partnerPaidJobsFilter(partnerId: String): Bson = and(
        eq("partnerId", partnerId),
        or(`in`("status", listOf("DELIVERED", "COMPLETED")), ne("returnAcceptedAt", null)),
    )

    private fun orderIdsMatching(filter: Bson): List<String> =
        orderIdCol.find(filter)
            .projection(include("_id"))
            .toList()
            .mapNotNull { it.getString("_id") }

    private fun sumPartnerPayout(partnerId: String, orderIds: List<String>): Double {
        if (orderIds.isEmpty()) return 0.0
        return offerPayoutCol.find(and(eq("acceptedBy", partnerId), `in`("orderId", orderIds)))
            .projection(include("payout"))
            .toList()
            .sumOf { doc ->
                doc.getDouble("payout")
                    ?: doc.getInteger("payout")?.toDouble()
                    ?: 0.0
            }
    }

    fun setPartnerOnline(partnerId: String, online: Boolean) {
        partnerCol.updateOne(eq("_id", partnerId), set("online", online))
    }

    fun updatePartnerProfilePhoto(partnerId: String, profilePhotoUrl: String) {
        require(assets.isValidRef(profilePhotoUrl)) { "Invalid profile photo URL" }
        val previous = partnerCol.find(eq("_id", partnerId)).firstOrNull()?.profilePhoto
        val result = partnerCol.updateOne(
            eq("_id", partnerId),
            set("profilePhoto", assets.toKey(profilePhotoUrl).take(2_048)),
        )
        require(result.matchedCount > 0) { "Partner not found" }
        assetJanitor.retire(listOf(previous), listOf(profilePhotoUrl))
    }

    fun updatePartnerLocation(partnerId: String, lat: Double, lng: Double) {
        if (lat == 0.0 && lng == 0.0) return
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return
        partnerCol.updateOne(
            eq("_id", partnerId),
            combine(set("lat", lat), set("lng", lng)),
        )
    }

    /** [fromMs]/[toMs] bound the range totals as [fromMs, toMs); absent bounds default to today. */
    fun partnerEarnings(partnerId: String, fromMs: Long? = null, toMs: Long? = null): PartnerEarningsDto {
        val start = startOfToday()
        val delivered = orderCol.find(partnerPaidJobsFilter(partnerId)).toList()
        val deliveredIds = delivered.map { it.id }.toSet()
        val acceptedOffers = deliveryOfferCol.find(eq("acceptedBy", partnerId)).toList()
        val totalEarnings = acceptedOffers.filter { it.orderId in deliveredIds }.sumOf { it.payout }
        val todayIds = delivered.filter { it.createdAt >= start }.map { it.id }.toSet()
        val todayEarnings = acceptedOffers.filter { it.orderId in todayIds }.sumOf { it.payout }
        val offersSeen = deliveryOfferCol.countDocuments(
            or(eq("acceptedBy", partnerId), eq("rejectedBy", partnerId)),
        ).toInt()
        val accepted = acceptedOffers.size
        val acceptanceRate = if (offersSeen == 0) 100 else ((accepted * 100) / offersSeen).coerceIn(0, 100)
        val weekly = (6 downTo 0).map { daysAgo ->
            val dayStart = start - daysAgo * 86_400_000L
            val dayEnd = dayStart + 86_400_000L
            val dayIds = delivered.filter { it.createdAt in dayStart until dayEnd }.map { it.id }.toSet()
            val amount = acceptedOffers.filter { it.orderId in dayIds }.sumOf { it.payout }
            val label = java.time.Instant.ofEpochMilli(dayStart)
                .atZone(java.time.ZoneId.systemDefault())
                .dayOfWeek.name.lowercase().replaceFirstChar { it.titlecase() }
            PartnerDailyEarningDto(label, amount)
        }
        val rangeFrom = fromMs ?: start
        val rangeTo = toMs ?: (start + 86_400_000L)
        val rangeIds = delivered.filter { it.createdAt in rangeFrom until rangeTo }.map { it.id }.toSet()
        return PartnerEarningsDto(
            todayEarnings = todayEarnings,
            totalEarnings = totalEarnings,
            deliveredCount = delivered.size,
            acceptanceRatePercent = acceptanceRate,
            weeklyEarnings = weekly,
            rangeEarnings = acceptedOffers.filter { it.orderId in rangeIds }.sumOf { it.payout },
            rangeDeliveredCount = rangeIds.size,
        )
    }

    fun partnerJob(partnerId: String, orderId: String): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.partnerId == partnerId) { "Forbidden" }
        return mapOrdersWithCustomerRatings(listOf(row)).first().copy(deliveryOtp = null)
    }

    /** Partner rates the customer once per delivered order; re-submitting replaces the earlier rating. */
    fun rateCustomer(partnerId: String, orderId: String, stars: Int, comment: String?): OrderDto {
        require(stars in 1..5) { "Stars must be 1-5" }
        val text = comment?.trim()?.takeIf { it.isNotEmpty() }
        require((text?.length ?: 0) <= MAX_RATING_REPLY) { "Comment is too long" }
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.partnerId == partnerId) { "Forbidden" }
        require(row.status in listOf("DELIVERED", "COMPLETED")) { "Rate after delivery" }
        val customerId = row.customerId ?: error("Order has no customer")
        val doc = CustomerRatingDoc(
            id = orderId,
            customerId = customerId,
            shopId = row.shopId,
            partnerId = partnerId,
            partnerName = partnerLite(partnerId)?.name.orEmpty(),
            stars = stars,
            comment = text,
            createdAt = System.currentTimeMillis(),
        )
        customerRatingCol.replaceOne(eq("_id", orderId), doc, ReplaceOptions().upsert(true))
        return partnerJob(partnerId, orderId)
    }

    /**
     * A customer's partner ratings for shop staff, newest first. Only visible to shops the customer
     * has ordered from. [stars] empty → all.
     */
    fun customerRatingsForShop(
        shopId: String,
        customerId: String,
        stars: Set<Int>,
        page: Int,
        pageSize: Int,
    ): CustomerRatingPageDto {
        require(orderCol.countDocuments(and(eq("shopId", shopId), eq("customerId", customerId))) > 0) { "Forbidden" }
        val size = pageSize.coerceIn(1, MAX_ORDER_PAGE_SIZE)
        val safePage = page.coerceAtLeast(0)
        val all = customerRatingCol.find(eq("customerId", customerId)).toList()
        val starCounts = all.groupingBy { it.stars }.eachCount()
        val filter = if (stars.isEmpty()) {
            eq("customerId", customerId)
        } else {
            and(eq("customerId", customerId), `in`("stars", stars.toList()))
        }
        val total = customerRatingCol.countDocuments(filter).toInt()
        val rows = customerRatingCol.find(filter)
            .sort(Sorts.descending("createdAt"))
            .skip(safePage * size)
            .limit(size)
            .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
            .toList()
        return CustomerRatingPageDto(
            items = rows.map { CustomerRatingDto(it.id, it.stars, it.comment, it.partnerName, it.createdAt) },
            page = safePage,
            totalCount = total,
            hasMore = (safePage + 1) * size < total,
            average = if (all.isEmpty()) 0.0 else all.map { it.stars }.average(),
            ratingCount = all.size,
            starCounts = starCounts,
        )
    }

    /** Shop / partner views only: customers never see what partners wrote about them. */
    private fun mapOrdersWithCustomerRatings(rows: List<OrderDoc>): List<OrderDto> {
        val dtos = mapOrders(rows)
        val customerIds = rows.mapNotNull { it.customerId }.distinct()
        if (customerIds.isEmpty()) return dtos
        val ratings = customerRatingCol.find(`in`("customerId", customerIds)).toList()
            .groupBy { it.customerId }
        val own = customerRatingCol.find(`in`("_id", rows.map { it.id })).toList().associateBy { it.id }
        return dtos.map { dto ->
            val forCustomer = dto.customerId?.let(ratings::get).orEmpty()
            val mine = own[dto.id]
            dto.copy(
                customerRatingStars = mine?.stars,
                customerRatingComment = mine?.comment,
                customerRatingAvg = forCustomer.takeIf { it.isNotEmpty() }?.map { it.stars }?.average(),
                customerRatingCount = forCustomer.size,
            )
        }
    }

    fun arrivedAtStore(partnerId: String, orderId: String): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.partnerId == partnerId) { "Forbidden" }
        require(row.status == "PARTNER_ACCEPTED") { "Invalid status" }
        if (row.partnerProgress != "AT_STORE" && row.partnerProgress != "CAPTURE") {
            orderCol.updateOne(eq("_id", orderId), set("partnerProgress", "AT_STORE"))
            publishOrderUpdate(orderId, row.status, always = true)
        }
        return getOrder(orderId)
    }

    fun verifyBags(partnerId: String, orderId: String, photoOne: String, photoTwo: String): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.partnerId == partnerId) { "Forbidden" }
        require(row.status == "PARTNER_ACCEPTED") { "Invalid status" }
        val updates = if (assets.isValidRef(photoOne) && assets.isValidRef(photoTwo)) {
            combine(set("partnerProgress", "CAPTURE"), set("pickupPhotos", assets.toKeys(listOf(photoOne, photoTwo))))
        } else {
            set("partnerProgress", "CAPTURE")
        }
        orderCol.updateOne(eq("_id", orderId), updates)
        if (assets.isValidRef(photoOne) && assets.isValidRef(photoTwo)) {
            assetJanitor.retire(row.pickupPhotos, listOf(photoOne, photoTwo))
        }
        return getOrder(orderId)
    }

    fun arrivedAtCustomer(partnerId: String, orderId: String): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.partnerId == partnerId) { "Forbidden" }
        require(row.status == "ON_THE_WAY") { "Invalid status" }
        if (row.partnerProgress != "AT_CUSTOMER") {
            orderCol.updateOne(eq("_id", orderId), set("partnerProgress", "AT_CUSTOMER"))
            publishOrderUpdate(orderId, row.status, always = true)
        }
        return getOrder(orderId)
    }

    /** Partner could not hand over the parcel (customer unreachable / not responding) and takes it back to the shop. */
    fun returnToShop(partnerId: String, orderId: String, reason: String?): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.partnerId == partnerId) { "Forbidden" }
        require(row.status == "ON_THE_WAY") { "Only orders out for delivery can be returned" }
        orderCol.updateOne(
            eq("_id", orderId),
            combine(
                set("status", "RETURNING_TO_SHOP"),
                set("partnerProgress", "RETURNING"),
                set("cancelReason", reason?.trim()?.take(MAX_RETURN_REASON)?.ifBlank { null } ?: RETURN_REASON_UNREACHABLE),
            ),
        )
        publishOrderUpdate(orderId, row.status)
        return getOrder(orderId)
    }

    /**
     * Shop verified the returned parcel. Stock stays with the order: the customer collects it at the shop.
     * Self / own-rider deliveries can be returned straight from ON_THE_WAY.
     */
    fun acceptReturn(shopId: String, orderId: String, reason: String?): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.shopId == shopId) { "Forbidden" }
        val ownDelivery = row.deliveryMode != "PARTNER" && row.status == "ON_THE_WAY"
        require(row.status == "RETURNING_TO_SHOP" || ownDelivery) { "Order is not being returned" }
        val updates = buildList {
            add(set("status", "RETURNED_TO_SHOP"))
            add(set("partnerProgress", ""))
            val earnsTrip = (row.deliveryMode == "PARTNER" && row.partnerId != null) || row.ownPartnerId != null
            if (earnsTrip) add(set("returnAcceptedAt", System.currentTimeMillis()))
            // The rider who brought it back knew the old OTP; the customer's collection must need a fresh one.
            add(set("deliveryOtp", security.deliveryOtp()))
            if (ownDelivery) {
                add(set("cancelReason", reason?.trim()?.take(MAX_RETURN_REASON)?.ifBlank { null } ?: RETURN_REASON_UNREACHABLE))
            }
        }
        orderCol.updateOne(eq("_id", orderId), combine(updates))
        publishOrderUpdate(orderId, row.status)
        return getOrder(orderId)
    }

    fun partnerDashboard(partnerId: String, from: Long, to: Long): PartnerDashboardDto {
        val delivered = orderCol.find(partnerPaidJobsFilter(partnerId))
            .toList()
            .filter { it.createdAt in from..to }
        val accepted = orderCol.find(
            and(eq("partnerId", partnerId), `in`("status", listOf("PARTNER_ACCEPTED", "ON_THE_WAY"))),
        ).toList()
        val deliveredIds = delivered.map { it.id }.toSet()
        val earnings = deliveryOfferCol.find(eq("acceptedBy", partnerId)).toList()
            .filter { it.orderId in deliveredIds }
            .sumOf { it.payout }
        return PartnerDashboardDto(delivered.size, accepted.size, earnings, from, to)
    }

    fun partnerJobs(partnerId: String, delivered: Boolean, from: Long? = null, to: Long? = null): List<OrderDto> {
        val statuses = if (delivered) listOf("DELIVERED", "COMPLETED", "RETURNED_TO_SHOP") else listOf("PARTNER_ACCEPTED", "ON_THE_WAY", "RETURNING_TO_SHOP")
        val filter = if (delivered && from != null && to != null) {
            and(
                eq("partnerId", partnerId),
                `in`("status", statuses),
                gte("createdAt", from),
                lt("createdAt", to),
            )
        } else {
            and(eq("partnerId", partnerId), `in`("status", statuses))
        }
        return mapOrders(
            orderCol.find(filter)
                .projection(orderListProjection)
                .sort(Sorts.descending("createdAt"))
                .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
                .toList(),
        )
    }

    suspend fun cancelPickup(partnerId: String, orderId: String): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.partnerId == partnerId) { "Forbidden" }
        orderCol.replaceOne(eq("_id", orderId), row.copy(status = "LOOKING_FOR_PARTNER", partnerId = null, partnerProgress = ""))
        publishOrderUpdate(orderId, row.status)
        deliveryOfferCol.find(eq("orderId", orderId)).toList().forEach { offer ->
            deliveryOfferCol.replaceOne(eq("_id", offer.id), offer.copy(status = "CANCELLED", acceptedBy = null))
        }
        runCatching { requestDelivery(row.shopId, orderId) }
        return getOrder(orderId)
    }

    fun submitPickup(partnerId: String, orderId: String, photoOne: String, photoTwo: String): OrderDto {
        require(assets.isValidRef(photoOne) && assets.isValidRef(photoTwo)) { "Two pickup photo URLs required" }
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.partnerId == partnerId) { "Forbidden" }
        orderCol.updateOne(
            eq("_id", orderId),
            combine(
                set("status", "ON_THE_WAY"),
                set("pickupPhotos", assets.toKeys(listOf(photoOne, photoTwo))),
                set("partnerProgress", "TO_CUSTOMER"),
            ),
        )
        publishOrderUpdate(orderId, row.status)
        assetJanitor.retire(row.pickupPhotos, listOf(photoOne, photoTwo))
        return getOrder(orderId)
    }

    fun deliver(partnerId: String, orderId: String, otp: String): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.partnerId == partnerId) { "Forbidden" }
        require(otp.length == 4 && row.deliveryOtp == otp) { "Invalid delivery OTP" }
        val offer = deliveryOfferCol.find(and(eq("orderId", orderId), eq("acceptedBy", partnerId))).firstOrNull()
        val totalKm = row.totalDistanceKm
            ?: offer?.let { stored ->
                val partner = partnerCol.find(eq("_id", partnerId)).firstOrNull()
                if (partner != null) toOfferDto(stored, partner).totalDistanceKm
                else stored.dropDistanceKm
            }
            ?: 0.0
        val durationMin = ((System.currentTimeMillis() - row.createdAt) / 60_000).toInt().coerceAtLeast(1)
        orderCol.updateOne(
            eq("_id", orderId),
            combine(
                set("status", "DELIVERED"),
                set("totalDistanceKm", totalKm),
                set("deliveryDurationMin", durationMin),
                set("partnerPayoutInr", offer?.payout ?: row.partnerPayoutInr),
            ),
        )
        publishOrderUpdate(orderId, row.status)
        return getOrder(orderId)
    }

    fun pullSync(shopId: String): SyncPullResponse = SyncPullResponse(
        products = catalog(shopId, includeInactive = true),
        onlineOrders = shopOrders(shopId),
        masterProducts = masterProducts(),
    )

    fun pushSync(shopId: String, request: SyncPushRequest): SyncPushResponse {
        request.products.filter { it.shopId == shopId }.forEach { product ->
            val previous = productCol.find(eq("_id", product.id)).firstOrNull()
            val doc = product.toDoc().keepTranslations(previous)
            val stored = productCol.replaceOne(eq("_id", product.id), doc, ReplaceOptions().upsert(true))
            if (stored.wasAcknowledged()) {
                recordPriceChange(previous, doc)
                assetJanitor.retire(previous.imageKeys(), doc.imageKeys())
            }
        }
        // Bills before products: a pushed product carries the device stock, which already includes its bills.
        val accepted = ArrayList<OfflineOrderAck>(request.offlineOrders.size)
        for (envelope in request.offlineOrders) {
            val order = envelope.order
            if (envelope.revision <= 0L || order.id.isBlank() || order.shopId != shopId) continue
            if (order.channel != "POS") continue
            val existing = orderCol.find(eq("_id", order.id)).firstOrNull()
            if (existing != null && (existing.channel != "POS" || existing.shopId != shopId)) continue
            val doc = order.toPosDoc(System.currentTimeMillis()).let { d ->
                if (d.createdById != null || existing == null) d
                else d.copy(createdById = existing.createdById, createdByName = existing.createdByName, createdByRole = existing.createdByRole)
            }
            val stored = orderCol.replaceOne(
                eq("_id", order.id),
                doc,
                ReplaceOptions().upsert(true),
            )
            if (stored.wasAcknowledged()) {
                applyPosStockDelta(shopId, existing, order)
                accepted += OfflineOrderAck(order.id, envelope.revision)
            }
        }
        val acceptedProducts = ArrayList<OfflineOrderAck>(request.offlineProducts.size)
        for (envelope in request.offlineProducts) {
            val product = envelope.product
            if (envelope.revision <= 0L || product.id.isBlank() || product.shopId != shopId) continue
            val existing = productCol.find(eq("_id", product.id)).firstOrNull()
            if (existing != null && existing.shopId != shopId) continue
            val doc = product.toDoc().keepTranslations(existing)
            val stored = productCol.replaceOne(eq("_id", product.id), doc, ReplaceOptions().upsert(true))
            if (stored.wasAcknowledged()) {
                recordPriceChange(existing, doc)
                assetJanitor.retire(existing.imageKeys(), doc.imageKeys())
                acceptedProducts += OfflineOrderAck(product.id, envelope.revision)
            }
        }
        return SyncPushResponse(accepted, acceptedProducts)
    }

    /** POS bills (any device) changed after [since]/[afterId], oldest write first. */
    fun posOrdersSince(shopId: String, since: Long, afterId: String, limit: Int): SyncOrdersPage {
        val size = limit.coerceIn(1, POS_SYNC_PAGE_MAX)
        val rows = orderCol.find(
            and(
                eq("shopId", shopId),
                eq("channel", "POS"),
                or(gt("syncedAt", since), and(eq("syncedAt", since), gt("_id", afterId))),
            ),
        )
            .sort(Sorts.ascending("syncedAt", "_id"))
            .limit(size + 1)
            .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
            .toList()
        val page = rows.take(size)
        val last = page.lastOrNull()
        return SyncOrdersPage(
            orders = page.map { it.toDto() },
            nextSince = last?.syncedAt ?: since,
            nextAfterId = last?.id ?: afterId,
            hasMore = rows.size > size,
        )
    }

    private fun applyPosStockDelta(shopId: String, previous: OrderDoc?, next: OrderDto) {
        fun qty(items: List<OrderItemDto>, cancelled: Boolean): Map<String, Double> =
            if (cancelled) emptyMap() else items.groupBy { it.productId }.mapValues { (_, l) -> l.sumOf { it.quantity } }
        val before = previous?.let { qty(it.items, it.status == "CANCELLED") }.orEmpty()
        val after = qty(next.items, next.status == "CANCELLED")
        (before.keys + after.keys).forEach { productId ->
            val delta = (after[productId] ?: 0.0) - (before[productId] ?: 0.0)
            if (delta != 0.0) {
                productCol.updateOne(and(eq("_id", productId), eq("shopId", shopId)), inc("stockQty", -delta))
            }
        }
    }

    private fun OrderDto.toPosDoc(syncedAt: Long) = OrderDoc(
        id = id,
        shopId = shopId,
        customerId = customerId,
        status = status,
        channel = "POS",
        customerName = customerName,
        customerPhone = customerPhone,
        paymentId = paymentId,
        paymentMethod = paymentMethod.ifBlank { "CASH" },
        createdAt = createdAtEpochMs,
        items = items,
        quote = quote,
        cancelReason = cancelReason,
        discount = discount,
        paidNow = paidNow,
        paidNowMethod = paidNowMethod,
        createdById = createdById,
        createdByName = createdByName,
        createdByRole = createdByRole,
        adjustmentAmount = adjustmentAmount,
        adjustmentMethod = adjustmentMethod,
        adjustedByName = adjustedByName,
        syncedAt = syncedAt,
    )

    /** [MasterCategoryDto.name] is in the calling app's language; the master console gets English. */
    fun masterCategories(shopTypeId: String? = null): List<MasterCategoryDto> {
        val all = categoryCol.find().toList()
        val byId = all.associateBy { it.id }
        return all
            .map { it.copy(shopTypeIds = byId[it.parentId]?.shopTypeIds ?: it.shopTypeIds) }
            .filter { shopTypeId.isNullOrBlank() || it.shopTypeIds.isEmpty() || shopTypeId in it.shopTypeIds }
            .map { it.toDto(it.translations.localized(it.name)) }
    }

    private fun CategoryDoc.toDto(displayName: String = name) =
        MasterCategoryDto(id, displayName, parentId, translations, shopTypeIds)

    /** Root category ids visible for [shopTypeId] (assigned to it, or unassigned). */
    private fun categoryIdsForShopType(shopTypeId: String): List<String> =
        categoryCol.find(eq("parentId", null)).toList()
            .filter { it.shopTypeIds.isEmpty() || shopTypeId in it.shopTypeIds }
            .map { it.id }

    fun masterProducts(): List<MasterProductDto> =
        masterProductCol.find().toList().map { it.toDto() }

    fun masterProduct(id: String): MasterProductDto =
        masterProductCol.find(eq("_id", id)).firstOrNull()?.toDto() ?: error("Product not found")

    fun masterProductPage(
        query: String,
        categoryId: String?,
        page: Int,
        pageSize: Int,
        shopTypeId: String? = null,
        subcategoryId: String? = null,
        categoryIds: List<String> = emptyList(),
    ): MasterProductPageDto {
        val size = pageSize.coerceIn(1, MAX_MASTER_PAGE_SIZE)
        val safePage = page.coerceAtLeast(0)
        val parts = mutableListOf<Bson>()
        val ids = (categoryIds + listOfNotNull(categoryId)).filter { it.isNotBlank() }.distinct()
        if (ids.isNotEmpty()) {
            parts += or(`in`("categoryId", ids), `in`("subcategoryId", ids))
        } else if (!shopTypeId.isNullOrBlank()) {
            parts += `in`("categoryId", categoryIdsForShopType(shopTypeId))
        }
        if (!subcategoryId.isNullOrBlank()) parts += eq("subcategoryId", subcategoryId)
        val q = query.trim()
        if (q.isNotEmpty()) {
            val pattern = java.util.regex.Pattern.quote(q)
            parts += or(
                regex("name", pattern, "i"),
                regex("nameHi", pattern, "i"),
                *translationRegexes(pattern),
                regex("brandName", pattern, "i"),
                eq("barcode", q),
                eq("variants.barcode", q),
            )
        }
        val filter = if (parts.isEmpty()) Document() else and(parts)
        val total = masterProductCol.countDocuments(filter).toInt()
        val items = masterProductCol.find(filter)
            .sort(Sorts.ascending("name", "_id"))
            .skip(safePage * size)
            .limit(size)
            .toList()
            .map { it.toDto() }
        return MasterProductPageDto(items, safePage, size, total, (safePage + 1) * size < total)
    }

    fun upsertMasterCategory(body: MasterCategoryUpsert): MasterCategoryDto {
        val id = body.id?.takeIf { it.isNotBlank() } ?: "cat_${UUID.randomUUID().toString().take(8)}"
        val existing = categoryCol.find(eq("_id", id)).firstOrNull()
        val parentId = body.parentId?.takeIf { it.isNotBlank() }
        val doc = CategoryDoc(
            id = id,
            name = body.name.trim(),
            parentId = parentId,
            translations = existing?.translations.orEmpty(),
            shopTypeIds = if (parentId != null) emptyList() else body.shopTypeIds?.distinct() ?: existing?.shopTypeIds.orEmpty(),
        )
        categoryCol.replaceOne(eq("_id", id), doc, ReplaceOptions().upsert(true))
        return doc.toDto()
    }

    fun saveMasterCategoryTranslation(id: String, body: CategoryTranslationRequest): MasterCategoryDto {
        val lang = translationLanguage(body.language)
        val field = "translations.$lang"
        val value = body.name.trim()
        if (categoryCol.updateOne(eq("_id", id), if (value.isEmpty()) unset(field) else set(field, value)).matchedCount == 0L) {
            error("Category not found")
        }
        return categoryCol.find(eq("_id", id)).first().toDto()
    }

    fun deleteMasterCategory(id: String) {
        if (masterProductCol.countDocuments(eq("categoryId", id)) > 0L) {
            error("Category has products")
        }
        if (categoryCol.countDocuments(eq("parentId", id)) > 0L) {
            error("Category has subcategories")
        }
        categoryCol.deleteOne(eq("_id", id))
    }

    fun upsertMasterProduct(body: MasterProductUpsert): MasterProductDto {
        val id = body.id?.takeIf { it.isNotBlank() } ?: "mp_${UUID.randomUUID().toString().take(8)}"
        val existing = masterProductCol.find(eq("_id", id)).firstOrNull()
        val urls = normalizeProductImageUrls(body.imageUrls, body.imageUrl, body.thumbnailUrl)
        val doc = MasterProductDoc(
            id = id,
            name = body.name.trim(),
            nameHi = body.nameHi.trim(),
            categoryId = body.categoryId,
            unit = body.unit.ifBlank { "PIECE" },
            barcode = body.barcode?.takeIf { it.isNotBlank() },
            imageUrl = urls.firstOrNull(),
            thumbnailUrl = urls.firstOrNull(),
            imageUrls = urls,
            brandName = body.brandName.trim(),
            companyName = body.companyName.trim(),
            subcategoryId = body.subcategoryId?.takeIf { it.isNotBlank() },
            salePrice = body.salePrice,
            cost = body.cost,
            active = body.active,
            addedAt = existing?.addedAt?.takeIf { it > 0 } ?: System.currentTimeMillis(),
            description = body.description,
            sku = body.sku.trim(),
            stockQty = body.stockQty,
            lowStockThreshold = body.lowStockThreshold,
            tags = body.tags.trim(),
            weightKg = body.weightKg,
            dimensions = body.dimensions.trim(),
            variants = body.variants.toVariantDocs(),
            translations = body.translations?.let { cleanTranslations(it, body.nameHi) }
                ?: existing?.translations?.let { cleanTranslations(it, body.nameHi) }
                ?: cleanTranslations(emptyMap(), body.nameHi),
            brandTranslations = existing?.brandTranslations.orEmpty(),
            companyTranslations = existing?.companyTranslations.orEmpty(),
            descriptionTranslations = existing?.descriptionTranslations.orEmpty(),
        )
        val root = categoryCol.find(eq("_id", doc.categoryId)).firstOrNull()
        require(root != null && root.parentId.isNullOrBlank()) { "Pick a category" }
        doc.subcategoryId?.let { sub ->
            require(categoryCol.find(and(eq("_id", sub), eq("parentId", root.id))).firstOrNull() != null) {
                "Sub-category does not belong to ${root.name}"
            }
        }
        masterProductCol.replaceOne(eq("_id", id), doc, ReplaceOptions().upsert(true))
        assetJanitor.retire(existing.imageKeys(), doc.imageKeys())
        if (existing != null && (existing.categoryId != doc.categoryId || existing.subcategoryId != doc.subcategoryId)) {
            productCol.updateMany(
                eq("masterProductId", id),
                combine(set("categoryId", doc.categoryId), set("subCategoryId", doc.subcategoryId)),
            )
        }
        return doc.toDto()
    }

    /**
     * Saves every translatable field of one master product in one language. Linked shop products that
     * still use the master's English name / brand get the same name / brand translation.
     */
    fun saveMasterProductFieldsTranslation(id: String, body: ProductFieldsTranslationRequest): MasterProductDto {
        val lang = translationLanguage(body.language)
        val master = masterProductCol.find(eq("_id", id)).firstOrNull() ?: error("Product not found")
        fun field(name: String, value: String): Bson =
            value.trim().let { if (it.isEmpty()) unset("$name.$lang") else set("$name.$lang", it) }
        masterProductCol.updateOne(
            eq("_id", id),
            combine(
                translationUpdate(lang, body.name),
                field("brandTranslations", body.brandName),
                field("companyTranslations", body.companyName),
                field("descriptionTranslations", body.description),
            ),
        )
        val linked = eq("masterProductId", master.id)
        productCol.updateMany(and(linked, eq("name", master.name)), translationUpdate(lang, body.name))
        productCol.updateMany(and(linked, eq("brandName", master.brandName)), field("brandTranslations", body.brandName))
        return masterProductCol.find(eq("_id", id)).first().toDto()
    }

    fun deleteMasterProduct(id: String) {
        masterProductCol.deleteOne(eq("_id", id))
    }

    /**
     * Saves one language column of master product names. Shop products added from a master item
     * that still use the master's English name get the same translation.
     */
    fun saveMasterProductTranslations(body: ProductTranslationsRequest): ProductTranslationsResult {
        val lang = translationLanguage(body.language)
        var updated = 0
        body.items.forEach { item ->
            val master = masterProductCol.find(eq("_id", item.id)).firstOrNull() ?: return@forEach
            val update = translationUpdate(lang, item.name)
            if (masterProductCol.updateOne(eq("_id", master.id), update).matchedCount > 0L) updated++
            productCol.updateMany(and(eq("masterProductId", master.id), eq("name", master.name)), update)
        }
        return ProductTranslationsResult(updated)
    }

    /** Saves one language column of a shop's own (POS) product names. */
    fun saveShopProductTranslations(shopId: String, body: ProductTranslationsRequest): ProductTranslationsResult {
        val lang = translationLanguage(body.language)
        val updated = body.items.count { item ->
            productCol.updateOne(and(eq("_id", item.id), eq("shopId", shopId)), translationUpdate(lang, item.name)).matchedCount > 0L
        }
        return ProductTranslationsResult(updated)
    }

    private fun translationLanguage(code: String): String {
        val lang = code.trim().lowercase()
        require(lang in PRODUCT_LANGUAGES) { "Unsupported language: $code" }
        return lang
    }

    /** Hindi is mirrored into the legacy `nameHi` field that older apps read. */
    private fun translationUpdate(lang: String, name: String): Bson {
        val value = name.trim()
        val field = "translations.$lang"
        val updates = mutableListOf(if (value.isEmpty()) unset(field) else set(field, value))
        if (lang == HINDI) updates += set("nameHi", value)
        return combine(updates)
    }

    private fun cleanTranslations(raw: Map<String, String>, nameHi: String): Map<String, String> {
        val cleaned = raw.mapKeys { it.key.trim().lowercase() }
            .filter { (lang, name) -> lang in PRODUCT_LANGUAGES && name.isNotBlank() }
            .mapValues { it.value.trim() }
        val hi = nameHi.trim()
        return if (hi.isNotEmpty()) cleaned + (HINDI to hi) else cleaned
    }

    /** Device pushes carry stale or no translations; translations are edited on the server only. */
    private fun ProductDoc.keepTranslations(previous: ProductDoc?): ProductDoc =
        if (previous == null) {
            this
        } else {
            copy(
                translations = previous.translations,
                brandTranslations = previous.brandTranslations.takeIf { previous.brandName == brandName }.orEmpty(),
            )
        }

    private fun translationRegexes(pattern: String): Array<Bson> =
        PRODUCT_LANGUAGES.map { regex("translations.$it", pattern, "i") }.toTypedArray()

    private class ImportTally(val dryRun: Boolean) {
        var productsCreated = 0
        var productsUpdated = 0
        var variantsCreated = 0
        var variantsUpdated = 0
        val errors = mutableListOf<ProductImportErrorDto>()

        fun count(isNew: Boolean, merge: VariantMergeResult) {
            if (isNew) productsCreated++ else productsUpdated++
            variantsCreated += merge.created
            variantsUpdated += merge.updated
        }

        fun report() = ProductImportReportDto(dryRun, productsCreated, productsUpdated, variantsCreated, variantsUpdated, errors)
    }

    private inline fun ImportTally.row(group: SheetProduct, block: () -> Unit) {
        runCatching(block).onFailure { errors += ProductImportErrorDto(group.firstRow, it.message ?: "Invalid row") }
    }

    /** Creates or updates shop products + variants from a sheet ([ProductSheet] layout). */
    fun importShopProducts(shopId: String, bytes: ByteArray, fileName: String, dryRun: Boolean): ProductImportReportDto {
        val groups = ProductSheet.group(ProductSheet.read(bytes, fileName))
        val existing = productCol.find(eq("shopId", shopId)).toList()
        val byId = existing.associateBy { it.id }
        val byBarcode = buildMap {
            existing.forEach { p ->
                p.barcode?.let { put(it, p) }
                p.variants.forEach { v -> v.barcode?.let { put(it, p) } }
            }
        }
        val byName = existing.associateBy { ProductSheet.nameKey(it.name, it.brandName) }
        val tally = ImportTally(dryRun)
        groups.forEach { g ->
            tally.row(g) {
                val id = g.text(SheetCol.PRODUCT_ID)
                val match = id.takeIf { it.isNotBlank() }?.let { byId[it] ?: error("product_id '$it' is not in this shop") }
                    ?: g.barcodes.firstNotNullOfOrNull { byBarcode[it] }
                    ?: byName[ProductSheet.nameKey(g.text(SheetCol.NAME), g.text(SheetCol.BRAND))]
                val current = match?.toDto(includeInactiveVariants = true)
                val merge = ProductSheet.mergeVariants(current?.variants.orEmpty(), g.variantRows)
                val row = g.productRow
                val name = g.text(SheetCol.NAME).ifBlank { current?.name.orEmpty() }
                require(name.isNotBlank()) { "name is required for a new product" }
                val price = row?.number(SheetCol.PRICE)
                require(current != null || merge.variants.isNotEmpty() || (price ?: 0.0) > 0.0) { "price is required for '$name'" }
                val category = g.text(SheetCol.CATEGORY).uppercase().replace(' ', '_')
                    .takeIf { it in SHOP_CATEGORIES } ?: current?.category ?: DEFAULT_SHOP_CATEGORY
                val dto = ProductDto(
                    id = current?.id ?: "prod_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    shopId = shopId,
                    name = name,
                    nameHi = g.text(SheetCol.NAME_HI).ifBlank { current?.nameHi.orEmpty() },
                    category = category,
                    unit = g.unit ?: current?.unit ?: "PIECE",
                    barcode = g.text(SheetCol.BARCODE).ifBlank { null } ?: current?.barcode,
                    sellingPrice = price ?: current?.sellingPrice ?: merge.variants.minOfOrNull { it.price } ?: 0.0,
                    costPrice = g.number(SheetCol.COST_PRICE) ?: current?.costPrice ?: 0.0,
                    stockQty = ((row?.number(SheetCol.STOCK) ?: current?.stockQty ?: 0.0) + (row?.number(SheetCol.STOCK_ADD) ?: 0.0))
                        .coerceAtLeast(0.0),
                    lowStockThreshold = g.number(SheetCol.LOW_STOCK_ALERT) ?: current?.lowStockThreshold ?: 0.0,
                    voiceAlias = g.text(SheetCol.VOICE_ALIAS).ifBlank { null } ?: current?.voiceAlias,
                    imageUrls = row?.text(SheetCol.IMAGE_URL)?.ifBlank { null }?.let { listOf(it) } ?: current?.imageUrls.orEmpty(),
                    variants = merge.variants,
                    brandName = g.text(SheetCol.BRAND).ifBlank { current?.brandName.orEmpty() },
                    masterProductId = current?.masterProductId,
                    active = row?.flag(SheetCol.ACTIVE) ?: current?.active ?: true,
                    categoryId = current?.categoryId,
                    subCategoryId = current?.subCategoryId,
                )
                val doc = dto.toDoc()
                if (!dryRun) {
                    productCol.replaceOne(eq("_id", doc.id), doc, ReplaceOptions().upsert(true))
                    recordPriceChange(match, doc)
                    assetJanitor.retire(match.imageKeys(), doc.imageKeys())
                }
                tally.count(match == null, merge)
            }
        }
        return tally.report()
    }

    /** Creates or updates master catalog products; unknown category names are created. */
    fun importMasterProducts(bytes: ByteArray, fileName: String, dryRun: Boolean): ProductImportReportDto {
        val groups = ProductSheet.group(ProductSheet.read(bytes, fileName))
        val existing = masterProductCol.find().toList().map { it.toDto() }
        val byId = existing.associateBy { it.id }
        val byBarcode = buildMap {
            existing.forEach { p ->
                p.barcode?.let { put(it, p) }
                p.variants.forEach { v -> v.barcode?.let { put(it, p) } }
            }
        }
        val byName = existing.associateBy { ProductSheet.nameKey(it.name, it.brandName) }
        val categories = categoryCol.find().toList().toMutableList()
        fun categoryId(name: String): String {
            val key = name.trim()
            categories.firstOrNull { it.id.equals(key, true) || it.name.equals(key, true) }?.let { return it.id }
            if (dryRun) return key
            val created = upsertMasterCategory(MasterCategoryUpsert(name = key))
            categories += CategoryDoc(created.id, created.name, created.parentId)
            return created.id
        }
        val tally = ImportTally(dryRun)
        groups.forEach { g ->
            tally.row(g) {
                val id = g.text(SheetCol.PRODUCT_ID)
                val current = byId[id]
                    ?: g.barcodes.firstNotNullOfOrNull { byBarcode[it] }
                    ?: byName[ProductSheet.nameKey(g.text(SheetCol.NAME), g.text(SheetCol.BRAND))]
                val merge = ProductSheet.mergeVariants(current?.variants.orEmpty(), g.variantRows)
                val row = g.productRow
                val name = g.text(SheetCol.NAME).ifBlank { current?.name.orEmpty() }
                require(name.isNotBlank()) { "name is required for a new product" }
                val price = row?.number(SheetCol.PRICE)
                val category = g.text(SheetCol.CATEGORY).ifBlank { null }?.let(::categoryId)
                    ?: current?.categoryId ?: categoryId(DEFAULT_IMPORT_CATEGORY)
                val brand = g.text(SheetCol.BRAND).ifBlank { current?.brandName.orEmpty() }
                val upsert = MasterProductUpsert(
                    id = current?.id ?: id.ifBlank { null },
                    name = name,
                    nameHi = g.text(SheetCol.NAME_HI).ifBlank { current?.nameHi.orEmpty() },
                    categoryId = category,
                    unit = g.unit ?: current?.unit ?: "PIECE",
                    barcode = g.text(SheetCol.BARCODE).ifBlank { null } ?: current?.barcode,
                    imageUrls = row?.text(SheetCol.IMAGE_URL)?.ifBlank { null }?.let { listOf(it) } ?: current?.imageUrls.orEmpty(),
                    brandName = brand,
                    companyName = current?.companyName?.ifBlank { null } ?: brand,
                    subcategoryId = current?.subcategoryId,
                    salePrice = price ?: current?.salePrice ?: merge.variants.minOfOrNull { it.price } ?: 0.0,
                    cost = g.number(SheetCol.COST_PRICE) ?: current?.cost ?: 0.0,
                    active = row?.flag(SheetCol.ACTIVE) ?: current?.active ?: true,
                    description = g.text(SheetCol.DESCRIPTION).ifBlank { current?.description.orEmpty() },
                    sku = row?.text(SheetCol.SKU)?.ifBlank { null } ?: current?.sku.orEmpty(),
                    stockQty = ((row?.number(SheetCol.STOCK) ?: current?.stockQty ?: 0.0) + (row?.number(SheetCol.STOCK_ADD) ?: 0.0))
                        .coerceAtLeast(0.0),
                    lowStockThreshold = g.number(SheetCol.LOW_STOCK_ALERT) ?: current?.lowStockThreshold ?: 0.0,
                    tags = current?.tags.orEmpty(),
                    weightKg = current?.weightKg ?: 0.0,
                    dimensions = current?.dimensions.orEmpty(),
                    variants = merge.variants,
                )
                if (!dryRun) upsertMasterProduct(upsert)
                tally.count(current == null, merge)
            }
        }
        return tally.report()
    }

    fun exportShopProducts(shopId: String): ByteArray =
        ProductSheet.write(
            productCol.find(eq("shopId", shopId)).toList().sortedBy { it.name.lowercase() }.flatMap { p ->
                val dto = p.toDto(includeInactiveVariants = true)
                val product = mapOf(
                    SheetCol.PRODUCT_ID to dto.id, SheetCol.NAME to dto.name, SheetCol.NAME_HI to dto.nameHi,
                    SheetCol.BRAND to dto.brandName, SheetCol.CATEGORY to dto.category, SheetCol.UNIT to dto.unit,
                    SheetCol.BARCODE to dto.barcode, SheetCol.COST_PRICE to dto.costPrice,
                    SheetCol.LOW_STOCK_ALERT to dto.lowStockThreshold, SheetCol.VOICE_ALIAS to dto.voiceAlias,
                )
                sheetRows(product, dto.variants, dto.sellingPrice, dto.stockQty, dto.active)
            },
        )

    fun exportMasterProducts(): ByteArray {
        val categoryNames = categoryCol.find().toList().associate { it.id to it.name }
        return ProductSheet.write(
            masterProductCol.find().toList().sortedBy { it.name.lowercase() }.flatMap { doc ->
                val p = doc.toDto()
                val product = mapOf(
                    SheetCol.PRODUCT_ID to p.id, SheetCol.NAME to p.name, SheetCol.NAME_HI to p.nameHi,
                    SheetCol.BRAND to p.brandName, SheetCol.CATEGORY to (categoryNames[p.categoryId] ?: p.categoryId),
                    SheetCol.UNIT to p.unit, SheetCol.BARCODE to p.barcode, SheetCol.COST_PRICE to p.cost,
                    SheetCol.LOW_STOCK_ALERT to p.lowStockThreshold, SheetCol.DESCRIPTION to p.description,
                )
                sheetRows(product, p.variants, p.salePrice, p.stockQty, p.active)
            },
        )
    }

    /** One row per variant (bundle links written as the base label), or one product row. */
    private fun sheetRows(
        product: Map<String, Any?>,
        variants: List<ProductVariantDto>,
        price: Double,
        stock: Double,
        active: Boolean,
    ): List<Map<String, Any?>> {
        if (variants.isEmpty()) {
            return listOf(product + mapOf(SheetCol.PRICE to price, SheetCol.STOCK to stock, SheetCol.ACTIVE to active))
        }
        val labels = variants.associate { it.id to it.name }
        return variants.map { v ->
            product + mapOf(
                SheetCol.VARIANT_ID to v.id, SheetCol.VARIANT_LABEL to v.name, SheetCol.SELL_MODE to v.sellMode,
                SheetCol.PACK_SIZE to v.packSize.takeIf { it > 0 }, SheetCol.PACK_UNIT to v.packUnit,
                SheetCol.BUNDLE_COUNT to v.bundleCount.takeIf { it > 0 }, SheetCol.BUNDLE_OF to labels[v.baseVariantId],
                SheetCol.PRICE to v.price, SheetCol.MRP to v.mrp.takeIf { it > 0 }, SheetCol.STOCK to v.stockQty,
                SheetCol.VARIANT_BARCODE to v.barcode, SheetCol.SKU to v.sku,
                SheetCol.MIN_QTY to v.minQty.takeIf { it > 0 }, SheetCol.STEP_QTY to v.stepQty.takeIf { it > 0 },
                SheetCol.ACTIVE to v.active, SheetCol.IMAGE_URL to v.imageUrls.firstOrNull(),
            )
        }
    }

    private data class ExportLink(val shopId: String?, val expiresAt: Long)

    private val exportLinks = java.util.concurrent.ConcurrentHashMap<String, ExportLink>()

    /** One-time download path so mobile / browser clients can open the export without a bearer token. */
    fun createExportLink(shopId: String?): FileLinkDto {
        val now = System.currentTimeMillis()
        exportLinks.entries.removeIf { it.value.expiresAt < now }
        val token = UUID.randomUUID().toString().replace("-", "")
        exportLinks[token] = ExportLink(shopId, now + EXPORT_LINK_TTL_MS)
        return FileLinkDto("files/products-export/$token")
    }

    /** Null when the token is unknown, used or expired. Null shopId = master catalog export. */
    fun consumeExportLink(token: String): ByteArray? {
        val link = exportLinks.remove(token)?.takeIf { it.expiresAt >= System.currentTimeMillis() } ?: return null
        return link.shopId?.let(::exportShopProducts) ?: exportMasterProducts()
    }

    fun shopTypes(): List<ShopTypeDto> =
        shopTypeCol.find().toList().map { it.toDto(it.translations.localized(it.name)) }

    private fun ShopTypeDoc.toDto(displayName: String = name) = ShopTypeDto(id, displayName, active, translations)

    fun upsertShopType(body: ShopTypeUpsert): ShopTypeDto {
        val name = body.name.trim()
        require(name.isNotEmpty()) { "Shop type name is required" }
        val givenId = body.id?.takeIf { it.isNotBlank() }
        val id = givenId ?: name.uppercase().replace(Regex("[^A-Z0-9]+"), "_").trim('_')
        require(id.isNotEmpty()) { "Shop type name must contain letters or digits" }
        val all = shopTypeCol.find().toList()
        val key = name.lowercase()
        val clash = all.firstOrNull { other ->
            other.id != givenId && (
                (givenId == null && other.id == id) ||
                    other.name.trim().lowercase() == key ||
                    other.translations.values.any { it.trim().lowercase() == key }
                )
        }
        require(clash == null) { "Shop type '${clash?.name}' already exists" }
        val existing = all.firstOrNull { it.id == id }
        val incoming = body.translations
            .mapKeys { it.key.trim().lowercase() }
            .filter { (lang, value) -> lang in PRODUCT_LANGUAGES && value.isNotBlank() }
            .mapValues { it.value.trim() }
        val doc = ShopTypeDoc(id, name, body.active, existing?.translations.orEmpty() + incoming)
        shopTypeCol.replaceOne(eq("_id", id), doc, ReplaceOptions().upsert(true))
        return doc.toDto()
    }

    fun saveShopTypeTranslation(id: String, body: CategoryTranslationRequest): ShopTypeDto {
        val lang = translationLanguage(body.language)
        val field = "translations.$lang"
        val value = body.name.trim()
        if (shopTypeCol.updateOne(eq("_id", id), if (value.isEmpty()) unset(field) else set(field, value)).matchedCount == 0L) {
            error("Shop type not found")
        }
        return shopTypeCol.find(eq("_id", id)).first().toDto()
    }

    private fun normalizeShopTypes(ids: List<String>): List<String> =
        ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun deleteShopType(id: String) {
        shopTypeCol.deleteOne(eq("_id", id))
    }

    fun uploadAsset(
        prefix: String,
        fileName: String,
        bytes: ByteArray,
        contentType: String,
        thumbnail: ByteArray? = null,
    ): UploadResultDto = assetStore.save(prefix, fileName, bytes, contentType, thumbnail)

    fun createShopAdmin(
        name: String,
        shopType: String,
        address: String,
        lat: Double,
        lng: Double,
        active: Boolean,
        imageUrl: String? = null,
        shopTypes: List<String> = emptyList(),
        ownerName: String = "",
        ownerPhone: String = "",
        ownerEmail: String = "",
        city: String = "",
        state: String = "",
        zip: String = "",
        country: String = "India",
        registrationNumber: String = "",
        taxId: String = "",
        operatingHours: List<ShopHoursDayDto> = emptyList(),
        features: ShopFeaturesDto? = null,
        loginUsername: String = "",
        loginPassword: String = "",
    ): AdminShopDto {
        require(name.isNotBlank()) { "Shop name is required" }
        val types = normalizeShopTypes(shopTypes).ifEmpty { normalizeShopTypes(listOf(shopType)) }
        require(types.isNotEmpty()) { "Shop category is required" }
        require(address.isNotBlank() || city.isNotBlank()) { "Shop address is required" }
        validateShopLocation(lat, lng)
        val phone = ownerPhone.trim().takeIf { it.isNotEmpty() }?.let { Security.normalizePhone(it) }
        require(phone == null || phone.length == 10) { "Owner phone must be a 10-digit mobile number" }
        require(ownerEmail.isBlank() || EMAIL_REGEX.matches(ownerEmail.trim())) { "Owner email is invalid" }
        val username = normalizeLoginUsername(loginUsername.ifBlank { phone.orEmpty() })
        require(username.isNotEmpty()) { "Login username (or owner phone) is required" }
        require(loginPassword.trim().length >= MIN_SHOP_PASSWORD) {
            "Login password must be at least $MIN_SHOP_PASSWORD characters"
        }
        require(shopUserCol.find(eq("username", username)).firstOrNull() == null) {
            "Login username '$username' is already taken"
        }
        val id = "shop_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()
        val composedAddress = listOf(address, city, state, zip, country)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
        shopCol.insertOne(
            ShopDoc(
                id = id,
                name = name.trim(),
                imageUrl = assets.toKeyOrNull(imageUrl),
                rating = 0.0,
                ratingCount = 0,
                lat = lat,
                lng = lng,
                isOpen = true,
                active = active,
                paymentsEnabled = true,
                discountPercent = 0.0,
                deliveryRadiusKm = platform().defaultShopDeliveryRadiusKm,
                upiId = config.defaultShopUpi,
                address = composedAddress.ifBlank { address },
                shopType = types.first(),
                shopTypes = types,
                joinedAt = now,
                features = features?.let {
                    ShopFeaturesDoc(
                        voiceSearch = it.voiceSearch,
                        barcodeSearch = it.barcodeSearch,
                        reportGeneration = it.reportGeneration,
                        onlineOrders = it.onlineOrders,
                        inventoryAlerts = it.inventoryAlerts,
                        barcodeScanner = it.barcodeScanner,
                    )
                } ?: ShopFeaturesDoc(),
                ownerName = ownerName.trim(),
                ownerPhone = phone ?: ownerPhone.trim(),
                ownerEmail = ownerEmail.trim(),
                city = city.trim(),
                state = state.trim(),
                zip = zip.trim(),
                country = country.trim().ifBlank { "India" },
                registrationNumber = registrationNumber.trim(),
                taxId = taxId.trim(),
                operatingHours = operatingHours.map {
                    ShopHoursDayDoc(it.day, it.start, it.end, it.closed)
                },
            ),
        )
        runCatching {
            shopUserCol.insertOne(
                ShopUserDoc(
                    id = security.randomId("user"),
                    shopId = id,
                    username = username,
                    passwordHash = security.hashPassword(loginPassword),
                    displayName = ownerName.trim().ifBlank { name.trim() },
                    role = "SHOP",
                ),
            )
        }.onFailure {
            shopCol.deleteOne(eq("_id", id))
            throw it
        }
        return shopById(id).toAdminDto(username)
    }

    private fun validateShopLocation(lat: Double, lng: Double) {
        require(lat in -90.0..90.0 && lng in -180.0..180.0) { "Shop location is invalid" }
        require(lat != 0.0 || lng != 0.0) { "Pick the shop location on the map" }
    }

    private fun normalizeLoginUsername(raw: String): String {
        val key = raw.trim().lowercase()
        require(key.isEmpty() || LOGIN_USERNAME_REGEX.matches(key)) {
            "Login username may use 3-40 letters, digits, '.', '_', '-' or '@'"
        }
        return key
    }

    /** Creates or updates the owner POS login of [shopId]; password is optional on update. */
    private fun upsertShopOwnerLogin(shopId: String, rawUsername: String?, password: String?, displayName: String) {
        val pwd = password?.trim().orEmpty()
        val username = rawUsername?.let(::normalizeLoginUsername).orEmpty()
        if (username.isEmpty() && pwd.isEmpty()) return
        if (pwd.isNotEmpty()) {
            require(pwd.length >= MIN_SHOP_PASSWORD) { "Login password must be at least $MIN_SHOP_PASSWORD characters" }
        }
        val current = shopUserCol.find(and(eq("shopId", shopId), eq("role", "SHOP"))).firstOrNull()
        if (username.isNotEmpty()) {
            val taken = shopUserCol.find(eq("username", username)).firstOrNull()
            require(taken == null || taken.id == current?.id) { "Login username '$username' is already taken" }
        }
        if (current == null) {
            require(username.isNotEmpty()) { "Login username is required" }
            require(pwd.isNotEmpty()) { "Login password is required" }
            shopUserCol.insertOne(
                ShopUserDoc(security.randomId("user"), shopId, username, security.hashPassword(pwd), displayName, "SHOP"),
            )
            return
        }
        val updates = buildList {
            if (username.isNotEmpty()) add(set("username", username))
            if (pwd.isNotEmpty()) add(set("passwordHash", security.hashPassword(pwd)))
        }
        if (updates.isNotEmpty()) shopUserCol.updateOne(eq("_id", current.id), combine(updates))
    }

    private fun shopLoginUsernames(): Map<String, String> =
        shopUserCol.find(eq("role", "SHOP")).toList()
            .groupBy { it.shopId }
            .mapValues { (_, users) -> users.first().username }

    fun patchShop(
        shopId: String,
        active: Boolean?,
        payments: Boolean?,
        features: ShopFeaturesDto? = null,
        imageUrl: String? = null,
        name: String? = null,
        address: String? = null,
        shopType: String? = null,
        ownerName: String? = null,
        ownerPhone: String? = null,
        ownerEmail: String? = null,
        city: String? = null,
        state: String? = null,
        zip: String? = null,
        country: String? = null,
        registrationNumber: String? = null,
        taxId: String? = null,
        lat: Double? = null,
        lng: Double? = null,
        operatingHours: List<ShopHoursDayDto>? = null,
        loginUsername: String? = null,
        loginPassword: String? = null,
        shopTypes: List<String>? = null,
        upiId: String? = null,
        deliveryRadiusKm: Double? = null,
        discountPercent: Double? = null,
        deliveryUntil: String? = null,
        homeDeliveryEnabled: Boolean? = null,
        minOrderValueInr: Double? = null,
        freeDeliveryEnabled: Boolean? = null,
        freeDeliveryAboveInr: Double? = null,
        selfCollectEnabled: Boolean? = null,
        payAtCollectEnabled: Boolean? = null,
        udhaar: UdhaarReminderPatch? = null,
    ) {
        val shop = shopById(shopId)
        require(minOrderValueInr == null || minOrderValueInr in 0.0..MAX_SHOP_ORDER_LIMIT_INR) {
            "Minimum order amount must be 0-${MAX_SHOP_ORDER_LIMIT_INR.toLong()}"
        }
        require(freeDeliveryAboveInr == null || freeDeliveryAboveInr in 1.0..MAX_SHOP_ORDER_LIMIT_INR) {
            "Free delivery amount must be 1-${MAX_SHOP_ORDER_LIMIT_INR.toLong()}"
        }
        require(deliveryUntil.isNullOrBlank() || parseHhMm(deliveryUntil) != null) { "Delivery time must be HH:mm" }
        require(deliveryRadiusKm == null || deliveryRadiusKm in 1.0..100.0) { "Delivery radius must be 1-100 km" }
        require(discountPercent == null || discountPercent in 0.0..90.0) { "Discount must be 0-90%" }
        if (name != null) require(name.isNotBlank()) { "Shop name is required" }
        if (lat != null || lng != null) validateShopLocation(lat ?: shop.lat, lng ?: shop.lng)
        val phone = ownerPhone?.trim()?.takeIf { it.isNotEmpty() }?.let { Security.normalizePhone(it) }
        require(phone == null || phone.length == 10) { "Owner phone must be a 10-digit mobile number" }
        require(ownerEmail.isNullOrBlank() || EMAIL_REGEX.matches(ownerEmail.trim())) { "Owner email is invalid" }
        upsertShopOwnerLogin(shopId, loginUsername, loginPassword, (ownerName ?: shop.ownerName).ifBlank { shop.name })
        val updates = buildList {
            if (active != null) add(set("active", active))
            if (payments != null) add(set("paymentsEnabled", payments))
            if (features != null) {
                add(set("features", ShopFeaturesDoc(
                    voiceSearch = features.voiceSearch,
                    barcodeSearch = features.barcodeSearch,
                    reportGeneration = features.reportGeneration,
                    onlineOrders = features.onlineOrders,
                    inventoryAlerts = features.inventoryAlerts,
                    barcodeScanner = features.barcodeScanner,
                )))
            }
            if (imageUrl != null) add(set("imageUrl", assets.toKeyOrNull(imageUrl)))
            if (name != null) add(set("name", name.trim()))
            if (address != null) add(set("address", address.trim()))
            val types = shopTypes?.let(::normalizeShopTypes).orEmpty()
            if (types.isNotEmpty()) {
                add(set("shopType", types.first()))
                add(set("shopTypes", types))
            } else if (!shopType.isNullOrBlank() && shopType.trim() != shop.shopType) {
                // Single-type (older) clients swap only the primary type and keep the extra ones.
                val primary = shopType.trim()
                add(set("shopType", primary))
                add(set("shopTypes", (listOf(primary) + shop.allShopTypes().drop(1)).distinct()))
            }
            if (ownerName != null) add(set("ownerName", ownerName.trim()))
            if (ownerPhone != null) add(set("ownerPhone", phone ?: ownerPhone.trim()))
            if (ownerEmail != null) add(set("ownerEmail", ownerEmail.trim()))
            if (city != null) add(set("city", city.trim()))
            if (state != null) add(set("state", state.trim()))
            if (zip != null) add(set("zip", zip.trim()))
            if (country != null) add(set("country", country.trim()))
            if (registrationNumber != null) add(set("registrationNumber", registrationNumber.trim()))
            if (taxId != null) add(set("taxId", taxId.trim()))
            if (lat != null) add(set("lat", lat))
            if (lng != null) add(set("lng", lng))
            if (operatingHours != null) {
                add(set("operatingHours", operatingHours.map { ShopHoursDayDoc(it.day, it.start, it.end, it.closed) }))
            }
            if (upiId != null) add(set("upiId", upiId.trim()))
            if (deliveryRadiusKm != null) add(set("deliveryRadiusKm", deliveryRadiusKm))
            if (discountPercent != null) add(set("discountPercent", discountPercent))
            if (deliveryUntil != null) add(set("deliveryUntil", parseHhMm(deliveryUntil)?.toString().orEmpty()))
            if (homeDeliveryEnabled != null) add(set("homeDeliveryEnabled", homeDeliveryEnabled))
            if (minOrderValueInr != null) add(set("minOrderValueInr", minOrderValueInr))
            if (freeDeliveryEnabled != null) add(set("freeDeliveryEnabled", freeDeliveryEnabled))
            if (freeDeliveryAboveInr != null) add(set("freeDeliveryAboveInr", freeDeliveryAboveInr))
            if (selfCollectEnabled != null) add(set("selfCollectEnabled", selfCollectEnabled))
            if (payAtCollectEnabled != null) add(set("payAtCollectEnabled", payAtCollectEnabled))
            udhaar?.let { u ->
                u.enabled?.let { add(set("udhaarAutoRemind", it)) }
                u.everyDays?.let { add(set("udhaarRemindEveryDays", it.coerceIn(1, 60))) }
                u.minDueInr?.let { add(set("udhaarRemindMinInr", it.coerceIn(1.0, MAX_SHOP_ORDER_LIMIT_INR))) }
                u.sms?.let { add(set("udhaarRemindSms", it)) }
                u.whatsapp?.let { add(set("udhaarRemindWhatsapp", it)) }
            }
        }
        if (updates.isNotEmpty()) {
            shopCol.updateOne(eq("_id", shopId), combine(updates))
        }
        if (imageUrl != null) assetJanitor.retire(listOf(shop.imageUrl), listOf(imageUrl))
    }

    private fun shopUser(userId: String): ShopUserDoc =
        shopUserCol.find(eq("_id", userId)).firstOrNull() ?: error("Unauthorized")

    /** Returns the caller's shop id when its login is active and holds [permission]. */
    fun requireShopPermission(userId: String, permission: String): String {
        val user = shopUser(userId)
        if (!user.active || permission !in effectivePermissions(user)) error("Forbidden")
        return user.shopId
    }

    private fun ShopUserDoc.toStaffDto() = ShopStaffDto(
        id = id,
        username = username,
        displayName = displayName,
        role = role,
        permissions = effectivePermissions(this),
        active = active,
        roleTitle = roleTitle,
    )

    fun shopProfile(userId: String): ShopProfileDto {
        val user = shopUser(userId)
        if (!user.active) error("Forbidden")
        val login = shopUserCol.find(and(eq("shopId", user.shopId), eq("role", ShopRole.ADMIN)))
            .firstOrNull()?.username.orEmpty()
        val shop = shopById(user.shopId)
        return ShopProfileDto(
            shop.copy(features = billing.effectiveFeatures(shop.id, shop.features)).toAdminDto(login),
            user.toStaffDto(),
        )
    }

    fun updateShopProfile(userId: String, patch: AdminShopPatch): ShopProfileDto {
        require(patch.features == null) { "Shop features are managed by Jansho master" }
        val shopId = shopUser(userId).shopId
        if (patch != AdminShopPatch()) requireShopPermission(userId, ShopPerm.SHOP_PROFILE)
        patchShop(
            shopId = shopId,
            active = patch.active,
            payments = patch.paymentsEnabled,
            features = null,
            imageUrl = patch.imageUrl,
            name = patch.name,
            address = patch.address,
            shopType = patch.shopType,
            shopTypes = patch.shopTypes,
            ownerName = patch.ownerName,
            ownerPhone = patch.ownerPhone,
            ownerEmail = patch.ownerEmail,
            city = patch.city,
            state = patch.state,
            zip = patch.zip,
            country = patch.country,
            registrationNumber = patch.registrationNumber,
            taxId = patch.taxId,
            lat = patch.lat,
            lng = patch.lng,
            operatingHours = patch.operatingHours,
            loginUsername = patch.loginUsername,
            loginPassword = patch.loginPassword,
            upiId = null,
            deliveryRadiusKm = patch.deliveryRadiusKm,
            discountPercent = patch.discountPercent,
            deliveryUntil = patch.deliveryUntil,
            homeDeliveryEnabled = patch.homeDeliveryEnabled,
            minOrderValueInr = patch.minOrderValueInr,
            freeDeliveryEnabled = patch.freeDeliveryEnabled,
            freeDeliveryAboveInr = patch.freeDeliveryAboveInr,
            selfCollectEnabled = patch.selfCollectEnabled,
            payAtCollectEnabled = patch.payAtCollectEnabled,
            udhaar = patch.udhaarReminder,
        )
        return shopProfile(userId)
    }

    fun listStaff(userId: String): List<ShopStaffDto> {
        val shopId = requireShopPermission(userId, ShopPerm.MANAGE_STAFF)
        return shopUserCol.find(eq("shopId", shopId)).toList()
            .sortedWith(compareBy({ it.role != ShopRole.ADMIN }, { it.displayName.lowercase() }))
            .map { it.toStaffDto() }
    }

    /** Self-service onboarding: is [rawUsername] free for a new owner login? */
    fun registrationUsernameAvailability(rawUsername: String): UsernameAvailabilityDto {
        val username = normalizeLoginUsername(rawUsername)
        if (username.isEmpty()) return UsernameAvailabilityDto(username, available = false)
        return UsernameAvailabilityDto(username, shopUserCol.find(eq("username", username)).firstOrNull() == null)
    }

    /** Consumes a phone OTP without creating a customer account; returns the normalized phone. */
    fun verifyPhoneOtp(phone: String, code: String, sessionId: String?): String = otp.verify(phone, code, sessionId)

    fun shopOwnerExists(phone: String): Boolean = shopCol.find(eq("ownerPhone", phone)).firstOrNull() != null

    fun staffUsernameAvailability(userId: String, rawUsername: String): UsernameAvailabilityDto {
        requireShopPermission(userId, ShopPerm.MANAGE_STAFF)
        val username = normalizeLoginUsername(rawUsername)
        if (username.isEmpty()) return UsernameAvailabilityDto(username, available = false)
        return UsernameAvailabilityDto(username, shopUserCol.find(eq("username", username)).firstOrNull() == null)
    }

    /** Creates an EXECUTIVE login when [staffId] is null; admin (`SHOP`) logins are managed by master. */
    fun upsertStaff(userId: String, staffId: String?, body: ShopStaffUpsert): ShopStaffDto {
        val shopId = requireShopPermission(userId, ShopPerm.MANAGE_STAFF)
        val permissions = body.permissions.filter { it in ShopPerm.ALL }.distinct()
        val granterPermissions = effectivePermissions(shopUser(userId))
        if (!permissions.all { it in granterPermissions }) error("Forbidden: you can only grant access you have")
        val roleTitle = body.roleTitle.trim().take(MAX_ROLE_TITLE)
        val password = body.password.trim()
        if (password.isNotEmpty()) {
            require(password.length >= MIN_SHOP_PASSWORD) { "Password must be at least $MIN_SHOP_PASSWORD characters" }
        }
        if (staffId == null) {
            val username = normalizeLoginUsername(body.username)
            require(username.isNotEmpty()) { "Login username is required" }
            require(password.isNotEmpty()) { "Password is required" }
            require(body.displayName.isNotBlank()) { "Name is required" }
            require(shopUserCol.find(eq("username", username)).firstOrNull() == null) {
                "Login username '$username' is already taken"
            }
            val doc = ShopUserDoc(
                id = security.randomId("user"),
                shopId = shopId,
                username = username,
                passwordHash = security.hashPassword(password),
                displayName = body.displayName.trim(),
                role = ShopRole.EXECUTIVE,
                permissions = permissions,
                active = body.active,
                createdAt = System.currentTimeMillis(),
                roleTitle = roleTitle,
            )
            shopUserCol.insertOne(doc)
            return doc.toStaffDto()
        }
        val current = shopUserCol.find(and(eq("_id", staffId), eq("shopId", shopId))).firstOrNull()
            ?: error("Staff login not found")
        require(current.role == ShopRole.EXECUTIVE) { "Admin logins can only be changed from the master portal" }
        requireCanManage(granterPermissions, current)
        require(current.id != userId || body.active) { "You cannot disable your own login" }
        // Keep access the editor cannot see/grant; otherwise a limited manager would silently strip it.
        val retained = current.permissions.filter { it in ShopPerm.ALL && it !in granterPermissions }
        val updates = buildList {
            if (body.displayName.isNotBlank()) add(set("displayName", body.displayName.trim()))
            if (password.isNotEmpty()) add(set("passwordHash", security.hashPassword(password)))
            add(set("permissions", (retained + permissions).distinct()))
            add(set("active", body.active))
            add(set("roleTitle", roleTitle))
        }
        shopUserCol.updateOne(eq("_id", current.id), combine(updates))
        return shopUser(current.id).toStaffDto()
    }

    fun deleteStaff(userId: String, staffId: String) {
        val shopId = requireShopPermission(userId, ShopPerm.MANAGE_STAFF)
        require(staffId != userId) { "You cannot delete your own login" }
        val current = shopUserCol.find(and(eq("_id", staffId), eq("shopId", shopId))).firstOrNull()
            ?: error("Staff login not found")
        require(current.role == ShopRole.EXECUTIVE) { "Admin logins can only be changed from the master portal" }
        requireCanManage(effectivePermissions(shopUser(userId)), current)
        shopUserCol.deleteOne(eq("_id", staffId))
    }

    /** Executives holding full admin access can only be edited / disabled / removed by another admin. */
    private fun requireCanManage(granterPermissions: List<String>, target: ShopUserDoc) {
        if (ShopPerm.ADMIN in target.permissions && ShopPerm.ADMIN !in granterPermissions) {
            error("Forbidden: only a shop admin can change a login with full admin access")
        }
    }

    private fun OfferDoc.toShopOfferDto() = ShopOfferDto(
        id = id,
        title = title,
        description = description,
        scope = scope,
        discountType = discountType,
        value = value,
        productIds = productIds,
        minBillAmount = minBillAmount,
        active = active,
        startsAtEpochMs = startsAt,
        endsAtEpochMs = endsAt,
    )

    /** Live offers for billing (any shop login); full list incl. inactive for [ShopPerm.OFFERS]. */
    fun shopOffers(userId: String, includeInactive: Boolean): List<ShopOfferDto> {
        val shopId = if (includeInactive) requireShopPermission(userId, ShopPerm.OFFERS) else shopUser(userId).shopId
        val rows = if (includeInactive) offerCol.find(eq("shopId", shopId)).toList() else liveOffers(shopId)
        return rows.sortedByDescending { it.createdAt }.map { it.toShopOfferDto() }
    }

    fun saveOffer(userId: String, offerId: String?, body: ShopOfferDto): ShopOfferDto {
        val shopId = requireShopPermission(userId, ShopPerm.OFFERS)
        require(body.title.isNotBlank()) { "Offer title is required" }
        require(body.scope in listOf(OfferScope.BILL, OfferScope.PRODUCT)) { "Invalid offer scope" }
        require(body.discountType in listOf(OfferType.PERCENT, OfferType.FLAT)) { "Invalid discount type" }
        require(body.value > 0.0) { "Discount must be greater than 0" }
        require(body.discountType != OfferType.PERCENT || body.value <= 90.0) { "Percent discount must be at most 90" }
        require(body.scope != OfferScope.PRODUCT || body.productIds.isNotEmpty()) { "Pick at least one product" }
        require(body.minBillAmount >= 0.0) { "Minimum bill cannot be negative" }
        val start = body.startsAtEpochMs
        val end = body.endsAtEpochMs
        require(start == null || end == null || end >= start) { "Offer end must be after start" }
        val existing = offerId?.let { id ->
            offerCol.find(and(eq("_id", id), eq("shopId", shopId))).firstOrNull() ?: error("Offer not found")
        }
        val doc = OfferDoc(
            id = existing?.id ?: security.randomId("off"),
            shopId = shopId,
            title = body.title.trim(),
            description = body.description.trim(),
            discountPercent = if (body.discountType == OfferType.PERCENT) body.value else 0.0,
            scope = body.scope,
            discountType = body.discountType,
            value = body.value,
            productIds = if (body.scope == OfferScope.PRODUCT) body.productIds.distinct() else emptyList(),
            minBillAmount = if (body.scope == OfferScope.BILL) body.minBillAmount else 0.0,
            active = body.active,
            startsAt = start,
            endsAt = end,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
        )
        offerCol.replaceOne(eq("_id", doc.id), doc, ReplaceOptions().upsert(true))
        return doc.toShopOfferDto()
    }

    fun deleteOffer(userId: String, offerId: String) {
        val shopId = requireShopPermission(userId, ShopPerm.OFFERS)
        offerCol.deleteOne(and(eq("_id", offerId), eq("shopId", shopId)))
    }

    fun shopRatingsForStaff(userId: String): List<ShopReviewDto> =
        shopRatings(requireShopPermission(userId, ShopPerm.RATINGS))

    fun replyToRatingAsStaff(userId: String, orderId: String, reply: String): ShopReviewDto =
        replyToRating(requireShopPermission(userId, ShopPerm.RATINGS), orderId, reply)

    /** Records a customer opening the shop catalog; idempotent per visitor per day. */
    fun recordShopVisit(shopId: String, visitorId: String, now: Long = System.currentTimeMillis()) {
        val day = now / DAY_MS
        runCatching {
            shopVisitCol.replaceOne(
                eq("_id", "$shopId:$visitorId:$day"),
                ShopVisitDoc("$shopId:$visitorId:$day", shopId, visitorId, day, now),
                ReplaceOptions().upsert(true),
            )
        }
    }

    fun visitorStats(userId: String, fromEpochMs: Long?, toEpochMs: Long?): VisitorStatsDto {
        val shopId = requireShopPermission(userId, ShopPerm.VISITORS)
        val filters = buildList {
            add(eq("shopId", shopId))
            if (fromEpochMs != null) add(gte("day", fromEpochMs / DAY_MS))
            if (toEpochMs != null) add(lte("day", toEpochMs / DAY_MS))
        }
        val rows = shopVisitCol.find(and(filters))
            .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
            .toList()
        val dayFormat = java.text.SimpleDateFormat("dd MMM", java.util.Locale.ENGLISH)
        val daily = rows.groupBy { it.day }.toSortedMap().map { (day, visits) ->
            AdminChartPointDto(dayFormat.format(java.util.Date(day * DAY_MS)), visits.map { it.visitorId }.distinct().size.toDouble())
        }
        return VisitorStatsDto(
            uniqueVisitors = rows.map { it.visitorId }.distinct().size,
            visitDays = rows.size,
            daily = daily,
        )
    }

    fun listShopsAdmin(): List<ShopDto> = listAdminShops().map { it.toLegacyShopDto() }

    fun listAdminShops(): List<AdminShopDto> {
        val logins = shopLoginUsernames()
        return shopCol.find().toList().map { it.toAdminDto(logins[it.id].orEmpty()) }
            .sortedWith(compareBy({ it.id.toIntOrNull() ?: Int.MAX_VALUE }, { it.name }))
    }

    fun adminShopDetail(shopId: String): AdminShopDetailDto {
        val login = shopUserCol.find(and(eq("shopId", shopId), eq("role", "SHOP"))).firstOrNull()?.username.orEmpty()
        val shop = shopById(shopId).toAdminDto(login)
        val txns = listAdminTransactions(shopId = shopId).transactions
        val uniqueCustomers = txns.mapNotNull { it.customerId }.distinct().size
        return AdminShopDetailDto(
            shop = shop,
            transactions = txns,
            orderCount = txns.size,
            uniqueCustomers = uniqueCustomers,
        )
    }

    fun adminDashboard(fromEpochMs: Long? = null, toEpochMs: Long? = null): AdminDashboardDto {
        val filters = buildList {
            if (fromEpochMs != null) add(gte("createdAt", fromEpochMs))
            if (toEpochMs != null) add(lte("createdAt", toEpochMs))
        }
        // Only the fields needed for totals/charts — full order docs are large and Atlas is remote.
        val rows = orderIdCol.find(if (filters.isEmpty()) Document() else and(filters))
            .projection(include("createdAt", "quote.payable", "items.quantity", "items.unitPrice", "paymentId", "status"))
            .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
            .toList()
        val weekdayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val monthLabels = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val byWeekday = DoubleArray(7)
        val byMonth = DoubleArray(12)
        var paidSum = 0.0
        val cal = java.util.Calendar.getInstance()
        rows.forEach { row ->
            val createdAt = (row["createdAt"] as? Number)?.toLong() ?: 0L
            val quotePayable = ((row["quote"] as? Document)?.get("payable") as? Number)?.toDouble()
            val total = quotePayable ?: (row["items"] as? List<*>).orEmpty().sumOf { item ->
                val doc = item as? Document ?: return@sumOf 0.0
                ((doc["quantity"] as? Number)?.toDouble() ?: 0.0) * ((doc["unitPrice"] as? Number)?.toDouble() ?: 0.0)
            }
            val status = row.getString("status").orEmpty()
            if (!row.getString("paymentId").isNullOrBlank() && status !in setOf("CANCELLED", "REJECTED")) {
                paidSum += total
            }
            cal.timeInMillis = createdAt
            byWeekday[(cal.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7] += total
            byMonth[cal.get(java.util.Calendar.MONTH)] += total
        }
        return AdminDashboardDto(
            shopCount = shopCol.estimatedDocumentCount().toInt(),
            productCount = masterProductCol.estimatedDocumentCount().toInt(),
            transactionAmount = paidSum,
            transactionCount = rows.size,
            userCount = customerCol.estimatedDocumentCount().toInt(),
            partnerCount = partnerCol.estimatedDocumentCount().toInt(),
            salesByWeekday = weekdayLabels.mapIndexed { i, label -> AdminChartPointDto(label, byWeekday[i]) },
            txnTrendByMonth = monthLabels.mapIndexed { i, label -> AdminChartPointDto(label, byMonth[i]) },
        )
    }

    fun listAdminTransactions(
        fromEpochMs: Long? = null,
        toEpochMs: Long? = null,
        shopId: String? = null,
    ): AdminTxnSummaryDto {
        val filters = buildList {
            if (fromEpochMs != null) add(gte("createdAt", fromEpochMs))
            if (toEpochMs != null) add(lte("createdAt", toEpochMs))
            if (shopId != null) add(eq("shopId", shopId))
        }
        val rows = orderCol.find(if (filters.isEmpty()) Document() else and(filters))
            .projection(orderListProjection)
            .sort(Sorts.descending("createdAt"))
            .maxTime(QUERY_MAX_MS, TimeUnit.MILLISECONDS)
            .toList()
        val mapped = mapOrders(rows).map { it.toAdminTxn() }
        return AdminTxnSummaryDto(
            amount = mapped.sumOf { it.paid },
            count = mapped.size,
            transactions = mapped,
        )
    }

    fun adminOrderDetail(orderId: String): AdminTxnDto =
        getOrder(orderId).toAdminTxn()

    suspend fun adminCancelOrder(orderId: String, reason: String?): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        return cancelShopOrder(row.shopId, orderId, reason)
    }

    suspend fun adminRefundOrder(orderId: String): OrderDto {
        val row = orderCol.find(eq("_id", orderId)).firstOrNull() ?: error("Order not found")
        require(row.refundId.isNullOrBlank()) { "Already refunded" }
        require(!row.paymentId.isNullOrBlank()) { "No payment to refund" }
        require(row.paymentMethod != PaymentMethod.UPI_DIRECT) {
            "Paid by UPI directly to the shop: the shop must refund the customer from its UPI app"
        }
        if (row.status !in setOf("DELIVERED", "COMPLETED", "CANCELLED", "REJECTED")) {
            return cancelShopOrder(row.shopId, orderId, "ADMIN_REFUND")
        }
        val refundPaise = refundAmountPaise(row)
        val refundId = refundPayment(row, refundPaise, "ADMIN_REFUND") ?: error("Refund failed")
        orderCol.replaceOne(eq("_id", orderId), row.copy(refundId = refundId))
        row.customerId?.let { customerId ->
            if (refundPaise > 0) {
                txnCol.insertOne(
                    TxnDoc(
                        security.randomId("txn"),
                        orderId,
                        customerId,
                        refundPaise / 100.0,
                        "Refund $orderId",
                        System.currentTimeMillis(),
                    ),
                )
            }
        }
        return getOrder(orderId)
    }

    fun listAdminUsers(fromEpochMs: Long? = null, toEpochMs: Long? = null): List<AdminUserDto> {
        val rows = customerCol.find().toList()
        return rows.map { it.toAdminUserDto() }
            .filter { u ->
                val joined = u.joinedAtEpochMs.takeIf { it > 0 } ?: 0L
                (fromEpochMs == null || joined >= fromEpochMs) &&
                    (toEpochMs == null || joined <= toEpochMs)
            }
            .sortedByDescending { it.joinedAtEpochMs }
    }

    fun patchAdminUser(userId: String, active: Boolean?) {
        if (active != null) {
            customerCol.updateOne(eq("_id", userId), set("active", active))
        }
    }

    fun adminUserDetail(userId: String): AdminUserDetailDto {
        val user = customerCol.find(eq("_id", userId)).firstOrNull()?.toAdminUserDto()
            ?: error("User not found")
        val orders = mapOrders(
            orderCol.find(eq("customerId", userId)).sort(Sorts.descending("createdAt")).toList(),
        ).map { it.toAdminTxn() }
        return AdminUserDetailDto(user, orders)
    }

    fun listAdminPartners(fromEpochMs: Long? = null, toEpochMs: Long? = null): List<AdminPartnerDto> {
        return partnerCol.find().toList()
            .map { it.toAdminPartnerDto() }
            .filter { p ->
                (fromEpochMs == null || p.joinedAtEpochMs >= fromEpochMs) &&
                    (toEpochMs == null || p.joinedAtEpochMs <= toEpochMs)
            }
            .sortedByDescending { it.joinedAtEpochMs }
    }

    fun patchAdminPartner(partnerId: String, active: Boolean?) {
        if (active != null) {
            partnerCol.updateOne(eq("_id", partnerId), set("active", active))
        }
    }

    fun adminPartnerDetail(partnerId: String): AdminPartnerDetailDto {
        val partner = partnerCol.find(eq("_id", partnerId)).firstOrNull()?.toAdminPartnerDto()
            ?: error("Partner not found")
        val all = mapOrders(
            orderCol.find(eq("partnerId", partnerId)).sort(Sorts.descending("createdAt")).toList(),
        ).map { it.toAdminTxn() }
        val cancelled = all.filter { it.status in setOf("CANCELLED", "REJECTED") }
        val accepted = all.filter { it.status !in setOf("CANCELLED", "REJECTED") }
        val delivered = all.filter { it.status in setOf("DELIVERED", "COMPLETED") }
        val earnings = partnerProfile(partnerId).totalEarnings
        return AdminPartnerDetailDto(
            partner = partner,
            acceptedOrders = accepted,
            cancelledOrders = cancelled,
            totalDeliveredOrders = delivered.size,
            totalEarnings = earnings,
        )
    }

    /** Owner-only UPI change; [code] is an OTP sent to the shop owner's registered mobile. */
    fun updateShopUpi(userId: String, rawUpi: String, code: String, sessionId: String?): ShopProfileDto {
        requireShopPermission(userId, ShopPerm.SHOP_PROFILE)
        val shop = shopById(shopUser(userId).shopId)
        val upi = rawUpi.trim()
        require(UPI_ID_REGEX.matches(upi)) { "Enter a valid UPI ID (for example name@bank)." }
        require(shop.ownerPhone.isNotBlank()) { "Add the owner's mobile number in shop profile first." }
        otp.verify(shop.ownerPhone, code, sessionId)
        shopCol.updateOne(eq("_id", shop.id), set("upiId", upi))
        return shopProfile(userId)
    }

    fun shopPaymentInfo(shopId: String): ShopPaymentInfoDto {
        val shop = shopById(shopId)
        return ShopPaymentInfoDto(shopName = shop.name, upiId = shop.directUpi().orEmpty())
    }

    private fun shopById(shopId: String): ShopDoc =
        shopCol.find(eq("_id", shopId)).firstOrNull() ?: error("Shop not found")

    private fun MasterProductDoc.toDto() = MasterProductDto(
        id = id,
        name = name,
        nameHi = nameHi,
        categoryId = categoryId,
        unit = unit,
        barcode = barcode,
        imageUrl = assets.toUrlOrNull(imageUrls.firstOrNull() ?: imageUrl),
        thumbnailUrl = assets.toUrlOrNull(imageUrls.firstOrNull() ?: thumbnailUrl),
        imageUrls = assets.toUrls(normalizeProductImageUrls(imageUrls, imageUrl, thumbnailUrl)),
        brandName = brandName,
        companyName = companyName,
        subcategoryId = subcategoryId,
        salePrice = salePrice,
        cost = cost,
        active = active,
        addedAtEpochMs = addedAt,
        description = description,
        sku = sku,
        stockQty = stockQty,
        lowStockThreshold = lowStockThreshold,
        tags = tags,
        weightKg = weightKg,
        dimensions = dimensions,
        variants = variants.map { it.toDto() },
        translations = translations,
        brandTranslations = brandTranslations,
        companyTranslations = companyTranslations,
        descriptionTranslations = descriptionTranslations,
    )

    private fun ShopDoc.toAdminDto(loginUsername: String = "") = AdminShopDto(
        loginUsername = loginUsername,
        id = id,
        name = name,
        imageUrl = assets.toUrlOrNull(imageUrl),
        rating = rating,
        ratingCount = ratingCount,
        lat = lat,
        lng = lng,
        isOpen = openNow(),
        active = active,
        paymentsEnabled = paymentsEnabled,
        discountPercent = discountPercent,
        upiId = directUpi().orEmpty(),
        cashfreeVendorId = cashfreeVendorId,
        address = address,
        deliveryRadiusKm = deliveryRadiusKm,
        shopType = shopType,
        shopTypes = allShopTypes(),
        joinedAtEpochMs = joinedAt,
        features = ShopFeaturesDto(
            voiceSearch = features.voiceSearch,
            barcodeSearch = features.barcodeSearch,
            reportGeneration = features.reportGeneration,
            onlineOrders = features.onlineOrders,
            inventoryAlerts = features.inventoryAlerts,
            barcodeScanner = features.barcodeScanner,
        ),
        ownerName = ownerName,
        ownerPhone = ownerPhone,
        ownerEmail = ownerEmail,
        city = city,
        state = state,
        zip = zip,
        country = country,
        registrationNumber = registrationNumber,
        taxId = taxId,
        operatingHours = operatingHours.map { ShopHoursDayDto(it.day, it.start, it.end, it.closed) },
        deliveryUntil = deliveryUntil,
        homeDeliveryEnabled = homeDeliveryEnabled,
        minOrderValueInr = minOrderValueInr,
        freeDeliveryEnabled = freeDeliveryEnabled,
        freeDeliveryAboveInr = freeDeliveryAboveInr,
        selfCollectEnabled = selfCollectEnabled,
        payAtCollectEnabled = payAtCollectEnabled,
        udhaarReminder = UdhaarReminderDto(
            enabled = udhaarAutoRemind,
            everyDays = udhaarRemindEveryDays,
            minDueInr = udhaarRemindMinInr,
            sms = udhaarRemindSms,
            whatsapp = udhaarRemindWhatsapp,
        ),
    )

    private fun AdminShopDto.toLegacyShopDto() = ShopDto(
        id = id,
        name = name,
        imageUrl = imageUrl,
        rating = rating,
        ratingCount = ratingCount,
        distanceKm = 0.0,
        isOpen = isOpen,
        lat = lat,
        lng = lng,
        offerCount = 0,
        discountPercent = discountPercent,
        upiId = upiId,
        deliveryRadiusKm = deliveryRadiusKm,
        shopType = shopType,
        shopTypes = shopTypes,
        active = active,
        paymentsEnabled = paymentsEnabled,
        address = address,
    )

    private fun CustomerDoc.toAdminUserDto() = AdminUserDto(
        id = id,
        name = name.ifBlank { phone },
        phone = phone,
        address = address,
        imageUrl = assets.toUrlOrNull(imageUrl),
        active = active,
        joinedAtEpochMs = joinedAt,
    )

    private fun PartnerDoc.toAdminPartnerDto() = AdminPartnerDto(
        cashfreeVendorId = cashfreeVendorId,
        id = id,
        name = name,
        phone = phone,
        email = email,
        address = address,
        idImageUrl = assets.toUrl(idPhoto.ifBlank { platePhoto }),
        vehicleImageUrl = assets.toUrl(vehiclePhoto),
        profileImageUrl = assets.toUrl(profilePhoto),
        vehicleNumber = vehicleReg,
        vehicleName = vehicleName,
        vehicleBrand = vehicleBrand,
        vehicleColor = vehicleColor,
        vehicleType = vehicleType,
        active = active,
        verified = verified,
        joinedAtEpochMs = joinedAt,
    )

    private fun OrderDto.toAdminTxn(): AdminTxnDto {
        val offers = quote?.discount ?: 0.0
        val charges = (quote?.platformFee ?: 0.0) + (quote?.deliveryCharge ?: 0.0)
        val total = quote?.payable ?: items.sumOf { it.quantity * it.unitPrice }
        val paid = if (!paymentId.isNullOrBlank() && status !in setOf("CANCELLED", "REJECTED")) total else 0.0
        val summary = items.joinToString(", ") { "${it.quantity.toInt()}x ${it.productName}" }
        return AdminTxnDto(
            orderId = id,
            transactionNo = paymentId ?: razorpayTxnFallback(),
            createdAtEpochMs = createdAtEpochMs,
            status = status,
            itemsSummary = summary.ifBlank { "—" },
            customerName = customerName.orEmpty(),
            customerPhone = customerPhone.orEmpty(),
            customerAddress = deliveryAddress.orEmpty(),
            customerId = customerId,
            shopId = shopId,
            shopName = shopName.orEmpty(),
            offers = offers,
            charges = charges,
            total = total,
            paid = paid,
            paymentMethod = paymentMethod,
            refundId = refundId,
            partnerId = partnerId,
            partnerName = partnerName,
            items = items,
            deliveryDurationMin = deliveryDurationMin,
            partnerVehicleReg = partnerVehicleReg,
            createdByName = createdByName,
            createdByRole = createdByRole,
        )
    }

    private fun OrderDto.razorpayTxnFallback(): String = "TXN-${id.takeLast(8).uppercase()}"

    @Suppress("UNUSED_PARAMETER")
    private suspend fun broadcastOffer(offer: DeliveryOfferDoc, shop: ShopDoc, dropAddress: String) {
        val partners = partnerCol.find(and(eq("verified", true), eq("online", true)))
            .projection(partnerLiteProjection)
            .toList()
        val nearby = partners.filter { partner ->
            partner.hasGpsFix() && toOfferDto(offer, partner, shop).shopDistanceKm <= platform().partnerRingKm
        }
        var payout = offer.payout
        nearby.forEach { partner ->
            val dto = toOfferDto(offer, partner, shop).copy(dropAddress = dropAddress.ifBlank { offer.dropAddress })
            if (payout <= 0) payout = dto.payoutInr
            sockets[partner.id]?.let { session ->
                runCatching { session.send(Frame.Text(json.encodeToString(dto))) }
            }
        }
        push.deliveryOffer(
            partnerIds = nearby.map { it.id },
            offerId = offer.id,
            orderId = offer.orderId,
            shopName = shop.name,
            payoutInr = payout,
        )
    }

    private fun dummyPartner() = PartnerDoc(
        id = "none",
        phone = "",
        name = "",
        email = "",
        address = "",
        vehicleReg = "",
        platePhoto = "",
        vehiclePhoto = "",
        lat = DEFAULT_MAP_LAT,
        lng = DEFAULT_MAP_LNG,
        verified = true,
    )

    private fun toOfferDto(
        offer: DeliveryOfferDoc,
        partner: PartnerDoc,
        shop: ShopDoc = shopById(offer.shopId),
        order: OrderDoc? = orderCol.find(eq("_id", offer.orderId)).firstOrNull(),
    ): DeliveryOfferDto {
        val plat = partner.lat ?: DEFAULT_MAP_LAT
        val plng = partner.lng ?: DEFAULT_MAP_LNG
        // Always partner→shop; never reuse stored shop→customer as serving-area distance.
        val shopDist = haversine(plat, plng, shop.lat, shop.lng)
        val dropDist = when {
            offer.dropDistanceKm > 0 -> offer.dropDistanceKm
            order?.customerLat != null && order.customerLng != null ->
                haversine(shop.lat, shop.lng, order.customerLat, order.customerLng)
            else -> shopDist
        }
        val totalKm = shopDist + dropDist
        val payout = kotlin.math.round(if (offer.payout > 0) offer.payout else platform().partnerDeliveryFee(dropDist))
        val etaMin = ((shopDist / 20.0) * 60).toInt().coerceAtLeast(3)
        return DeliveryOfferDto(
            id = offer.id,
            orderId = offer.orderId,
            shopId = offer.shopId,
            shopName = shop.name,
            shopImageUrl = assets.toUrlOrNull(shop.imageUrl),
            shopAddress = shop.address,
            shopDistanceKm = shopDist,
            dropAddress = offer.dropAddress,
            dropDistanceKm = dropDist,
            totalDistanceKm = totalKm,
            payoutInr = payout,
            expiresAtEpochMs = offer.expiresAt,
            status = offer.status,
            acceptedByPartnerId = offer.acceptedBy,
            shopLat = shop.lat,
            shopLng = shop.lng,
            shopRating = shop.rating,
            customerName = order?.customerName,
            estimatedMinutes = etaMin,
        )
    }

    /** Shop devices get switched-off variants too so they survive the next sync push; customers do not. */
    private fun ProductDoc.toDto(includeInactiveVariants: Boolean = false) = ProductDto(
        id, shopId, name, nameHi, category, unit, barcode, sellingPrice, costPrice, stockQty, lowStockThreshold, voiceAlias,
        imageUrls = assets.toUrls(imageUrls.filter { assets.isValidRef(it) }.take(4)),
        variants = variants.filter { includeInactiveVariants || it.active }.map { it.toDto() },
        brandName = brandName,
        masterProductId = masterProductId,
        active = if (deletedAt != null) activeBeforeDelete ?: true else active,
        categoryId = categoryId,
        subCategoryId = subCategoryId,
        translations = translations,
        brandTranslations = brandTranslations,
        deletedAt = deletedAt,
        maxPerOrder = maxPerOrder,
        mfgDate = mfgDate,
        expiryDate = expiryDate,
    )

    private fun ProductDto.toDoc() = ProductDoc(
        id, shopId, name, nameHi, category, unit, barcode, sellingPrice, costPrice, stockQty, lowStockThreshold, voiceAlias,
        imageUrls = assets.toKeys(imageUrls.filter { assets.isValidRef(it) }).distinct().take(4),
        variants = variants.toVariantDocs(),
        brandName = brandName.trim(),
        masterProductId = masterProductId?.takeIf { it.isNotBlank() },
        active = active && deletedAt == null,
        categoryId = categoryId?.takeIf { it.isNotBlank() },
        subCategoryId = subCategoryId?.takeIf { it.isNotBlank() },
        translations = cleanTranslations(translations, nameHi),
        deletedAt = deletedAt,
        activeBeforeDelete = active.takeIf { deletedAt != null },
        maxPerOrder = maxPerOrder.coerceAtLeast(0.0),
        mfgDate = mfgDate,
        expiryDate = expiryDate,
    )

    private fun ProductVariantDoc.toDto() = ProductVariantDto(
        name = name,
        sku = sku,
        price = price,
        id = id,
        sellMode = sellMode,
        attributes = attributes,
        mrp = mrp,
        baseUnit = baseUnit,
        minQty = minQty,
        maxQty = maxQty,
        stepQty = stepQty,
        quickPicks = quickPicks,
        bundleCount = bundleCount,
        imageUrls = assets.toUrls(imageUrls.filter { assets.isValidRef(it) }),
        stockQty = stockQty,
        barcode = barcode,
        active = active,
        packSize = packSize,
        packUnit = packUnit,
        baseVariantId = baseVariantId,
    )

    /** Assigns stable ids to new variants and validates loose/bundle settings. */
    private fun List<ProductVariantDto>.toVariantDocs(): List<ProductVariantDoc> = mapNotNull { v ->
        val label = v.name.trim()
        if (label.isBlank()) return@mapNotNull null
        val mode = v.sellMode.uppercase().takeIf { it in VARIANT_SELL_MODES } ?: VARIANT_PACK
        val loose = mode == VARIANT_LOOSE
        ProductVariantDoc(
            name = label,
            sku = v.sku.trim(),
            price = v.price.coerceAtLeast(0.0),
            id = v.id.trim().ifBlank { "v_${UUID.randomUUID().toString().take(8)}" },
            sellMode = mode,
            attributes = v.attributes.mapKeys { it.key.trim() }.mapValues { it.value.trim() }
                .filter { it.key.isNotBlank() && it.value.isNotBlank() },
            mrp = v.mrp.coerceAtLeast(0.0),
            baseUnit = if (loose) v.baseUnit.ifBlank { "KG" } else v.baseUnit,
            minQty = if (loose) v.minQty.takeIf { it > 0 } ?: DEFAULT_LOOSE_STEP else 0.0,
            maxQty = if (loose) v.maxQty.coerceAtLeast(0.0) else 0.0,
            stepQty = if (loose) v.stepQty.takeIf { it > 0 } ?: DEFAULT_LOOSE_STEP else 0.0,
            quickPicks = if (loose) v.quickPicks.filter { it > 0 }.distinct().sorted() else emptyList(),
            bundleCount = if (mode == VARIANT_BUNDLE) v.bundleCount.coerceAtLeast(2) else 0,
            imageUrls = assets.toKeys(v.imageUrls.filter { assets.isValidRef(it) }).distinct().take(4),
            stockQty = v.stockQty.coerceAtLeast(0.0),
            barcode = v.barcode?.trim()?.ifBlank { null },
            active = v.active,
            packSize = if (loose) 0.0 else v.packSize.coerceAtLeast(0.0),
            packUnit = if (loose || v.packSize <= 0.0) "" else v.packUnit.trim().uppercase(),
            baseVariantId = if (mode == VARIANT_BUNDLE) v.baseVariantId.trim() else "",
        )
    }

    /** Keys for storage; call sites resolve to URLs when building DTOs. */
    private fun ProductDoc?.imageKeys(): List<String> =
        this?.let { it.imageUrls + it.variants.flatMap { variant -> variant.imageUrls } }.orEmpty()

    private fun MasterProductDoc?.imageKeys(): List<String> =
        this?.let {
            listOfNotNull(it.imageUrl, it.thumbnailUrl) + it.imageUrls + it.variants.flatMap { variant -> variant.imageUrls }
        }.orEmpty()

    private fun normalizeProductImageUrls(
        imageUrls: List<String>,
        imageUrl: String?,
        thumbnailUrl: String?,
    ): List<String> {
        val merged = (imageUrls + listOfNotNull(imageUrl, thumbnailUrl))
            .filter { assets.isValidRef(it) }
            .map { assets.toKey(it) }
            .distinct()
        return merged.take(4)
    }

    private fun refundAmountPaise(row: OrderDoc): Long {
        val quote = row.quote
        val items = if (quote != null) {
            (quote.itemsSubtotal - quote.discount).coerceAtLeast(0.0)
        } else {
            row.items.sumOf { it.quantity * it.unitPrice }
        }
        val delivery = quote?.deliveryCharge ?: 0.0
        return ((items + delivery) * 100.0).toLong().coerceAtLeast(0L)
    }

    private fun mapOrders(rows: List<OrderDoc>): List<OrderDto> {
        if (rows.isEmpty()) return emptyList()
        val shops = shopCol.find(`in`("_id", rows.map { it.shopId }.distinct())).toList().associateBy { it.id }
        val partnerIds = rows.mapNotNull { it.partnerId }.distinct()
        val partners = if (partnerIds.isEmpty()) {
            emptyMap()
        } else {
            partnerCol.find(`in`("_id", partnerIds)).projection(partnerLiteProjection).toList().associateBy { it.id }
        }
        return rows.map { row -> row.toDto(shops[row.shopId], row.partnerId?.let(partners::get)) }
    }

    private fun partnerLite(id: String): PartnerDoc? =
        partnerCol.find(eq("_id", id)).projection(partnerLiteProjection).firstOrNull()

    private fun OrderDoc.toDto(
        shop: ShopDoc? = null,
        partner: PartnerDoc? = null,
    ): OrderDto {
        val shopRow = shop ?: shopCol.find(eq("_id", shopId)).firstOrNull()
        val partnerRow = partner ?: partnerId?.let { partnerLite(it) }
        return OrderDto(
            id = id,
            shopId = shopId,
            shopName = shopRow?.name,
            createdAtEpochMs = createdAt,
            status = status,
            customerName = customerName,
            customerId = customerId,
            channel = channel,
            deliveryAddress = deliveryAddress,
            dropoffInstructions = dropoffInstructions,
            deliveryOtp = deliveryOtp,
            pickupPhotoUrls = assets.toUrls(pickupPhotos),
            selfPickup = selfPickup,
            readyForPickup = readyForPickup,
            partnerId = partnerId,
            partnerName = partnerRow?.name ?: ownPartnerName,
            partnerPhone = partnerRow?.phone ?: ownPartnerPhone,
            partnerVehicleReg = partnerRow?.vehicleReg ?: ownPartnerVehicle,
            paymentId = paymentId,
            paymentMethod = paymentMethod,
            customerPhone = customerPhone,
            shopAddress = shopRow?.address?.takeIf { it.isNotBlank() } ?: shopRow?.name,
            shopLat = shopRow?.lat,
            shopLng = shopRow?.lng,
            customerLat = customerLat,
            customerLng = customerLng,
            deliveryMode = deliveryMode,
            totalDistanceKm = totalDistanceKm,
            deliveryDurationMin = deliveryDurationMin,
            partnerPayoutInr = partnerPayoutInr,
            partnerProgress = partnerProgress,
            items = items,
            quote = quote,
            ratingStars = ratingStars,
            ratingComment = ratingComment,
            cancelReason = cancelReason,
            refundId = refundId,
            packedProductIds = packedProductIds,
            discount = discount,
            paymentIntentId = paymentIntentId,
            paymentUtr = paymentUtr,
            gatewayOrderId = gatewayOrderId,
            paidNow = paidNow,
            paidNowMethod = paidNowMethod,
            createdById = createdById,
            createdByName = createdByName,
            createdByRole = createdByRole,
            adjustmentAmount = adjustmentAmount,
            adjustmentMethod = adjustmentMethod,
            adjustedByName = adjustedByName,
        )
    }

    private fun haversine(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val earth = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return 2 * earth * asin(min(1.0, sqrt(a)))
    }

    private fun startOfToday(): Long {
        val now = java.time.LocalDate.now()
        return now.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private data class DropPoint(val lat: Double, val lng: Double, val formatted: String)

    private fun resolveDrop(customer: CustomerDto, request: PlaceOrderRequest): DropPoint {
        val chosen = request.addressId?.let { id -> customer.addresses.firstOrNull { it.id == id } }
            ?: customer.addresses.firstOrNull { it.isDefault }
            ?: customer.addresses.firstOrNull()
        val lat = chosen?.lat ?: request.userLat ?: customer.lat ?: DEFAULT_MAP_LAT
        val lng = chosen?.lng ?: request.userLng ?: customer.lng ?: DEFAULT_MAP_LNG
        val formatted = listOfNotNull(
            chosen?.line ?: customer.address.takeIf { it.isNotBlank() },
            (chosen?.locality ?: customer.locality).takeIf { it.isNotBlank() },
        ).joinToString(", ").ifBlank { customer.address }
        return DropPoint(lat, lng, formatted)
    }

    private fun upsertDefaultAddress(
        existing: List<CustomerAddressDoc>,
        line: String,
        locality: String,
        lat: Double?,
        lng: Double?,
    ): List<CustomerAddressDoc> {
        if (line.isBlank() || lat == null || lng == null) return existing
        val currentDefault = existing.firstOrNull { it.isDefault }
        val updated = if (currentDefault != null) {
            existing.map {
                if (it.id == currentDefault.id) it.copy(line = line, locality = locality, lat = lat, lng = lng)
                else it
            }
        } else {
            existing.map { it.copy(isDefault = false) } + CustomerAddressDoc(
                id = security.randomId("addr"),
                line = line,
                locality = locality,
                lat = lat,
                lng = lng,
                isDefault = true,
            )
        }
        return updated
    }

    private fun CustomerDoc.toCustomerDto() = CustomerDto(
        id = id,
        phone = phone,
        name = name,
        address = address,
        locality = locality,
        lat = lat,
        lng = lng,
        addresses = addresses.map {
            SavedAddressDto(it.id, it.line, it.locality, it.lat, it.lng, it.isDefault)
        },
        imageUrl = assets.toUrlOrNull(imageUrl),
        deletionScheduledAt = deletionScheduledAt,
    )
}

private data class PosPhoneTicket(
    val phone: String,
    val adminId: String?,
    val shopUserId: String?,
    val expiresAt: Long,
)
