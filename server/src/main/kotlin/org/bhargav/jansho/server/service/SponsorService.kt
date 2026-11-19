package org.bhargav.jansho.server.service

import com.mongodb.client.model.Filters.and
import com.mongodb.client.model.Filters.eq
import com.mongodb.client.model.Filters.gt
import com.mongodb.client.model.Filters.`in`
import com.mongodb.client.model.Filters.ne
import com.mongodb.client.model.Filters.regex
import com.mongodb.client.model.Indexes
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.bhargav.jansho.server.db.MongoApp
import org.bhargav.jansho.server.db.OrderDoc
import org.bhargav.jansho.server.db.PlatformSettingsDoc
import org.bhargav.jansho.server.db.ProductDoc
import org.bhargav.jansho.server.db.ShopDoc
import org.bhargav.jansho.server.dto.CartMatchLineDto
import org.bhargav.jansho.server.dto.CartMatchLineRequest
import org.bhargav.jansho.server.dto.ProductAlternativeDto
import org.bhargav.jansho.server.dto.ProductDto
import org.bhargav.jansho.server.dto.ShopDto
import org.bhargav.jansho.server.dto.SponsorBookRequest
import org.bhargav.jansho.server.dto.SponsorCheckoutDto
import org.bhargav.jansho.server.dto.SponsorConfirmRequest
import org.bhargav.jansho.server.dto.SponsorSlotDto
import org.bhargav.jansho.server.security.Security
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val MIN_POSITION = 1
private const val MAX_POSITION = 50
private const val MIN_RADIUS = 1.0
private const val MAX_RADIUS = 50.0
private const val ALT_RADIUS_KM = 25.0
private const val TAKEN = "SPONSOR_TAKEN"
private const val DAYS = "SPONSOR_DAYS"

@Serializable
private data class SlotDoc(
    @SerialName("_id") val shopId: String,
    val shopName: String = "",
    val category: String = "",
    val position: Int = 1,
    val radiusKm: Double = 15.0,
    val chargeInr: Int = 0,
    val expiresAt: Long = 0,
    val paymentId: String = "",
)

@Serializable
private data class PayDoc(
    @SerialName("_id") val id: String,
    val shopId: String,
    val position: Int,
    val radiusKm: Double,
    val days: Int,
    val chargeInr: Int,
    val createdAt: Long,
)

private data class Quote(
    val shopId: String,
    val shopName: String,
    val category: String,
    val position: Int,
    val radiusKm: Double,
    val days: Int,
    val chargeInr: Int,
)

/**
 * Paid placement in the customer shop list. One live slot per shop.
 * Position 1 is the first card and the highest charge; a higher number costs less.
 * A position stays locked for that shop category until [SlotDoc.expiresAt].
 */
class SponsorService(mongo: MongoApp, private val security: Security) {
    private val slots = mongo.db.getCollection<SlotDoc>("sponsor_slots")
    private val pending = mongo.db.getCollection<PayDoc>("sponsor_payments")
    private val platform = mongo.db.getCollection<PlatformSettingsDoc>("platform_settings")
    private val shops = mongo.db.getCollection<ShopDoc>("shops")
    private val products = mongo.db.getCollection<ProductDoc>("products")
    private val orders = mongo.db.getCollection<OrderDoc>("orders")

    init {
        runCatching {
            slots.createIndex(Indexes.ascending("category", "position"))
            slots.createIndex(Indexes.ascending("expiresAt"))
        }
    }

    fun current(shopId: String): SponsorSlotDto {
        val price = price()
        val slot = slots.find(eq("_id", shopId)).firstOrNull()
        if (slot == null || slot.expiresAt <= System.currentTimeMillis()) {
            return SponsorSlotDto(shopId = shopId).withPrice(price)
        }
        return slot.toDto().withPrice(price)
    }

    suspend fun checkout(shopId: String, body: SponsorBookRequest): SponsorCheckoutDto {
        val quote = quote(shopId, body)
        if (quote.chargeInr <= 0) {
            return SponsorCheckoutDto(requiresPayment = false, chargeInr = 0, slot = activate(quote))
        }
        val orderId = security.createRazorpayOrder(
            quote.chargeInr * 100L,
            "sp_${shopId.take(8)}_${System.currentTimeMillis()}",
            notes = mapOf("shop_id" to shopId, "position" to quote.position.toString(), "kind" to "sponsor"),
        )
        pending.replaceOne(
            eq("_id", orderId),
            PayDoc(orderId, shopId, quote.position, quote.radiusKm, quote.days, quote.chargeInr, System.currentTimeMillis()),
            com.mongodb.client.model.ReplaceOptions().upsert(true),
        )
        return SponsorCheckoutDto(
            requiresPayment = true,
            razorpayOrderId = orderId,
            amountPaise = quote.chargeInr * 100L,
            keyId = security.razorpayKeyId(),
            chargeInr = quote.chargeInr,
        )
    }

