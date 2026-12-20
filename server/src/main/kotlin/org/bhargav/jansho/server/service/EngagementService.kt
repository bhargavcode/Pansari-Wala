package org.bhargav.jansho.server.service

import com.mongodb.client.model.Filters.and
import com.mongodb.client.model.Filters.eq
import com.mongodb.client.model.Filters.gte
import com.mongodb.client.model.Filters.`in`
import com.mongodb.client.model.Filters.lt
import com.mongodb.client.model.Filters.ne
import com.mongodb.client.model.Indexes
import com.mongodb.client.model.Sorts
import com.mongodb.client.model.UpdateOptions
import com.mongodb.client.model.Updates.combine
import com.mongodb.client.model.Updates.inc
import com.mongodb.client.model.Updates.set
import com.mongodb.client.model.Updates.setOnInsert
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.bhargav.jansho.server.db.CustomerDoc
import org.bhargav.jansho.server.db.MongoApp
import org.bhargav.jansho.server.db.OrderDoc
import org.bhargav.jansho.server.storage.AssetJanitor
import org.bhargav.jansho.server.dto.CampaignDto
import org.bhargav.jansho.server.dto.CampaignWriteDto
import org.bhargav.jansho.server.dto.DropoffDto
import org.bhargav.jansho.server.dto.EngageAdminDto
import org.bhargav.jansho.server.dto.EngageAnalyticsDto
import org.bhargav.jansho.server.dto.EngageJourneyDto
import org.bhargav.jansho.server.dto.JourneyPointDto
import org.bhargav.jansho.server.dto.JourneyRowDto
import org.bhargav.jansho.server.dto.EngageFlashDto
import org.bhargav.jansho.server.dto.EngageSettingsDto
import org.bhargav.jansho.server.dto.EngageTouchBody
import org.bhargav.jansho.server.dto.FlashAdminDto
import org.bhargav.jansho.server.dto.FlashWriteDto
import org.bhargav.jansho.server.dto.ScreenStatDto
import org.bson.Document
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

private val ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
private val APPS = setOf("POS", "USER", "DELIVERY")
private val ACTIONS = setOf(
    "home", "cart", "orders", "checkout", "shop", "offers", "onboard",
    "reports", "inventory", "online", "earnings", "credit",
)
private val AUDIENCES = setOf(
    "ALL", "OPEN_CART", "TOP_PRODUCT", "RECENT_ORDER", "INACTIVE", "SHOP_VISIT", "ONBOARDING",
)
private const val SETTINGS_ID = "default"
private const val MAX_TITLE = 80
private const val MAX_BODY = 280
private const val ORDER_SAMPLE = 8_000

@Serializable
private data class SettingsDoc(
    @SerialName("_id") val id: String = SETTINGS_ID,
    val abandonedCartEnabled: Boolean = true,
    val abandonedCartDelayMinutes: Int = 60,
    val onboardingNudgeEnabled: Boolean = true,
    val onboardingNudgeDelayMinutes: Int = 60,
    val maintenanceEnabled: Boolean = false,
    val maintenanceMessage: String = "",
)

@Serializable
private data class CartSnapDoc(
    @SerialName("_id") val userId: String,
    val shopId: String = "",
    val itemCount: Int = 0,
    val hint: String = "",
    val updatedAt: Long = 0,
    val nudgedAt: Long = 0,
    val open: Boolean = false,
)

@Serializable
private data class OnboardDoc(
    @SerialName("_id") val id: String,
    val principalId: String? = null,
    val deviceId: String? = null,
    val app: String = "USER",
    val step: String = "",
    val updatedAt: Long = 0,
    val completed: Boolean = false,
    val nudgedAt: Long = 0,
)

@Serializable
private data class PresenceDoc(
    @SerialName("_id") val id: String,
    val userId: String,
    val app: String,
    val screen: String,
    val at: Long,
    val exited: Boolean = false,
)

