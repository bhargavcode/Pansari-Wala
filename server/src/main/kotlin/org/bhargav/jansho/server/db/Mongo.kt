package org.bhargav.jansho.server.db

import com.mongodb.ConnectionString
import com.mongodb.MongoClientSettings
import java.util.concurrent.TimeUnit
import com.mongodb.client.model.Filters.and
import com.mongodb.client.model.Filters.eq
import com.mongodb.client.model.Filters.exists
import com.mongodb.client.model.Filters.ne
import com.mongodb.client.model.Filters.or
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import com.mongodb.client.model.ReplaceOptions
import com.mongodb.client.model.Updates.set
import com.mongodb.kotlin.client.MongoClient
import com.mongodb.kotlin.client.MongoDatabase
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.bhargav.jansho.server.ServerConfig
import org.bhargav.jansho.server.dto.OrderItemDto
import org.bhargav.jansho.server.dto.PlaceOrderRequest
import org.bhargav.jansho.server.dto.QuoteDto
import org.bhargav.jansho.server.security.Security
import org.bson.codecs.configuration.CodecRegistries.fromProviders
import org.bson.codecs.configuration.CodecRegistries.fromRegistries
import org.bson.codecs.kotlinx.KotlinSerializerCodecProvider

class MongoApp(val client: MongoClient, val db: MongoDatabase)

@Serializable
data class DeviceLanguageDoc(
    @SerialName("_id") val deviceId: String,
    val language: String,
    val updatedAt: Long = 0L,
)

@Serializable
data class ShopFeaturesDoc(
    val voiceSearch: Boolean = true,
    val barcodeSearch: Boolean = true,
    val reportGeneration: Boolean = true,
    val onlineOrders: Boolean = true,
    val inventoryAlerts: Boolean = true,
    /** Camera barcode scanner on POS create order; premium, off until master/subscription enables it. */
    val barcodeScanner: Boolean = false,
)

@Serializable
data class SubscriptionPlanDoc(
    @SerialName("_id") val id: String,
    val name: String,
    val description: String = "",
    val features: List<String> = emptyList(),
    val monthlyPriceInr: Double = 0.0,
    val yearlyPriceInr: Double = 0.0,
    val active: Boolean = true,
    val sortOrder: Int = 0,
    val updatedAt: Long = 0L,
)

/** One row per shop (`_id = shopId`): which billing model master assigned and its current period. */
@Serializable
data class ShopBillingDoc(
    @SerialName("_id") val shopId: String,
    /** NONE, MONTHLY, YEARLY, COMMISSION or FREE. */
    val model: String = "NONE",
    val planId: String? = null,
    val commissionPercent: Double = 0.0,
    val startedAt: Long? = null,
    val expiresAt: Long? = null,
    /** FREE model only; null = free forever. */
    val freeUntil: Long? = null,
    val note: String = "",
    val updatedAt: Long = 0L,
)

@Serializable
data class SubscriptionTxnDoc(
    @SerialName("_id") val id: String,
    val shopId: String,
    /** PURCHASE, RENEWAL, FREE_GRANT, MODEL_CHANGE. */
    val type: String,
    val planId: String? = null,
    val planName: String = "",
    val period: String = "",
    val amountInr: Double = 0.0,
    val paymentId: String? = null,
    val razorpayOrderId: String? = null,
    val status: String = "SUCCESS",
    val periodStart: Long? = null,
    val periodEnd: Long? = null,
    val note: String = "",
    val by: String = "",
    val createdAt: Long,
)

/** Single-row (`_id = "global"`) subscription defaults edited from Master. */
@Serializable
data class BillingSettingsDoc(
    @SerialName("_id") val id: String = "global",
    val defaultCommissionPercent: Double = 1.5,
    val expiryWarningDays: Int = 7,
    val updatedAt: Long = 0L,
)

@Serializable
data class ShopHoursDayDoc(
    val day: String,
    val start: String = "09:00",
    val end: String = "21:00",
    val closed: Boolean = false,
)

/** Short https link (`/pay/{id}`) that opens [upiUri]; shared with borrowers over WhatsApp / SMS. */
@Serializable
data class PayLinkDoc(
    @SerialName("_id") val id: String,
    val shopId: String,
    val phone: String,
    val upiUri: String,
    val amount: Double,
    val payeeName: String,
    val createdAt: Long,
    val expiresAt: Long,
)

@Serializable
data class ShopDoc(
    @SerialName("_id") val id: String,
    val name: String,
    val imageUrl: String? = null,
    val rating: Double,
    val ratingCount: Int,
    val lat: Double,
    val lng: Double,
    val isOpen: Boolean,
    val active: Boolean,
    val paymentsEnabled: Boolean,
    val discountPercent: Double,
    val upiId: String = "",
    /** Cashfree Easy Split vendor id (created + KYC'd in the Cashfree dashboard); blank → settled manually. */
    val cashfreeVendorId: String = "",
    val address: String = "",
    val deliveryRadiusKm: Double = 20.0,
    val shopType: String = "GENERAL_STORE",
    /** All types incl. [shopType] as the first; empty on legacy docs (use [allShopTypes]). */
    val shopTypes: List<String> = emptyList(),
    val joinedAt: Long = 0L,
    val features: ShopFeaturesDoc = ShopFeaturesDoc(),
    val ownerName: String = "",
    val ownerPhone: String = "",
    val ownerEmail: String = "",
    val city: String = "",
    val state: String = "",
    val zip: String = "",
    val country: String = "India",
    val registrationNumber: String = "",
    val taxId: String = "",
    val operatingHours: List<ShopHoursDayDoc> = emptyList(),
    /** Daily delivery cutoff "HH:mm" in shop time; blank = delivers all day. After it, orders are pickup-only. */
    val deliveryUntil: String = "",
    /** False = the shop never delivers; customers can only order for pickup. */
    val homeDeliveryEnabled: Boolean = true,
    /** Customers may choose to collect at the shop even while it delivers. */
    val selfCollectEnabled: Boolean = true,
    /** Self-collection orders may be paid at the counter instead of online. */
    val payAtCollectEnabled: Boolean = false,
    /** Automatic udhaar reminders; see [CreditService.sendAutoReminders]. */
    val udhaarAutoRemind: Boolean = false,
    val udhaarRemindEveryDays: Int = 7,
    /** Borrowers owing less than this (₹) are not reminded. */
    val udhaarRemindMinInr: Double = 100.0,
    /** Paid channels; used only once an SMS / WhatsApp provider is configured. */
    val udhaarRemindSms: Boolean = false,
    val udhaarRemindWhatsapp: Boolean = false,
    /** Set while the shop admin's account closure is pending; the sweep deactivates the shop after it. */
    val deletionScheduledAt: Long? = null,
    /** Customer catalog category order: PRIORITY (shop-set numbers, then name) or NAME. */
    val categorySort: String = "PRIORITY",
    val categoryPriorities: List<CategoryPriorityDoc> = emptyList(),
    /** Online orders below this subtotal (₹) cannot be placed; 0 = no minimum. */
    val minOrderValueInr: Double = DEFAULT_SHOP_MIN_ORDER_INR,
    /** When on, delivery is free for orders whose subtotal after discount reaches [freeDeliveryAboveInr]. */
    val freeDeliveryEnabled: Boolean = false,
    val freeDeliveryAboveInr: Double = DEFAULT_SHOP_FREE_DELIVERY_ABOVE_INR,
) {
    fun allShopTypes(): List<String> = (listOf(shopType) + shopTypes).filter { it.isNotBlank() }.distinct()
}