    fun confirm(shopId: String, body: SponsorConfirmRequest): SponsorSlotDto {
        require(security.verifyRazorpaySignature(body.razorpayOrderId, body.razorpayPaymentId, body.razorpaySignature)) {
            "Payment signature mismatch"
        }
        val pay = pending.find(eq("_id", body.razorpayOrderId)).firstOrNull() ?: error("Payment not found")
        require(pay.shopId == shopId) { "Payment not found" }
        val held = slots.find(eq("paymentId", body.razorpayPaymentId)).firstOrNull()
        if (held != null) return current(shopId)
        val shop = shops.find(eq("_id", shopId)).firstOrNull() ?: error("Shop not found")
        val slot = activate(
            Quote(
                shopId,
                shop.name,
                shop.shopType.ifBlank { "GENERAL_STORE" },
                pay.position,
                pay.radiusKm,
                pay.days,
                pay.chargeInr,
            ),
            body.razorpayPaymentId,
        )
        pending.deleteOne(eq("_id", pay.id))
        return slot
    }

    fun adminSlots(): List<SponsorSlotDto> {
        val now = System.currentTimeMillis()
        return slots.find(gt("expiresAt", now)).toList()
            .sortedBy { it.position }
            .map { it.toDto() }
    }

    /** Shops with a live slot whose serving radius covers [lat]/[lng]. Category filter only. */
    fun sponsored(lat: Double, lng: Double, categories: Set<String>): List<ShopDto> {
        val now = System.currentTimeMillis()
        val live = slots.find(gt("expiresAt", now)).limit(80).toList()
        if (live.isEmpty()) return emptyList()
        val byId = shops.find(`in`("_id", live.map { it.shopId })).toList().associateBy { it.id }
        return live.mapNotNull { slot ->
            val shop = byId[slot.shopId] ?: return@mapNotNull null
            if (!shop.active) return@mapNotNull null
            if (categories.isNotEmpty() && shop.shopType !in categories && shop.allShopTypes().none { it in categories }) {
                return@mapNotNull null
            }
            val dist = haversine(lat, lng, shop.lat, shop.lng)
            if (dist > slot.radiusKm) return@mapNotNull null
            slot to shop.toCard(dist)
        }.sortedWith(compareBy<Pair<SlotDoc, ShopDto>> { it.first.position }.thenBy { it.second.distanceKm })
            .map { it.second }
    }

    fun orderCounts(customerId: String): Map<String, Int> {
        val counts = HashMap<String, Int>()
        orders.find(eq("customerId", customerId)).limit(500).forEach { order ->
            if (order.status == "CANCELLED" || order.status == "REJECTED" || order.status == "DRAFT") return@forEach
            counts[order.shopId] = (counts[order.shopId] ?: 0) + 1
        }
        return counts
    }

    fun alternatives(shopId: String, query: String, lat: Double, lng: Double): List<ProductAlternativeDto> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val pattern = java.util.regex.Pattern.quote(q)
        val hits = products.find(
            and(
                ne("shopId", shopId),
                ne("active", false),
                gt("stockQty", 0.0),
                regex("name", pattern, "i"),
            ),
        ).limit(60).toList()
        if (hits.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val slotByShop = slots.find(and(`in`("_id", hits.map { it.shopId }.distinct()), gt("expiresAt", now)))
            .toList().associateBy { it.shopId }
        val shopById = shops.find(and(eq("active", true), `in`("_id", hits.map { it.shopId }.distinct()))).toList()
            .associateBy { it.id }
        return hits.mapNotNull { product ->
            val shop = shopById[product.shopId] ?: return@mapNotNull null
            val dist = haversine(lat, lng, shop.lat, shop.lng)
            val slot = slotByShop[product.shopId]
            val reach = slot?.radiusKm ?: ALT_RADIUS_KM
            if (dist > reach) return@mapNotNull null
            ProductAlternativeDto(
                shopName = shop.name,
                shopImageUrl = shop.imageUrl?.takeIf { it.startsWith("http") }.orEmpty(),
                distanceKm = dist,
                price = product.sellingPrice,
                sponsored = slot != null && dist <= slot.radiusKm,
                product = product.toDto(),
            )
        }.sortedWith(compareByDescending<ProductAlternativeDto> { it.sponsored }.thenBy { it.distanceKm })
            .distinctBy { it.product.shopId }
            .take(8)
    }