@Serializable
private data class CampaignDoc(
    @SerialName("_id") val id: String,
    val title: String,
    val body: String,
    val imageUrl: String = "",
    val audience: String = "ALL",
    val productName: String = "",
    val action: String = "home",
    val shopId: String = "",
    val runAt: Long = 0,
    val status: String = "SCHEDULED",
    val sentCount: Int = 0,
    val createdAt: Long = 0,
)

@Serializable
private data class FlashDoc(
    @SerialName("_id") val id: String,
    val title: String,
    val body: String,
    val action: String = "home",
    val shopId: String = "",
    val imageUrl: String = "",
    val app: String = "USER",
    val maxShows: Int = 3,
    val cooldownHours: Int = 24,
    val startsAt: Long = 0,
    val endsAt: Long = 0,
    val enabled: Boolean = true,
)

@Serializable
private data class ImpressionDoc(
    @SerialName("_id") val id: String,
    val count: Int = 0,
    val lastShownAt: Long = 0,
)

@Serializable
private data class JourneyDoc(
    @SerialName("_id") val id: String,
    val userId: String,
    val app: String,
    val screen: String,
    val shopId: String = "",
    val pincode: String = "",
    val at: Long,
    val exited: Boolean = false,
)

/**
 * Retention signals: abandoned carts, unfinished onboarding, screen visits, campaigns, and flashes.
 * Screen totals are counters (one row per day/app/screen), so the master tab stays a small indexed read.
 */