const val DEFAULT_SHOP_MIN_ORDER_INR = 200.0
const val DEFAULT_SHOP_FREE_DELIVERY_ABOVE_INR = 500.0

/** Lower [priority] shows first; categories without one follow, sorted by name. */
@Serializable
data class CategoryPriorityDoc(val categoryId: String, val priority: Int)

@Serializable
data class ShopUserDoc(
    @SerialName("_id") val id: String,
    val shopId: String,
    val username: String,
    val passwordHash: String,
    val displayName: String,
    /** SHOP = shop admin (full access); EXECUTIVE = staff limited to [permissions]. */
    val role: String,
    val permissions: List<String> = emptyList(),
    val active: Boolean = true,
    val createdAt: Long = 0L,
    /** Shop-defined role name for custom permission sets (e.g. "Delivery boy"); blank = preset role. */
    val roleTitle: String = "",
)

/** One row per (shop, visitor, day); unique-visitor counts are distinct [visitorId]s in a range. */
@Serializable
data class ShopVisitDoc(
    @SerialName("_id") val id: String,
    val shopId: String,
    val visitorId: String,
    val day: Long,
    val lastAt: Long,
)

@Serializable
data class CustomerDoc(
    @SerialName("_id") val id: String,
    val phone: String,
    val name: String,
    val address: String,
    val locality: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val addresses: List<CustomerAddressDoc> = emptyList(),
    val imageUrl: String? = null,
    val active: Boolean = true,
    val joinedAt: Long = 0L,
    /** Set while a self-service account deletion is pending; the purge sweep erases the account after it. */
    val deletionScheduledAt: Long? = null,
)

@Serializable
data class CustomerAddressDoc(
    val id: String,
    val line: String,
    val locality: String = "",
    val lat: Double,
    val lng: Double,
    val isDefault: Boolean = false,
)

@Serializable
data class PartnerDoc(
    @SerialName("_id") val id: String,
    val phone: String,
    val name: String,
    val email: String,
    val address: String,
    val vehicleReg: String,
    /** Cashfree Easy Split vendor id for delivery-fee payouts; blank → paid manually. */
    val cashfreeVendorId: String = "",
    val platePhoto: String = "",
    val vehiclePhoto: String = "",
    val profilePhoto: String = "",
    val dlPhoto: String = "",
    val idPhoto: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val verified: Boolean = false,
    val online: Boolean = false,
    val joinedAt: Long = System.currentTimeMillis(),
    val vehicleName: String = "",
    val vehicleBrand: String = "",
    val vehicleColor: String = "",
    val vehicleType: String = "SCOOTY",
    val active: Boolean = true,
    /** Set while the partner's account closure is pending; the sweep deactivates the partner after it. */
    val deletionScheduledAt: Long? = null,
    /** Set once the partner closed their account; login is refused from then on. */
    val closedAt: Long? = null,
)

@Serializable
data class CategoryDoc(
    @SerialName("_id") val id: String,
    val name: String,
    val parentId: String? = null,
    /** [name] per language code (hi, kn, pa, mr, bn). */
    val translations: Map<String, String> = emptyMap(),
    /** Shop types this root category belongs to; empty = every shop type. Subcategories inherit the parent's. */
    val shopTypeIds: List<String> = emptyList(),
)

/**
 * One sellable option of a product. [sellMode]: PACK (fixed pack, integer count), LOOSE (sold by
 * [baseUnit] amount, [price] is per base unit), BUNDLE ([bundleCount] packs sold together).
 * [name] is the customer-facing label ("1 kg", "Red / M", "Loose").
 */
@Serializable
data class ProductVariantDoc(
    val name: String,
    val sku: String = "",
    val price: Double = 0.0,
    val id: String = "",
    val sellMode: String = "PACK",
    val attributes: Map<String, String> = emptyMap(),
    val mrp: Double = 0.0,
    val baseUnit: String = "",
    val minQty: Double = 0.0,
    val maxQty: Double = 0.0,
    val stepQty: Double = 0.0,
    val quickPicks: List<Double> = emptyList(),
    val bundleCount: Int = 0,
    val imageUrls: List<String> = emptyList(),
    val stockQty: Double = 0.0,
    val barcode: String? = null,
    val active: Boolean = true,
    /** Net content of one PACK/BUNDLE unit (e.g. 100 + "GRAM"); informational, not a sell quantity. */
    val packSize: Double = 0.0,
    val packUnit: String = "",
    /** For BUNDLE: the PACK variant whose stock drops by [bundleCount] per bundle sold. */
    val baseVariantId: String = "",
)

@Serializable
data class MasterProductDoc(
    @SerialName("_id") val id: String,
    val name: String,
    val nameHi: String,
    val categoryId: String,
    val unit: String,
    val barcode: String? = null,
    val imageUrl: String? = null,
    val thumbnailUrl: String? = null,
    val imageUrls: List<String> = emptyList(),
    val brandName: String = "",
    val companyName: String = "",
    val subcategoryId: String? = null,
    val salePrice: Double = 0.0,
    val cost: Double = 0.0,
    val active: Boolean = true,
    val addedAt: Long = 0L,
    val description: String = "",
    val sku: String = "",
    val stockQty: Double = 0.0,
    val lowStockThreshold: Double = 0.0,
    val tags: String = "",
    val weightKg: Double = 0.0,
    val dimensions: String = "",
    val variants: List<ProductVariantDoc> = emptyList(),
    /** Product name per language code (hi, kn, pa, mr, bn); English stays in [name]. */
    val translations: Map<String, String> = emptyMap(),
    /** Same per-language maps for [brandName], [companyName] and [description]. */
    val brandTranslations: Map<String, String> = emptyMap(),
    val companyTranslations: Map<String, String> = emptyMap(),
    val descriptionTranslations: Map<String, String> = emptyMap(),
)

@Serializable
data class ShopTypeDoc(
    @SerialName("_id") val id: String,
    val name: String,
    val active: Boolean = true,
    /** [name] per language code (hi, kn, pa, mr, bn). */
    val translations: Map<String, String> = emptyMap(),
)