    fun matchCart(shopId: String, lines: List<CartMatchLineRequest>): List<CartMatchLineDto> {
        val stock = products.find(and(eq("shopId", shopId), ne("active", false), gt("stockQty", 0.0)))
            .limit(400).toList()
        return lines.take(40).map { line ->
            val hit = stock.firstOrNull { it.matches(line) }
            CartMatchLineDto(
                name = line.name,
                quantity = line.quantity,
                available = hit != null,
                product = hit?.toDto(),
            )
        }
    }

    private fun price(): PlatformSettingsDoc =
        platform.find(eq("_id", "global")).firstOrNull() ?: PlatformSettingsDoc()

    private fun quote(shopId: String, body: SponsorBookRequest): Quote {
        val shop = shops.find(eq("_id", shopId)).firstOrNull() ?: error("Shop not found")
        val rules = price()
        val minDays = rules.sponsorMinDays.coerceIn(1, 365)
        val maxDays = rules.sponsorMaxDays.coerceIn(minDays, 365)
        if (body.days !in minDays..maxDays) error(DAYS)
        val position = body.position
        require(position in MIN_POSITION..MAX_POSITION) { "Position must be $MIN_POSITION-$MAX_POSITION" }
        val radius = body.radiusKm
        require(radius in MIN_RADIUS..MAX_RADIUS) { "Radius must be $MIN_RADIUS-$MAX_RADIUS km" }
        val category = shop.shopType.ifBlank { "GENERAL_STORE" }
        if (clash(category, position, shopId)) error(TAKEN)
        val charge = (rules.sponsorMaxChargeInr - (position - 1) * rules.sponsorStepDownInr).coerceAtLeast(0.0)
        return Quote(shopId, shop.name, category, position, radius, body.days, charge.toInt())
    }

    private fun clash(category: String, position: Int, shopId: String): Boolean =
        slots.find(
            and(
                eq("category", category),
                eq("position", position),
                gt("expiresAt", System.currentTimeMillis()),
                ne("_id", shopId),
            ),
        ).firstOrNull() != null

    private fun activate(quote: Quote, paymentId: String = ""): SponsorSlotDto {
        if (clash(quote.category, quote.position, quote.shopId)) error(TAKEN)
        val now = System.currentTimeMillis()
        val slot = SlotDoc(
            shopId = quote.shopId,
            shopName = quote.shopName,
            category = quote.category,
            position = quote.position,
            radiusKm = quote.radiusKm,
            chargeInr = quote.chargeInr,
            expiresAt = now + quote.days * 86_400_000L,
            paymentId = paymentId,
        )
        slots.replaceOne(eq("_id", quote.shopId), slot, com.mongodb.client.model.ReplaceOptions().upsert(true))
        return slot.toDto().withPrice(price())
    }

    private fun SponsorSlotDto.withPrice(rules: PlatformSettingsDoc) = copy(
        maxChargeInr = rules.sponsorMaxChargeInr,
        stepDownInr = rules.sponsorStepDownInr,
        minDays = rules.sponsorMinDays,
        maxDays = rules.sponsorMaxDays,
    )

    private fun SlotDoc.toDto() = SponsorSlotDto(true, shopId, shopName, category, position, radiusKm, chargeInr, expiresAt)

    private fun ShopDoc.toCard(dist: Double) = ShopDto(
        id = id,
        name = name,
        imageUrl = imageUrl?.takeIf { it.startsWith("http") },
        rating = rating,
        ratingCount = ratingCount,
        distanceKm = dist,
        isOpen = isOpen && active,
        lat = lat,
        lng = lng,
        shopType = shopType,
        address = address,
        deliveryRadiusKm = deliveryRadiusKm,
        deliversToYou = dist <= deliveryRadiusKm,
    )

    private fun ProductDoc.toDto() = ProductDto(
        id = id,
        shopId = shopId,
        name = name,
        nameHi = nameHi.ifBlank { name },
        category = category,
        unit = unit,
        barcode = barcode,
        sellingPrice = sellingPrice,
        costPrice = costPrice,
        stockQty = stockQty,
        lowStockThreshold = lowStockThreshold,
        voiceAlias = voiceAlias,
        imageUrls = imageUrls.filter { it.startsWith("http") }.take(3),
        brandName = brandName,
        masterProductId = masterProductId,
        active = active,
        categoryId = categoryId,
        maxPerOrder = maxPerOrder,
    )

    private fun ProductDoc.matches(line: CartMatchLineRequest): Boolean {
        val master = line.masterProductId.trim()
        if (master.isNotEmpty() && masterProductId == master) return true
        val wanted = line.name.trim()
        if (wanted.isEmpty()) return false
        return name.equals(wanted, ignoreCase = true) || name.contains(wanted, ignoreCase = true)
    }

    private fun haversine(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val earth = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return 2 * earth * asin(min(1.0, sqrt(a)))
    }
}