class EngagementService(
    mongo: MongoApp,
    private val push: PushService,
    private val assetJanitor: AssetJanitor,
) {
    private val settingsCol = mongo.db.getCollection<SettingsDoc>("engage_settings")
    private val carts = mongo.db.getCollection<CartSnapDoc>("engage_carts")
    private val onboarding = mongo.db.getCollection<OnboardDoc>("engage_onboarding")
    private val presence = mongo.db.getCollection<PresenceDoc>("engage_presence")
    private val stats = mongo.db.getCollection<Document>("engage_screen_stats")
    private val campaigns = mongo.db.getCollection<CampaignDoc>("engage_campaigns")
    private val flashes = mongo.db.getCollection<FlashDoc>("engage_flashes")
    private val impressions = mongo.db.getCollection<ImpressionDoc>("engage_impressions")
    private val journey = mongo.db.getCollection<JourneyDoc>("engage_journey")
    private val orders = mongo.db.getCollection<OrderDoc>("orders")
    private val customers = mongo.db.getCollection<CustomerDoc>("customers")

    init {
        runCatching {
            stats.createIndex(Indexes.ascending("day"))
            presence.createIndex(Indexes.descending("at"))
            journey.createIndex(Indexes.descending("at"))
            journey.createIndex(Indexes.ascending("shopId"))
            journey.createIndex(Indexes.ascending("pincode"))
            carts.createIndex(Indexes.ascending("open"))
            onboarding.createIndex(Indexes.ascending("completed"))
            campaigns.createIndex(Indexes.ascending("status"))
        }
    }

    fun maintenance(): Pair<Boolean, String> {
        val row = settings()
        return row.maintenanceEnabled to row.maintenanceMessage
    }

    fun admin(days: Int): EngageAdminDto {
        val window = days.coerceIn(1, 90)
        return EngageAdminDto(
            settings = settings().toDto(),
            analytics = analytics(window),
            campaigns = campaigns.find().sort(Sorts.descending("createdAt")).limit(40).toList().map { it.toDto() },
            flashes = flashes.find().sort(Sorts.descending("startsAt")).limit(40).toList().map { it.toAdmin() },
        )
    }

    fun saveSettings(body: EngageSettingsDto) {
        val message = body.maintenanceMessage.trim().take(MAX_BODY)
        settingsCol.replaceOne(
            eq("_id", SETTINGS_ID),
            SettingsDoc(
                abandonedCartEnabled = body.abandonedCartEnabled,
                abandonedCartDelayMinutes = body.abandonedCartDelayMinutes.coerceIn(5, 10_080),
                onboardingNudgeEnabled = body.onboardingNudgeEnabled,
                onboardingNudgeDelayMinutes = body.onboardingNudgeDelayMinutes.coerceIn(5, 10_080),
                maintenanceEnabled = body.maintenanceEnabled,
                maintenanceMessage = message,
            ),
            com.mongodb.client.model.ReplaceOptions().upsert(true),
        )
    }

    fun record(principalId: String?, body: EngageTouchBody) {
        val app = body.app.uppercase().takeIf { it in APPS } ?: return
        val now = System.currentTimeMillis()
        val device = body.deviceId.trim().take(64).ifBlank { null }
        when (body.kind) {
            "cart" -> if (!principalId.isNullOrBlank()) recordCart(principalId, body, now)
            "onboard" -> recordOnboard(principalId, device, app, body, now)
            else -> if (body.screen.isNotBlank()) recordScreen(principalId, device, app, body, now)
        }
    }

    fun boot(userId: String, app: String): List<EngageFlashDto> {
        val now = System.currentTimeMillis()
        val wanted = app.uppercase()
        return flashes.find(eq("enabled", true)).limit(30).toList()
            .asSequence()
            .filter { it.app == "ALL" || it.app == wanted }
            .filter { now in it.startsAt..it.endsAt }
            .filter { canShow(it, userId, now) }
            .sortedByDescending { it.startsAt }
            .take(3)
            .map {
                EngageFlashDto(
                    id = it.id,
                    title = it.title,
                    body = it.body,
                    action = it.action,
                    shopId = it.shopId,
                    imageUrl = it.imageUrl,
                )
            }
            .toList()
    }

    fun markShown(userId: String, flashId: String) {
        if (flashId.isBlank()) return
        val id = "$flashId|$userId"
        impressions.updateOne(
            eq("_id", id),
            combine(inc("count", 1), set("lastShownAt", System.currentTimeMillis())),
            UpdateOptions().upsert(true),
        )
    }

    fun saveCampaign(body: CampaignWriteDto): CampaignDto {
        val title = body.title.trim().take(MAX_TITLE)
        val text = body.body.trim().take(MAX_BODY)
        require(title.isNotBlank() && text.isNotBlank()) { "Title and message are required" }
        val audience = body.audience.takeIf { it in AUDIENCES } ?: "ALL"
        if (audience == "TOP_PRODUCT") require(body.productName.isNotBlank()) { "Product name is required" }
        val now = System.currentTimeMillis()
        val doc = CampaignDoc(
            id = UUID.randomUUID().toString(),
            title = title,
            body = text,
            imageUrl = httpsOrBlank(body.imageUrl),
            audience = audience,
            productName = body.productName.trim().take(80),
            action = body.action.takeIf { it in ACTIONS } ?: "home",
            shopId = body.shopId.trim().take(64),
            runAt = now + body.runInMinutes.coerceIn(0, 10_080) * 60_000L,
            status = "SCHEDULED",
            createdAt = now,
        )
        campaigns.insertOne(doc)
        return doc.toDto()
    }

    fun runCampaign(id: String): Int {
        val doc = campaigns.find(eq("_id", id)).firstOrNull() ?: error("Campaign not found")
        return deliver(doc)
    }

    fun saveFlash(body: FlashWriteDto): FlashAdminDto {
        val title = body.title.trim().take(MAX_TITLE)
        val text = body.body.trim().take(MAX_BODY)
        require(title.isNotBlank() && text.isNotBlank()) { "Title and message are required" }
        val now = System.currentTimeMillis()
        val start = now + body.startInHours.coerceIn(0, 24 * 30) * 3_600_000L
        val end = start + body.durationDays.coerceIn(1, 90) * 86_400_000L
        val doc = FlashDoc(
            id = body.id.trim().ifBlank { UUID.randomUUID().toString() },
            title = title,
            body = text,
            action = body.action.takeIf { it in ACTIONS } ?: "home",
            shopId = body.shopId.trim().take(64),
            imageUrl = httpsOrBlank(body.imageUrl),
            app = body.app.uppercase().takeIf { it in APPS || it == "ALL" } ?: "USER",
            maxShows = body.maxShows.coerceIn(1, 50),
            cooldownHours = body.cooldownHours.coerceIn(0, 24 * 30),
            startsAt = start,
            endsAt = end,
            enabled = body.enabled,
        )
        val previous = flashes.find(eq("_id", doc.id)).firstOrNull()?.imageUrl
        flashes.replaceOne(eq("_id", doc.id), doc, com.mongodb.client.model.ReplaceOptions().upsert(true))
        assetJanitor.retire(listOf(previous), listOf(doc.imageUrl))
        return doc.toAdmin()
    }

    fun sweep() {
        val row = settings()
        val now = System.currentTimeMillis()
        if (row.abandonedCartEnabled) nudgeCarts(row.abandonedCartDelayMinutes, now)
        if (row.onboardingNudgeEnabled) nudgeOnboarding(row.onboardingNudgeDelayMinutes, now)
        campaigns.find(and(eq("status", "SCHEDULED"), lt("runAt", now + 1))).limit(5).toList().forEach { deliver(it) }
    }

    private fun recordCart(userId: String, body: EngageTouchBody, now: Long) {
        val existing = carts.find(eq("_id", userId)).firstOrNull()
        if (body.itemCount <= 0 || body.shopId.isBlank()) {
            if (existing != null) carts.replaceOne(eq("_id", userId), existing.copy(open = false, itemCount = 0, updatedAt = now))
            return
        }
        val changed = existing == null || existing.shopId != body.shopId || existing.itemCount != body.itemCount || existing.hint != body.hint
        carts.replaceOne(
            eq("_id", userId),
            CartSnapDoc(
                userId = userId,
                shopId = body.shopId.trim().take(64),
                itemCount = body.itemCount.coerceIn(0, 500),
                hint = body.hint.trim().take(80),
                updatedAt = if (changed || existing == null) now else existing.updatedAt,
                nudgedAt = if (changed || existing == null) 0 else existing.nudgedAt,
                open = true,
            ),
            com.mongodb.client.model.ReplaceOptions().upsert(true),
        )
    }

    private fun recordOnboard(principalId: String?, deviceId: String?, app: String, body: EngageTouchBody, now: Long) {
        val id = principalId ?: deviceId?.let { "d:$it" } ?: return
        val existing = onboarding.find(eq("_id", id)).firstOrNull()
        val step = body.step.trim().take(32)
        val changed = existing == null || existing.step != step || existing.completed != body.completed
        onboarding.replaceOne(
            eq("_id", id),
            OnboardDoc(
                id = id,
                principalId = principalId,
                deviceId = deviceId,
                app = app,
                step = step,
                updatedAt = if (changed || existing == null) now else existing.updatedAt,
                completed = body.completed,
                nudgedAt = if ((changed && !body.completed) || existing == null) 0 else existing.nudgedAt,
            ),
            com.mongodb.client.model.ReplaceOptions().upsert(true),
        )
    }

    private fun recordScreen(principalId: String?, deviceId: String?, app: String, body: EngageTouchBody, now: Long) {
        val userId = principalId ?: deviceId ?: return
        val screen = body.screen.trim().take(48)
        val day = dayKey(now)
        val statId = "$day|$app|$screen"
        stats.updateOne(
            eq("_id", statId),
            combine(
                setOnInsert("day", day),
                setOnInsert("app", app),
                setOnInsert("screen", screen),
                inc(if (body.exit) "exits" else "views", 1),
            ),
            UpdateOptions().upsert(true),
        )
        val presenceId = "$app|$userId"
        val current = presence.find(eq("_id", presenceId)).firstOrNull()
        presence.replaceOne(
            eq("_id", presenceId),
            PresenceDoc(
                id = presenceId,
                userId = userId,
                app = app,
                screen = if (body.exit) current?.screen ?: screen else screen,
                at = now,
                exited = body.exit,
            ),
            com.mongodb.client.model.ReplaceOptions().upsert(true),
        )
        runCatching {
            journey.insertOne(
                JourneyDoc(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    app = app,
                    screen = screen,
                    shopId = body.shopId.trim().take(64),
                    pincode = body.pincode.filter { it.isDigit() }.take(6),
                    at = now,
                    exited = body.exit,
                ),
            )
        }
    }

    fun journey(days: Int, shopId: String, pincode: String, page: Int, size: Int): EngageJourneyDto {
        val window = days.coerceIn(1, 90)
        val from = System.currentTimeMillis() - (window - 1) * 86_400_000L
        val parts = mutableListOf(gte("at", from))
        val shop = shopId.trim()
        val pin = pincode.filter { it.isDigit() }.take(6)
        if (shop.isNotEmpty()) parts += eq("shopId", shop)
        if (pin.isNotEmpty()) parts += eq("pincode", pin)
        val filter = and(parts)
        val pageSize = size.coerceIn(5, 20)
        val pageIndex = page.coerceAtLeast(0)
        val total = journey.countDocuments(filter).toInt()
        val sample = journey.find(filter).sort(Sorts.descending("at")).limit(4_000).toList()
        val byDay = LinkedHashMap<String, JourneyPointDto>()
        val byScreen = HashMap<String, ScreenStatDto>()
        sample.forEach { row ->
            val day = dayKey(row.at)
            val prev = byDay[day]
            byDay[day] = if (row.exited) {
                JourneyPointDto(day, prev?.views ?: 0, (prev?.exits ?: 0) + 1)
            } else {
                JourneyPointDto(day, (prev?.views ?: 0) + 1, prev?.exits ?: 0)
            }
            val key = "${row.app}|${row.screen}"
            val stat = byScreen[key]
            byScreen[key] = ScreenStatDto(
                app = row.app,
                screen = row.screen,
                views = (stat?.views ?: 0) + if (row.exited) 0 else 1,
                exits = (stat?.exits ?: 0) + if (row.exited) 1 else 0,
            )
        }
        val rows = sample.drop(pageIndex * pageSize).take(pageSize).map {
            JourneyRowDto(it.at, it.app, it.screen, it.userId, it.shopId, it.pincode, it.exited)
        }
        return EngageJourneyDto(
            points = byDay.values.sortedBy { it.day },
            screens = byScreen.values.sortedByDescending { it.views }.take(8),
            rows = rows,
            page = pageIndex,
            total = total,
        )
    }

    private fun nudgeCarts(delayMinutes: Int, now: Long) {
        val cutoff = now - delayMinutes * 60_000L
        carts.find(and(eq("open", true), lt("updatedAt", cutoff))).limit(80).toList()
            .filter { it.nudgedAt < it.updatedAt }
            .forEach { snap ->
                carts.updateOne(eq("_id", snap.userId), set("nudgedAt", now))
                push.engagement(
                    filter = eq("principalId", snap.userId),
                    kind = "CART_NUDGE",
                    key = "cart:${snap.userId}:${snap.updatedAt}",
                    title = "Still thinking it over?",
                    body = "You left items in your cart. Open it and finish the order — it only takes a moment.",
                    target = "cart",
                    refId = snap.shopId,
                    imageUrl = "",
                )
            }
    }

    private fun nudgeOnboarding(delayMinutes: Int, now: Long) {
        val cutoff = now - delayMinutes * 60_000L
        onboarding.find(and(eq("completed", false), lt("updatedAt", cutoff))).limit(80).toList()
            .filter { it.app != "POS" && it.nudgedAt < it.updatedAt }
            .forEach { row ->
                onboarding.updateOne(eq("_id", row.id), set("nudgedAt", now))
                val filter = when {
                    !row.principalId.isNullOrBlank() -> eq("principalId", row.principalId)
                    !row.deviceId.isNullOrBlank() -> eq("deviceId", row.deviceId)
                    else -> return@forEach
                }
                push.engagement(
                    filter = filter,
                    kind = "ONBOARD_NUDGE",
                    key = "onboard:${row.id}:${row.updatedAt}",
                    title = "Finish setting up",
                    body = "Your account is almost ready. Complete the remaining step so you can start ordering.",
                    target = "onboard",
                    refId = "",
                    imageUrl = "",
                )
            }
        val recent = now - 14L * 86_400_000L
        customers.find(and(eq("name", ""), gte("joinedAt", recent), lt("joinedAt", cutoff))).limit(40).toList()
            .forEach { customer ->
                val existing = onboarding.find(eq("_id", customer.id)).firstOrNull()
                if (existing?.completed == true || (existing != null && existing.nudgedAt >= existing.updatedAt && existing.updatedAt > 0)) return@forEach
                onboarding.replaceOne(
                    eq("_id", customer.id),
                    OnboardDoc(customer.id, customer.id, null, "USER", "name", customer.joinedAt, false, now),
                    com.mongodb.client.model.ReplaceOptions().upsert(true),
                )
                push.engagement(
                    filter = eq("principalId", customer.id),
                    kind = "ONBOARD_NUDGE",
                    key = "onboard:${customer.id}",
                    title = "Finish setting up",
                    body = "Your account is almost ready. Complete the remaining step so you can start ordering.",
                    target = "onboard",
                    refId = "",
                    imageUrl = "",
                )
            }
    }

    private fun deliver(doc: CampaignDoc): Int {
        val ids = audienceIds(doc)
        if (ids != null && ids.isEmpty()) {
            campaigns.updateOne(eq("_id", doc.id), combine(set("status", "SENT"), set("sentCount", 0)))
            return 0
        }
        var sent = 0
        val chunks = ids?.chunked(300) ?: listOf(null)
        chunks.forEach { chunk ->
            val filter = if (chunk == null) {
                `in`("role", listOf("CUSTOMER", "USER"))
            } else {
                and(`in`("role", listOf("CUSTOMER", "USER")), `in`("principalId", chunk))
            }
            sent += push.engagement(
                filter = filter,
                kind = "CAMPAIGN",
                key = "campaign:${doc.id}",
                title = doc.title,
                body = doc.body,
                target = doc.action,
                refId = doc.shopId,
                imageUrl = doc.imageUrl,
            )
        }
        campaigns.updateOne(eq("_id", doc.id), combine(set("status", "SENT"), set("sentCount", sent)))
        return sent
    }

    /** Null means every customer device. An empty list means nobody matched. */
    private fun audienceIds(doc: CampaignDoc): List<String>? {
        val now = System.currentTimeMillis()
        val week = now - 7L * 86_400_000L
        val twoWeeks = now - 14L * 86_400_000L
        return when (doc.audience) {
            "OPEN_CART" -> carts.find(eq("open", true)).limit(2_000).toList().map { it.userId }
            "TOP_PRODUCT" -> buyersOf(doc.productName)
            "RECENT_ORDER" -> orders.find(and(ne("customerId", null), gte("createdAt", twoWeeks)))
                .sort(Sorts.descending("createdAt")).limit(3_000).toList()
                .mapNotNull { it.customerId }.distinct()
            "INACTIVE" -> presence.find(and(eq("app", "USER"), lt("at", week))).limit(2_000).toList().map { it.userId }
            "SHOP_VISIT" -> journey.find(and(eq("screen", "shop"), gte("at", week))).limit(3_000).toList()
                .map { it.userId }.distinct()
            "ONBOARDING" -> onboarding.find(eq("completed", false)).limit(2_000).toList().mapNotNull { it.principalId }
            else -> null
        }
    }

    /** Customers whose most-bought item name contains [query], from the latest orders only. */
    private fun buyersOf(query: String): List<String> {
        val needle = query.trim()
        if (needle.isBlank()) return emptyList()
        val totals = HashMap<String, HashMap<String, Double>>()
        orders.find(ne("customerId", null)).sort(Sorts.descending("createdAt")).limit(ORDER_SAMPLE).forEach { order ->
            val customer = order.customerId ?: return@forEach
            if (order.status == "CANCELLED" || order.status == "REJECTED") return@forEach
            val bucket = totals.getOrPut(customer) { HashMap() }
            order.items.forEach { item ->
                if (item.productName.isBlank()) return@forEach
                bucket[item.productName] = (bucket[item.productName] ?: 0.0) + item.quantity
            }
        }
        return totals.mapNotNull { (customer, products) ->
            val top = products.maxByOrNull { it.value }?.key ?: return@mapNotNull null
            customer.takeIf { top.contains(needle, ignoreCase = true) }
        }
    }

    private fun canShow(flash: FlashDoc, userId: String, now: Long): Boolean {
        val seen = impressions.find(eq("_id", "${flash.id}|$userId")).firstOrNull() ?: return true
        if (seen.count >= flash.maxShows) return false
        val wait = flash.cooldownHours * 3_600_000L
        return wait <= 0 || now - seen.lastShownAt >= wait
    }

    private fun analytics(days: Int): EngageAnalyticsDto {
        val from = dayKey(System.currentTimeMillis() - (days - 1) * 86_400_000L)
        val grouped = HashMap<String, ScreenStatDto>()
        stats.find(gte("day", from)).limit(2_000).forEach { doc ->
            val app = doc.getString("app") ?: return@forEach
            val screen = doc.getString("screen") ?: return@forEach
            val key = "$app|$screen"
            val prev = grouped[key]
            grouped[key] = ScreenStatDto(
                app = app,
                screen = screen,
                views = (prev?.views ?: 0) + doc.long("views"),
                exits = (prev?.exits ?: 0) + doc.long("exits"),
            )
        }
        val screens = grouped.values.sortedByDescending { it.views }.take(40)
        val top = screens.filter { it.views >= 5 }.maxByOrNull { it.exits.toDouble() / it.views }
        val start = startOfToday()
        val dropoffs = presence.find(eq("exited", true)).sort(Sorts.descending("at")).limit(80).toList().map {
            DropoffDto(it.app, it.userId, it.screen, it.at)
        }
        return EngageAnalyticsDto(
            screens = screens,
            dropoffs = dropoffs,
            activeToday = presence.countDocuments(gte("at", start)).toInt(),
            openCarts = carts.countDocuments(eq("open", true)).toInt(),
            onboardingOpen = onboarding.countDocuments(eq("completed", false)).toInt(),
            cartNudges = carts.countDocuments(gte("nudgedAt", start)).toInt(),
            topExitScreen = top?.let { "${it.app} · ${it.screen}" } ?: "",
            topExitRate = top?.let { (it.exits * 100 / it.views).toInt() } ?: 0,
        )
    }

    private fun settings(): SettingsDoc = settingsCol.find(eq("_id", SETTINGS_ID)).firstOrNull() ?: SettingsDoc()

    private fun dayKey(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZONE).toLocalDate().toString()

    private fun startOfToday(): Long = Instant.now().atZone(ZONE).toLocalDate().atStartOfDay(ZONE).toInstant().toEpochMilli()

    private fun httpsOrBlank(raw: String): String = raw.trim().take(500).takeIf { it.startsWith("https://") } ?: ""

    private fun Document.long(key: String): Long = (get(key) as? Number)?.toLong() ?: 0L

    private fun SettingsDoc.toDto() = EngageSettingsDto(
        abandonedCartEnabled, abandonedCartDelayMinutes, onboardingNudgeEnabled,
        onboardingNudgeDelayMinutes, maintenanceEnabled, maintenanceMessage,
    )

    private fun CampaignDoc.toDto() = CampaignDto(
        id, title, body, imageUrl, audience, productName, action, shopId, runAt, status, sentCount,
    )

    private fun FlashDoc.toAdmin() = FlashAdminDto(
        id, title, body, action, shopId, imageUrl, app, maxShows, cooldownHours, startsAt, endsAt, enabled,
    )
}