@Serializable
data class ProductDoc(
    @SerialName("_id") val id: String,
    val shopId: String,
    val name: String,
    val nameHi: String,
    val category: String,
    val unit: String,
    val barcode: String? = null,
    val sellingPrice: Double,
    val costPrice: Double,
    val stockQty: Double,
    val lowStockThreshold: Double,
    val voiceAlias: String? = null,
    val imageUrls: List<String> = emptyList(),
    val variants: List<ProductVariantDoc> = emptyList(),
    val brandName: String = "",
    val masterProductId: String? = null,
    val active: Boolean = true,
    val categoryId: String? = null,
    val subCategoryId: String? = null,
    /** Product name per language code (hi, kn, pa, mr, bn); English stays in [name]. */
    val translations: Map<String, String> = emptyMap(),
    /** [brandName] per language code. */
    val brandTranslations: Map<String, String> = emptyMap(),
    /** Set when the shop moved the product to its bin; [active] is then forced false so customers never see it. */
    val deletedAt: Long? = null,
    /** The shop's own active flag while binned, restored on recover. */
    val activeBeforeDelete: Boolean? = null,
    /** Most a customer may order in one order (pieces / kg / l in [unit]); 0 = no limit. */
    val maxPerOrder: Double = 0.0,
    val mfgDate: Long? = null,
    val expiryDate: Long? = null,
)

/** One row per product price change; [price] is the customer-facing starting price at [at]. */
@Serializable
data class PriceHistoryDoc(
    @SerialName("_id") val id: String,
    val shopId: String,
    val productId: String,
    val price: Double,
    val at: Long,
)

@Serializable
data class OfferDoc(
    @SerialName("_id") val id: String,
    val shopId: String,
    val title: String,
    val description: String,
    val discountPercent: Double,
    /** BILL = applies to the order subtotal; PRODUCT = applies to [productIds] lines. */
    val scope: String = "BILL",
    /** PERCENT or FLAT (INR). */
    val discountType: String = "PERCENT",
    val value: Double = discountPercent,
    val productIds: List<String> = emptyList(),
    val minBillAmount: Double = 0.0,
    val active: Boolean = true,
    val startsAt: Long? = null,
    val endsAt: Long? = null,
    val createdAt: Long = 0L,
)

/** A delivery partner's rating of the customer for one delivered order; [id] is the order id. */
@Serializable
data class CustomerRatingDoc(
    @SerialName("_id") val id: String,
    val customerId: String,
    val shopId: String,
    val partnerId: String,
    val partnerName: String = "",
    val stars: Int,
    val comment: String? = null,
    val createdAt: Long,
)

/** A delivery rider on a shop's own roster; [partnerId] set when the phone matches a partner-app account. */
@Serializable
data class ShopPartnerDoc(
    @SerialName("_id") val id: String,
    val shopId: String,
    val name: String,
    val phone: String,
    val vehicleReg: String = "",
    val partnerId: String? = null,
    val createdAt: Long = 0L,
    /** Fixed amount the shop pays this rider per delivered (or accepted-return) order. */
    val payoutPerDeliveryInr: Double = 0.0,
    val address: String = "",
    val profilePhoto: String = "",
    val dlPhoto: String = "",
    val vehiclePhoto: String = "",
    val addressProofPhoto: String = "",
)

/** Cash/UPI the shop paid to one of its own riders, settled against their per-delivery earnings. */
@Serializable
data class ShopPartnerPayoutDoc(
    @SerialName("_id") val id: String,
    val shopId: String,
    val shopPartnerId: String,
    val amountInr: Double,
    val note: String = "",
    val createdAt: Long,
)

@Serializable
data class OrderDoc(
    @SerialName("_id") val id: String,
    val shopId: String,
    val customerId: String? = null,
    val partnerId: String? = null,
    val status: String,
    val channel: String,
    val customerName: String? = null,
    val customerPhone: String? = null,
    val customerLat: Double? = null,
    val customerLng: Double? = null,
    val deliveryAddress: String? = null,
    val dropoffInstructions: String? = null,
    val deliveryOtp: String? = null,
    val pickupPhotos: List<String> = emptyList(),
    val selfPickup: Boolean = false,
    /** Shop packed a self-collection order and told the customer to come with the OTP. */
    val readyForPickup: Boolean = false,
    val paymentId: String? = null,
    val paymentMethod: String = "ONLINE",
    val razorpayOrderId: String? = null,
    val shopUpi: String? = null,
    /** UPI transaction ref (UTR) the customer reported for a DIRECT_UPI payment. */
    val paymentUtr: String? = null,
    /** Payment transaction this order was created from (see [PaymentIntentDoc]). */
    val paymentIntentId: String? = null,
    /** Cashfree order id of the paid attempt; used for refunds and Easy Split. */
    val gatewayOrderId: String? = null,
    val createdAt: Long,
    val items: List<OrderItemDto> = emptyList(),
    val quote: QuoteDto? = null,
    val ratingStars: Int? = null,
    val ratingComment: String? = null,
    val ratingReply: String? = null,
    val ratingReplyAt: Long? = null,
    val cancelReason: String? = null,
    val refundId: String? = null,
    val totalDistanceKm: Double? = null,
    val deliveryDurationMin: Int? = null,
    val partnerPayoutInr: Double? = null,
    /** Set when the shop accepted a partner's return (customer unreachable); the partner still earns the trip. */
    val returnAcceptedAt: Long? = null,
    val partnerProgress: String = "",
    val packedProductIds: List<String> = emptyList(),
    /** PARTNER (platform delivery partner), SHOP_PARTNER (shop's own rider) or SELF (shop delivers itself). */
    val deliveryMode: String = "PARTNER",
    /** Shop's own rider who is not on the partner app (shop completes with the delivery OTP). */
    val ownPartnerName: String? = null,
    val ownPartnerPhone: String? = null,
    val ownPartnerVehicle: String? = null,
    /** [ShopPartnerDoc] id and the per-delivery amount the shop owes that rider for this order. */
    val ownPartnerId: String? = null,
    val ownPartnerPayoutInr: Double = 0.0,
    /** POS bill discount in INR. */
    val discount: Double = 0.0,
    /** UDHAAR bills: amount paid at the counter (CASH/UPI); only the rest is credit. */
    val paidNow: Double = 0.0,
    val paidNowMethod: String? = null,
    /** Staff login that recorded the bill (POS) — kept for staff filters and reports. */
    val createdById: String? = null,
    val createdByName: String? = null,
    val createdByRole: String? = null,
    val adjustmentAmount: Double = 0.0,
    val adjustmentMethod: String? = null,
    val adjustedByName: String? = null,
    /** Server write time for POS bills; cursor for device pull sync. */
    val syncedAt: Long = 0L,
)

/** One try at paying a [PaymentIntentDoc]; retries append a new attempt under the same intent id. */
@Serializable
data class PaymentAttemptDoc(
    val no: Int,
    /** CASHFREE or UPI_DIRECT. */
    val method: String,
    /** Cashfree order id (`<intentId>_<no>`); null for UPI_DIRECT. */
    val gatewayOrderId: String? = null,
    val upiPayUri: String? = null,
    val startedAt: Long,
    val expiresAt: Long,
    /** PENDING, PAID, FAILED. */
    val status: String = "PENDING",
    val utr: String? = null,
    val gatewayPaymentId: String? = null,
    val note: String? = null,
)

/**
 * Temporary payment transaction created before any shop order. The order (id [orderId], reserved up
 * front so retries and late webhooks can never create two) is only inserted once a payment succeeds.
 */
@Serializable
data class PaymentIntentDoc(
    @SerialName("_id") val id: String,
    val orderId: String,
    val customerId: String,
    val customerName: String = "",
    val customerPhone: String = "",
    val shopId: String,
    val shopName: String = "",
    val payeeUpi: String? = null,
    val request: PlaceOrderRequest,
    /** Fully priced order (status RECEIVED, reserved [orderId]) inserted as-is once the payment succeeds. */
    val order: OrderDoc,
    val amountInr: Double,
    /** PENDING, SUCCESS, FAILED, REFUNDED. */
    val status: String,
    val stockHeld: Boolean = false,
    /** False between SUCCESS and the order insert; the sweeper finishes any interrupted insert. */
    val orderPlaced: Boolean = false,
    val attempts: List<PaymentAttemptDoc> = emptyList(),
    val failureReason: String? = null,
    val refundId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Easy Split payout plan for one Cashfree-paid order, executed once the order is delivered. */
@Serializable
data class SettlementDoc(
    @SerialName("_id") val orderId: String,
    val gatewayOrderId: String,
    val shopId: String,
    val shopVendorId: String = "",
    val shopAmount: Double,
    val partnerId: String? = null,
    val partnerVendorId: String = "",
    val partnerAmount: Double = 0.0,
    /** Platform fee + delivery margin + commission left with the platform. */
    val platformAmount: Double,
    /** PENDING, SPLIT, MANUAL (no vendor ids), FAILED (retried by the sweeper). */
    val status: String,
    val attempts: Int = 0,
    val lastError: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class TxnDoc(
    @SerialName("_id") val id: String,
    val orderId: String,
    val customerId: String,
    val amount: Double,
    val title: String,
    val createdAt: Long,
)

@Serializable
data class DeliveryOfferDoc(
    @SerialName("_id") val id: String,
    val orderId: String,
    val shopId: String,
    val status: String,
    val payout: Double,
    val shopDistanceKm: Double,
    val dropDistanceKm: Double,
    val expiresAt: Long,
    val acceptedBy: String? = null,
    val rejectedBy: List<String> = emptyList(),
    val dropAddress: String,
)

/** One FCM registration token per device; re-registering moves it to the latest signed-in principal. */
@Serializable
data class DeviceTokenDoc(
    @SerialName("_id") val token: String,
    val principalId: String,
    val role: String,
    val shopId: String? = null,
    val platform: String,
    val updatedAt: Long,
    /** Per-install id from the app; one live token per device. */
    val deviceId: String? = null,
    /** App language at registration; tray alert text is sent in it. */
    val language: String = "en",
)

@Serializable
data class OtpDoc(
    @SerialName("_id") val sessionId: String,
    val phone: String,
    val codeHash: String,
    val purpose: String,
    val expiresAt: Long,
    val createdAt: Long = 0L,
    val attempts: Int = 0,
    val sendCount: Int = 1,
    val windowStart: Long = 0L,
    val provider: String = "",
    /** Firebase `sessionInfo`; when set, the code lives in Firebase and [codeHash] is empty. */
    val firebaseSession: String = "",
)

/** Single-row (`_id = "global"`) platform-wide pricing and controls edited from Master. */
@Serializable
data class PlatformSettingsDoc(
    @SerialName("_id") val id: String = "global",
    val platformFeeInr: Double = 10.0,
    val deliveryBasePerKmInr: Double = 8.0,
    val deliverySurchargePercent: Double = 30.0,
    val minDeliveryChargeInr: Double = 0.0,
    /** 0 = no cap. */
    val maxDeliveryChargeInr: Double = 0.0,
    /** 0 = never free. */
    val freeDeliveryAboveInr: Double = 0.0,
    val minOrderValueInr: Double = 0.0,
    /** Delivered orders heavier than this (kg) pay [heavyOrderPerKgInr] per extra kg; 0 = off. */
    val heavyOrderThresholdKg: Double = 5.0,
    val heavyOrderPerKgInr: Double = 5.0,
    /** Cap on the weight surcharge; 0 = no cap. */
    val heavyOrderMaxInr: Double = 100.0,
    val partnerPayoutPerKmInr: Double = 8.0,
    val partnerRingKm: Double = 8.0,
    val offerTtlMinutes: Int = 5,
    val defaultShopDeliveryRadiusKm: Double = 20.0,
    /** Smallest shop-search radius the user app's filter slider allows. */
    val minUserSearchRadiusKm: Double = 1.0,
    val onlineOrderingEnabled: Boolean = true,
    val orderingPausedMessage: String = "",
    val partnerRegistrationEnabled: Boolean = true,
    /** How customers pay online orders: DIRECT_UPI, CASHFREE or RAZORPAY (see `PaymentMode`). */
    val paymentMode: String = "DIRECT_UPI",
    /** How long the server waits for a DIRECT_UPI / CASHFREE payment before failing the transaction. */
    val paymentWindowMinutes: Int = 5,
    /** Charge for sponsored list place 1. Each later place costs [sponsorStepDownInr] less. */
    val sponsorMaxChargeInr: Double = 2500.0,
    val sponsorStepDownInr: Double = 50.0,
    /** Shops pick a booking length inside this range. The place frees when it ends. */
    val sponsorMinDays: Int = 1,
    val sponsorMaxDays: Int = 30,
    val updatedAt: Long = 0L,
)

@Serializable
data class AdminUserDoc(
    @SerialName("_id") val id: String,
    val username: String,
    val passwordHash: String,
)

/** Latest build seen per signed-in principal and app (`_id = "<app>:<principalId>"`). */
@Serializable
data class AppInstallDoc(
    @SerialName("_id") val id: String,
    val principalId: String,
    val role: String,
    val shopId: String? = null,
    /** POS, USER or DELIVERY. */
    val app: String,
    val platform: String,
    val versionName: String,
    val versionCode: Long = 0L,
    val deviceId: String? = null,
    val firstSeenAt: Long = 0L,
    val lastSeenAt: Long = 0L,
)

/** Problem reported from an app's home "Report issue" sheet; resolved from Master. */
@Serializable
data class IssueReportDoc(
    @SerialName("_id") val id: String,
    val app: String,
    val reporterId: String,
    val reporterRole: String,
    val reporterName: String = "",
    val reporterPhone: String = "",
    val shopId: String? = null,
    val feature: String,
    val featureLabel: String = "",
    val issueType: String,
    val issueLabel: String = "",
    val description: String = "",
    val attachments: List<String> = emptyList(),
    val platform: String = "",
    val appVersion: String = "",
    /** OPEN or RESOLVED. */
    val status: String = "OPEN",
    val createdAt: Long,
    val resolvedAt: Long? = null,
    val fixedInVersion: String = "",
    val resolutionNote: String = "",
)

fun connectMongo(config: ServerConfig, security: Security): MongoApp {
    val codecRegistry = fromRegistries(
        MongoClientSettings.getDefaultCodecRegistry(),
        fromProviders(KotlinSerializerCodecProvider()),
    )
    val settings = MongoClientSettings.builder()
        .applyConnectionString(ConnectionString(config.mongoUri))
        .codecRegistry(codecRegistry)
        .applyToClusterSettings { it.serverSelectionTimeout(8, TimeUnit.SECONDS) }
        .applyToSocketSettings {
            it.connectTimeout(5, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS)
        }
        .applyToConnectionPoolSettings {
            it.minSize(5)
                .maxSize(50)
                .maxWaitTime(5, TimeUnit.SECONDS)
                .maxConnectionIdleTime(10, TimeUnit.MINUTES)
        }
        .applyToServerSettings { it.heartbeatFrequency(10, TimeUnit.SECONDS) }
        .build()
    val client = MongoClient.create(settings)
    val db = client.getDatabase(config.mongoDbName)
    ensureIndexes(db)
    if (db.getCollection<ShopDoc>("shops").countDocuments() == 0L) {
        seed(db, security, config)
    }

    bestEffortSeed("demo shop users") { ensureDemoShopUsers(db, security) }
    ensureMasterAdmin(db, security, config)
    bestEffortSeed("shop types") { ensureShopTypes(db) }
    bestEffortSeed("prototype shops") { ensurePrototypeShops(db) }
    bestEffortSeed("subscription plans") { ensureSubscriptionPlans(db) }
    bestEffortSeed("pack variants") { ensurePackVariants(db) }
    bestEffortSeed("category alignment") { alignCategories(db) }
    return MongoApp(client, db)
}

private data class PackPattern(val regex: Regex, val unit: String, val factor: Double, val short: String)

private val PACK_PATTERNS = listOf(
    PackPattern(Regex("""(\d+(?:\.\d+)?)\s*(kg|kilo)s?\b""", RegexOption.IGNORE_CASE), "KG", 1.0, "kg"),
    PackPattern(Regex("""(\d+(?:\.\d+)?)\s*(g|gm|gms|gram|grams)\b""", RegexOption.IGNORE_CASE), "GRAM", 1.0, "g"),
    PackPattern(Regex("""(\d+(?:\.\d+)?)\s*(l|ltr|litre|liter)s?\b""", RegexOption.IGNORE_CASE), "LITRE", 1.0, "ltr"),
    PackPattern(Regex("""(\d+(?:\.\d+)?)\s*ml\b""", RegexOption.IGNORE_CASE), "LITRE", 0.001, "ml"),
)

/**
 * Shop products copied from the master catalog as "Parle-G 100g" with unit KG were sold as loose
 * weight. Turns each into unit PIECE with one PACK variant carrying the pack size, price, stock and
 * barcode. Only master-linked, variant-less items whose name has a pack size are touched; idempotent.
 */
private fun ensurePackVariants(db: MongoDatabase) {
    val products = db.getCollection<ProductDoc>("products")
    val candidates = products.find(
        and(
            com.mongodb.client.model.Filters.`in`("unit", listOf("KG", "GRAM", "LITRE")),
            ne("masterProductId", null),
            or(exists("variants", false), com.mongodb.client.model.Filters.size("variants", 0)),
        ),
    ).toList()
    var changed = 0
    candidates.forEach { product ->
        val (pattern, match) = PACK_PATTERNS.firstNotNullOfOrNull { p -> p.regex.find(product.name)?.let { p to it } }
            ?: return@forEach
        val raw = match.groupValues[1].toDoubleOrNull() ?: return@forEach
        val label = "${raw.toBigDecimal().stripTrailingZeros().toPlainString()} ${pattern.short}"
        val variant = ProductVariantDoc(
            name = label,
            price = product.sellingPrice,
            id = "v_${product.id}",
            sellMode = "PACK",
            stockQty = product.stockQty,
            barcode = product.barcode,
            packSize = raw * pattern.factor,
            packUnit = pattern.unit,
        )
        products.replaceOne(eq("_id", product.id), product.copy(unit = "PIECE", variants = listOf(variant)))
        changed++
    }
    if (changed > 0) println("INFO: converted $changed weight-in-name shop products to pack variants")
}

/** Demo/backfill seeding must never keep the API from starting. */
private inline fun bestEffortSeed(name: String, block: () -> Unit) {
    runCatching(block).onFailure { println("WARN: seeding $name failed: ${it.message}") }
}

private fun ensureDemoShopUsers(db: MongoDatabase, security: Security) {
    val users = db.getCollection<ShopUserDoc>("shop_users")
    listOf(
        ShopUserDoc("user_owner", "shop_1", "owner", security.hashPassword("1234"), "Owner", "SHOP"),
        ShopUserDoc("user_cashier", "shop_1", "cashier", security.hashPassword("1234"), "Cashier", "SHOP"),
    ).forEach { demo ->
        if (users.find(or(eq("_id", demo.id), eq("username", demo.username))).firstOrNull() == null) {
            users.insertOne(demo)
        }
    }
}

/** Creates or rotates master admin from ADMIN_USERNAME / ADMIN_PASSWORD. Never hardcodes credentials. */
private fun ensureMasterAdmin(db: MongoDatabase, security: Security, config: ServerConfig) {
    val username = config.adminUsername.trim().ifBlank { "bhargav" }
    val password = config.adminPassword
    if (password.isBlank()) {
        if (config.devAuth) {
            println("WARN: ADMIN_PASSWORD unset — skip master admin seed/rotate (set before production)")
            return
        }
        error("ADMIN_PASSWORD is required when AUTH_DEV_MODE=false")
    }
    val admins = db.getCollection<AdminUserDoc>("admin_users")
    val hash = security.hashPassword(password)
    val masterId = "admin_1"
    // Prefer rotating the canonical row; fall back to the row that already owns this username.
    val targetId = admins.find(eq("username", username)).firstOrNull()?.id ?: masterId
    admins.replaceOne(
        eq("_id", targetId),
        AdminUserDoc(targetId, username, hash),
        ReplaceOptions().upsert(true),
    )
    // Drop legacy default login and any other rows colliding on username.
    if (username != "admin") {
        admins.deleteMany(eq("username", "admin"))
    }
    admins.deleteMany(and(eq("username", username), ne("_id", targetId)))
}

/** Keep ids in sync with client `ShopType` enum (shared/domain/model/Marketplace.kt). */
private fun defaultShopTypes(): List<ShopTypeDoc> = builtInShopTypes().map {
    it.copy(translations = DEFAULT_SHOP_TYPE_TRANSLATIONS[it.id].orEmpty())
}

private fun builtInShopTypes(): List<ShopTypeDoc> = listOf(
    ShopTypeDoc("GROCERY", "Grocery / Kirana"),
    ShopTypeDoc("SUPERMARKET", "Supermarket"),
    ShopTypeDoc("GENERAL_STORE", "General Store"),
    ShopTypeDoc("FRUITS_VEGETABLES", "Fruits & Vegetables"),
    ShopTypeDoc("DAIRY", "Dairy & Milk"),
    ShopTypeDoc("BAKERY", "Bakery"),
    ShopTypeDoc("MEAT_FISH", "Meat & Fish"),
    ShopTypeDoc("SWEET_SHOP", "Sweet Shop"),
    ShopTypeDoc("RESTAURANT", "Restaurant & Food"),
    ShopTypeDoc("MEDICAL_STORE", "Medical / Pharmacy"),
    ShopTypeDoc("AYURVEDIC", "Ayurvedic & Herbal"),
    ShopTypeDoc("ORGANIC", "Organic Store"),
    ShopTypeDoc("HARDWARE", "Hardware"),
    ShopTypeDoc("PLUMBING", "Plumbing & Sanitary"),
    ShopTypeDoc("ELECTRICAL", "Electrical"),
    ShopTypeDoc("ELECTRONICS", "Electronics"),
    ShopTypeDoc("MOBILE", "Mobile & Accessories"),
    ShopTypeDoc("STATIONERY", "Stationery"),
    ShopTypeDoc("BOOKS", "Books"),
    ShopTypeDoc("CLOTHING", "Clothing"),
    ShopTypeDoc("BOUTIQUE", "Boutique"),
    ShopTypeDoc("FOOTWEAR", "Footwear"),
    ShopTypeDoc("COSMETICS", "Cosmetics & Beauty"),
    ShopTypeDoc("JEWELLERY", "Jewellery"),
    ShopTypeDoc("HOME_KITCHEN", "Home & Kitchen"),
    ShopTypeDoc("FURNITURE", "Furniture"),
    ShopTypeDoc("TOYS_GIFTS", "Toys & Gifts"),
    ShopTypeDoc("SPORTS", "Sports & Fitness"),
    ShopTypeDoc("PET_SUPPLIES", "Pet Supplies"),
    ShopTypeDoc("FLOWERS", "Flowers & Plants"),
    ShopTypeDoc("PAAN_SHOP", "Paan Shop"),
    ShopTypeDoc("GAS_WATER", "Gas & Water"),
    ShopTypeDoc("AUTO_PARTS", "Auto Parts"),
    ShopTypeDoc("OTHER", "Other"),
)

/** Prototype master-portal shops (ids match mockup table). */
private fun prototypeAdminShops(): List<ShopDoc> {
    val joined = 1_687_478_400_000L // 2023-06-23 UTC
    val hours = listOf(
        ShopHoursDayDoc("Mon", "09:00", "21:00"),
        ShopHoursDayDoc("Tue", "09:00", "21:00"),
        ShopHoursDayDoc("Wed", "09:00", "21:00"),
        ShopHoursDayDoc("Thu", "09:00", "21:00"),
        ShopHoursDayDoc("Fri", "09:00", "21:00"),
        ShopHoursDayDoc("Sat", "10:00", "20:00"),
        ShopHoursDayDoc("Sun", "10:00", "18:00"),
    )
    val features = ShopFeaturesDoc()
    return listOf(
        ShopDoc(
            id = "301", name = "Ermople Shopisg", imageUrl = null, rating = 4.5, ratingCount = 128,
            lat = 41.0149426, lng = -55.4878477, isOpen = true, active = true, paymentsEnabled = true,
            discountPercent = 0.0, upiId = "success@razorpay", address = "Location", shopType = "SUPERMARKET",
            joinedAt = joined, features = features, ownerName = "Ermople Owner", ownerPhone = "+91-9800000301",
            ownerEmail = "shop301@ermople.com", city = "New York", state = "NY", zip = "10001", country = "USA",
            registrationNumber = "REG-301", taxId = "TAX-301", operatingHours = hours,
        ),
        ShopDoc(
            id = "302", name = "Ermople Stara", imageUrl = null, rating = 4.5, ratingCount = 96,
            lat = 41.0150, lng = -55.4880, isOpen = true, active = true, paymentsEnabled = true,
            discountPercent = 0.0, upiId = "success@razorpay", address = "Location", shopType = "SUPERMARKET",
            joinedAt = joined, features = features, ownerName = "Stara Owner", ownerPhone = "+91-9800000302",
            ownerEmail = "shop302@ermople.com", city = "New York", state = "NY", zip = "10002", country = "USA",
            registrationNumber = "REG-302", taxId = "TAX-302", operatingHours = hours,
        ),
        ShopDoc(
            id = "303", name = "Shop Market", imageUrl = null, rating = 4.5, ratingCount = 74,
            lat = 41.0160, lng = -55.4890, isOpen = true, active = true, paymentsEnabled = true,
            discountPercent = 0.0, upiId = "success@razorpay", address = "Location", shopType = "GROCERY",
            joinedAt = joined, features = features, ownerName = "Market Owner", ownerPhone = "+91-9800000303",
            ownerEmail = "shop303@ermople.com", city = "New York", state = "NY", zip = "10003", country = "USA",
            registrationNumber = "REG-303", taxId = "TAX-303", operatingHours = hours,
        ),
        ShopDoc(
            id = "304", name = "Farmfresh Express", imageUrl = null, rating = 4.5, ratingCount = 110,
            lat = 41.0170, lng = -55.4900, isOpen = true, active = true, paymentsEnabled = true,
            discountPercent = 0.0, upiId = "success@razorpay", address = "Location", shopType = "BOUTIQUE",
            joinedAt = joined, features = features, ownerName = "Farm Owner", ownerPhone = "+91-9800000304",
            ownerEmail = "shop304@ermople.com", city = "New York", state = "NY", zip = "10004", country = "USA",
            registrationNumber = "REG-304", taxId = "TAX-304", operatingHours = hours,
        ),
    )
}

private fun ensureShopTypes(db: MongoDatabase) {
    val col = db.getCollection<ShopTypeDoc>("master_shop_types")
    val existing = col.find().toList()
    val existingIds = existing.map { it.id }.toSet()
    val missing = defaultShopTypes().filter { it.id !in existingIds }
    if (missing.isNotEmpty()) col.insertMany(missing)
    existing.forEach { doc ->
        val seed = DEFAULT_SHOP_TYPE_TRANSLATIONS[doc.id] ?: return@forEach
        val merged = seed + doc.translations
        if (merged != doc.translations) col.updateOne(eq("_id", doc.id), set("translations", merged))
    }
}

private fun ensurePrototypeShops(db: MongoDatabase) {
    val col = db.getCollection<ShopDoc>("shops")
    prototypeAdminShops().forEach { row ->
        if (col.find(eq("_id", row.id)).firstOrNull() == null) {
            col.insertOne(row)
        }
    }
}

/** Default price list (INR, priced against Vyapar / Khatabook / Marg tiers for kirana POS); editable from Master. */
private fun ensureSubscriptionPlans(db: MongoDatabase) {
    val col = db.getCollection<SubscriptionPlanDoc>("subscription_plans")
    if (col.countDocuments() > 0L) return
    val now = System.currentTimeMillis()
    col.insertMany(
        listOf(
            SubscriptionPlanDoc(
                id = "plan_scanner",
                name = "Scanner",
                description = "Camera barcode scanner for fast billing",
                features = listOf("barcodeScanner"),
                monthlyPriceInr = 149.0,
                yearlyPriceInr = 1499.0,
                sortOrder = 1,
                updatedAt = now,
            ),
            SubscriptionPlanDoc(
                id = "plan_smart",
                name = "Smart POS",
                description = "Scanner + voice billing + sales reports",
                features = listOf("barcodeScanner", "voiceSearch", "reportGeneration"),
                monthlyPriceInr = 299.0,
                yearlyPriceInr = 2999.0,
                sortOrder = 2,
                updatedAt = now,
            ),
            SubscriptionPlanDoc(
                id = "plan_business",
                name = "Business Pro",
                description = "Every POS feature including online orders and stock alerts",
                features = listOf("barcodeScanner", "voiceSearch", "reportGeneration", "inventoryAlerts", "onlineOrders"),
                monthlyPriceInr = 499.0,
                yearlyPriceInr = 4999.0,
                sortOrder = 3,
                updatedAt = now,
            ),
        ),
    )
}

private fun ensureIndexes(db: MongoDatabase) {
    db.getCollection<ShopUserDoc>("shop_users").apply {
        createIndex(Indexes.ascending("username"), IndexOptions().unique(true))
        createIndex(Indexes.ascending("shopId"))
    }
    db.getCollection<CustomerDoc>("customers").apply {
        createIndex(Indexes.ascending("phone"), IndexOptions().unique(true))
        createIndex(Indexes.descending("joinedAt"))
    }
    db.getCollection<PartnerDoc>("partners").apply {
        createIndex(Indexes.ascending("phone"), IndexOptions().unique(true))
        createIndex(Indexes.descending("joinedAt"))
    }
    db.getCollection<ShopDoc>("shops").createIndex(Indexes.ascending("active"))
    db.getCollection<PaymentIntentDoc>("payment_intents").apply {
        createIndex(Indexes.ascending("status"))
        createIndex(Indexes.ascending("attempts.gatewayOrderId"))
        createIndex(Indexes.compoundIndex(Indexes.ascending("shopId"), Indexes.ascending("status")))
        createIndex(Indexes.compoundIndex(Indexes.ascending("customerId"), Indexes.descending("createdAt")))
    }
    db.getCollection<SettlementDoc>("settlements").createIndex(Indexes.ascending("status"))
    db.getCollection<OfferDoc>("offers").createIndex(Indexes.ascending("shopId"))
    db.getCollection<CustomerRatingDoc>("customer_ratings").apply {
        createIndex(Indexes.compoundIndex(Indexes.ascending("customerId"), Indexes.descending("createdAt")))
        createIndex(Indexes.compoundIndex(Indexes.ascending("customerId"), Indexes.ascending("stars")))
    }
    db.getCollection<ShopVisitDoc>("shop_visits")
        .createIndex(Indexes.compoundIndex(Indexes.ascending("shopId"), Indexes.ascending("day")))
    db.getCollection<OtpDoc>("otp_challenges").createIndex(Indexes.ascending("phone"))
    db.getCollection<AdminUserDoc>("admin_users")
        .createIndex(Indexes.ascending("username"), IndexOptions().unique(true))
    db.getCollection<OrderDoc>("orders").apply {
        createIndex(Indexes.compoundIndex(Indexes.ascending("customerId"), Indexes.descending("createdAt")))
        createIndex(Indexes.compoundIndex(Indexes.ascending("shopId"), Indexes.ascending("channel"), Indexes.descending("createdAt")))
        createIndex(Indexes.ascending("partnerId"))
        createIndex(Indexes.compoundIndex(Indexes.ascending("partnerId"), Indexes.ascending("status")))
        createIndex(Indexes.descending("createdAt"))
        createIndex(Indexes.compoundIndex(Indexes.ascending("shopId"), Indexes.descending("createdAt")))
        createIndex(
            Indexes.compoundIndex(
                Indexes.ascending("shopId"),
                Indexes.ascending("channel"),
                Indexes.ascending("syncedAt"),
                Indexes.ascending("_id"),
            ),
        )
    }
    db.getCollection<TxnDoc>("transactions")
        .createIndex(Indexes.compoundIndex(Indexes.ascending("customerId"), Indexes.descending("createdAt")))
    db.getCollection<SubscriptionTxnDoc>("subscription_txns").apply {
        createIndex(Indexes.compoundIndex(Indexes.ascending("shopId"), Indexes.descending("createdAt")))
        createIndex(Indexes.ascending("paymentId"))
    }
    db.getCollection<ProductDoc>("products").apply {
        createIndex(Indexes.ascending("shopId"))
        createIndex(
            Indexes.compoundIndex(
                Indexes.ascending("shopId"),
                Indexes.ascending("category"),
                Indexes.ascending("name"),
                Indexes.ascending("_id"),
            ),
        )
    }
    db.getCollection<PriceHistoryDoc>("price_history")
        .createIndex(Indexes.compoundIndex(Indexes.ascending("productId"), Indexes.ascending("at")))
    db.getCollection<MasterProductDoc>("master_products").apply {
        createIndex(Indexes.ascending("barcode"))
        createIndex(Indexes.ascending("name"))
        createIndex(Indexes.compoundIndex(Indexes.ascending("categoryId"), Indexes.ascending("name")))
    }
    db.getCollection<DeliveryOfferDoc>("delivery_offers").apply {
        createIndex(Indexes.ascending("orderId"))
        createIndex(Indexes.ascending("acceptedBy"))
        createIndex(Indexes.ascending("status"))
        createIndex(Indexes.compoundIndex(Indexes.ascending("status"), Indexes.ascending("expiresAt")))
    }
    db.getCollection<DeviceTokenDoc>("device_tokens").apply {
        createIndex(Indexes.compoundIndex(Indexes.ascending("role"), Indexes.ascending("shopId")))
        createIndex(Indexes.compoundIndex(Indexes.ascending("role"), Indexes.ascending("principalId")))
    }
    db.getCollection<AppInstallDoc>("app_installs").apply {
        createIndex(Indexes.compoundIndex(Indexes.ascending("app"), Indexes.ascending("versionName")))
        createIndex(Indexes.ascending("principalId"))
    }
    db.getCollection<IssueReportDoc>("issue_reports").apply {
        createIndex(Indexes.compoundIndex(Indexes.ascending("reporterId"), Indexes.descending("createdAt")))
        createIndex(Indexes.compoundIndex(Indexes.ascending("status"), Indexes.descending("createdAt")))
    }
}

private fun seed(db: MongoDatabase, security: Security, config: ServerConfig) {
    db.getCollection<ShopDoc>("shops").insertMany(
        prototypeAdminShops() + listOf(
            ShopDoc("shop_1", "Bhargav Kirana", null, 4.6, 128, 28.6139, 77.2090, true, true, true, 5.0, "success@razorpay", address = "Connaught Place, Delhi", shopType = "GENERAL_STORE", joinedAt = 1_687_478_400_000L),
            ShopDoc("shop_2", "Laxmi General Store", null, 4.3, 86, 28.6200, 77.2150, true, true, true, 0.0, "success@razorpay", address = "Karol Bagh, Delhi", shopType = "GENERAL_STORE", joinedAt = 1_687_478_400_000L),
            ShopDoc("shop_3", "Sharma Medical", null, 4.5, 64, 28.6180, 77.2120, true, true, true, 0.0, "success@razorpay", address = "Location", shopType = "MEDICAL_STORE", joinedAt = 1_687_478_400_000L),
            ShopDoc("shop_4", "Gupta Hardware", null, 4.1, 42, 28.6160, 77.2060, true, true, true, 0.0, "success@razorpay", address = "Location", shopType = "HARDWARE", joinedAt = 1_687_478_400_000L),
            ShopDoc("shop_5", "Mithai Mahal", null, 4.8, 210, 28.6145, 77.2105, true, true, true, 3.0, "success@razorpay", address = "Location", shopType = "SWEET_SHOP", joinedAt = 1_687_478_400_000L),
        ),
    )
    db.getCollection<ShopUserDoc>("shop_users").insertMany(
        listOf(
            ShopUserDoc("user_owner", "shop_1", "owner", security.hashPassword("1234"), "Owner", "SHOP"),
            ShopUserDoc("user_cashier", "shop_1", "cashier", security.hashPassword("1234"), "Cashier", "SHOP"),
        ),
    )
    ensureMasterAdmin(db, security, config)
    db.getCollection<CategoryDoc>("master_categories").insertMany(
        listOf(
            CategoryDoc("cat_grocery", "General Grocery", shopTypeIds = listOf("GROCERY", "SUPERMARKET", "GENERAL_STORE")),
            CategoryDoc("cat_spices", "Spices", shopTypeIds = listOf("GROCERY", "SUPERMARKET", "GENERAL_STORE", "ORGANIC")),
            CategoryDoc("cat_grocery_oil", "Oils", "cat_grocery"),
            CategoryDoc("cat_spices_std", "Standard Spices", "cat_spices"),
        ),
    )
    data class SeedSku(
        val id: String, val name: String, val nameHi: String, val cat: String, val price: Double, val alias: String,
        val others: List<String>,
    ) {
        val translations: Map<String, String> get() = mapOf("hi" to nameHi) + listOf("kn", "pa", "mr", "bn").zip(others)
    }
    val skus = listOf(
        SeedSku("mp_chini", "Sugar", "चीनी", "GENERAL_GROCERY", 48.0, "chini", listOf("ಸಕ್ಕರೆ", "ਖੰਡ", "साखर", "চিনি")),
        SeedSku("mp_aata", "Wheat Flour", "आटा", "GENERAL_GROCERY", 42.0, "aata", listOf("ಗೋಧಿ ಹಿಟ್ಟು", "ਕਣਕ ਦਾ ਆਟਾ", "गव्हाचे पीठ", "গমের আটা")),
        SeedSku("mp_daal", "Toor Dal", "तूर दाल", "GENERAL_GROCERY", 140.0, "tuar daal", listOf("ತೊಗರಿ ಬೇಳೆ", "ਅਰਹਰ ਦਾਲ", "तूर डाळ", "অড়হর ডাল")),
        SeedSku("mp_oil", "Mustard Oil", "सरसों तेल", "FORTUNE_BRANDED", 160.0, "sarson tel", listOf("ಸಾಸಿವೆ ಎಣ್ಣೆ", "ਸਰ੍ਹੋਂ ਦਾ ਤੇਲ", "मोहरी तेल", "সরিষার তেল")),
        SeedSku("mp_haldi", "Turmeric", "हल्दी", "STANDARD_SPICES", 220.0, "haldi", listOf("ಅರಿಶಿನ", "ਹਲਦੀ", "हळद", "হলুদ")),
        SeedSku("mp_namak", "Salt", "नमक", "GENERAL_GROCERY", 22.0, "namak", listOf("ಉಪ್ಪು", "ਲੂਣ", "मीठ", "লবণ")),
    )
    db.getCollection<ShopTypeDoc>("master_shop_types").insertMany(defaultShopTypes())
    val now = System.currentTimeMillis()
    db.getCollection<MasterProductDoc>("master_products").insertMany(
        skus.map {
            MasterProductDoc(
                id = it.id,
                name = it.name,
                nameHi = it.nameHi,
                translations = it.translations,
                categoryId = "cat_grocery",
                unit = "KG",
                salePrice = it.price,
                cost = it.price * 0.85,
                addedAt = now,
                sku = it.id.uppercase(),
            )
        },
    )
    db.getCollection<ProductDoc>("products").insertMany(
        skus.flatMap { sku ->
            listOf("shop_1", "shop_2").map { sid ->
                ProductDoc(
                    id = "${sid}_${sku.id}",
                    shopId = sid,
                    name = sku.name,
                    nameHi = sku.nameHi,
                    translations = sku.translations,
                    category = sku.cat,
                    unit = "KG",
                    sellingPrice = sku.price,
                    costPrice = sku.price * 0.85,
                    stockQty = 50.0,
                    lowStockThreshold = 5.0,
                    voiceAlias = sku.alias,
                )
            }
        },
    )
    db.getCollection<OfferDoc>("offers").insertOne(
        OfferDoc("off_1", "shop_1", "Festival 5% off", "5% off on grocery basket", 5.0),
    )
}
