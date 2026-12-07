package org.bhargav.jansho.notification

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.data.local.SessionStore
import org.bhargav.jansho.data.remote.createPlatformHttpClient
import org.bhargav.jansho.domain.model.MarketplaceShop
import org.bhargav.jansho.domain.model.Product
import org.bhargav.jansho.engagement.shopRef
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.weather_cold_title
import org.bhargav.jansho.generated.resources.weather_hot_title
import org.bhargav.jansho.generated.resources.weather_items_body
import org.bhargav.jansho.generated.resources.weather_kind_cold
import org.bhargav.jansho.generated.resources.weather_kind_hot
import org.bhargav.jansho.generated.resources.weather_kind_rain
import org.bhargav.jansho.generated.resources.weather_plain_body
import org.bhargav.jansho.generated.resources.weather_rain_title
import org.bhargav.jansho.generated.resources.weather_shop_body
import org.bhargav.jansho.generated.resources.weather_shop_title
import org.bhargav.jansho.util.AppClock
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.util.generateId
import org.jetbrains.compose.resources.getString

/**
 * One weather read per several hours, using the saved delivery address (no GPS).
 * Notifies at most once per condition per day, and only when offer alerts are on.
 */
class WeatherAdvisor(
    private val store: SessionStore,
    private val preferences: AppPreferences,
    private val gateway: NotificationGateway,
) {
    suspend fun maybeNotify() {
        if (!preferences.getUserSettings().notifyOffers) return
        val now = AppClock.nowMillis()
        val last = store.getString(AppConstants.Prefs.WEATHER_CHECKED_AT)?.toLongOrNull() ?: 0L
        if (now - last < AppConstants.Weather.CHECK_INTERVAL_MS) return
        val point = preferences.getCachedCustomerProfile()?.location ?: return
        if (point.lat == 0.0 && point.lng == 0.0) return
        val snapshot = fetch(point.lat, point.lng)
        store.putStrings(mapOf(AppConstants.Prefs.WEATHER_CHECKED_AT to now.toString()))
        if (snapshot == null) return
        val kind = classify(snapshot.code, snapshot.tempC) ?: return
        val day = now / org.bhargav.jansho.util.MILLIS_PER_DAY
        val stamp = "$day|$kind"
        if (store.getString(AppConstants.Prefs.WEATHER_NOTIFIED) == stamp) return
        val cache = readCache()
        val cart = preferences.getSavedCart()
        val items = cache.items.filter { matches(it.name, kind) }.ifEmpty {
            cart?.lines.orEmpty().mapNotNull { line ->
                val product = line.product
                val name = product.name.ifBlank { product.nameHi }
                if (!matches(name, kind)) null else WeatherItem(name, product.primaryImageUrl.orEmpty())
            }
        }
        val shopId = cache.shopId.ifBlank { cart?.shopId.orEmpty() }
        val shopName = cache.shopName.ifBlank { cart?.shopName.orEmpty() }
        val lead = items.firstOrNull()
        val shown = if (shopId.isNotBlank() && shopName.isNotBlank() && lead != null) {
            shopNotice(kind, lead, shopId, shopName, cache.shopImage)
        } else {
            genericNotice(kind, items)
        }
        gateway.show(shown)
        store.putStrings(mapOf(AppConstants.Prefs.WEATHER_NOTIFIED to stamp))
    }

    private suspend fun shopNotice(
        kind: String,
        item: WeatherItem,
        shopId: String,
        shopName: String,
        shopImage: String,
    ): ShopNotification {
        val image = https(item.imageUrl).ifBlank { https(shopImage) }
        return ShopNotification(
            id = generateId("notif"),
            title = getString(Res.string.weather_shop_title, item.name),
            body = getString(Res.string.weather_shop_body, kindLabel(kind), shopName),
            type = AppConstants.Notification.TYPE_WEATHER,
            orderId = shopRef("shop", shopId),
            key = "weather:$kind:$shopId",
            imageUrl = image.ifBlank { null },
        )
    }

    private suspend fun genericNotice(kind: String, items: List<WeatherItem>): ShopNotification {
        val names = items.take(AppConstants.Weather.NAME_LIMIT).joinToString { it.name }
        val title = when (kind) {
            KIND_COLD -> getString(Res.string.weather_cold_title)
            KIND_HOT -> getString(Res.string.weather_hot_title)
            else -> getString(Res.string.weather_rain_title)
        }
        val body = if (names.isBlank()) {
            getString(Res.string.weather_plain_body)
        } else {
            getString(Res.string.weather_items_body, names)
        }
        return ShopNotification(
            id = generateId("notif"),
            title = title,
            body = body,
            type = AppConstants.Notification.TYPE_WEATHER,
            orderId = shopRef("home", null),
            key = "weather:$kind",
        )
    }

    private suspend fun kindLabel(kind: String): String = when (kind) {
        KIND_COLD -> getString(Res.string.weather_kind_cold)
        KIND_HOT -> getString(Res.string.weather_kind_hot)
        else -> getString(Res.string.weather_kind_rain)
    }

    private suspend fun fetch(lat: Double, lng: Double): Snapshot? = runCatching {
        withTimeout(AppConstants.Weather.FETCH_TIMEOUT_MS) {
            val client = createPlatformHttpClient()
            try {
                val url = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$lat&longitude=$lng&current=temperature_2m,weather_code"
                val raw = client.get(url).bodyAsText()
                val parsed = json.decodeFromString(MeteoResponse.serializer(), raw).current
                Snapshot(parsed.temperature, parsed.code)
            } finally {
                client.close()
            }
        }
    }.getOrNull()

    private suspend fun readCache(): WeatherCache =
        store.getString(AppConstants.Prefs.WEATHER_CACHE)?.let { raw ->
            runCatching { json.decodeFromString(WeatherCache.serializer(), raw) }.getOrNull()
        } ?: WeatherCache()

    companion object {
        const val KIND_RAIN = "RAIN"
        const val KIND_COLD = "COLD"
        const val KIND_HOT = "HOT"

        private val json = Json { ignoreUnknownKeys = true }

        /** Fills the weather-only cache from a shop the customer opened. */
        suspend fun remember(store: SessionStore, shop: MarketplaceShop?, products: List<Product>) {
            val previous = store.getString(AppConstants.Prefs.WEATHER_CACHE)?.let { raw ->
                runCatching { json.decodeFromString(WeatherCache.serializer(), raw) }.getOrNull()
            } ?: WeatherCache()
            val fresh = products.mapNotNull { product ->
                val name = product.name.ifBlank { product.nameHi }
                if (!matchesAny(name)) return@mapNotNull null
                WeatherItem(name, product.primaryImageUrl.orEmpty())
            }.distinctBy { it.name.lowercase() }.take(AppConstants.Weather.CACHE_LIMIT)
            val next = previous.copy(
                shopId = shop?.id ?: previous.shopId,
                shopName = shop?.name ?: previous.shopName,
                shopImage = shop?.imageUrl?.let(::https) ?: previous.shopImage,
                items = if (fresh.isEmpty()) previous.items else fresh,
            )
            store.putStrings(mapOf(AppConstants.Prefs.WEATHER_CACHE to json.encodeToString(WeatherCache.serializer(), next)))
        }

        private fun matches(name: String, kind: String): Boolean {
            val text = name.lowercase()
            val words = when (kind) {
                KIND_COLD -> COLD_WORDS
                KIND_HOT -> HOT_WORDS
                else -> RAIN_WORDS
            }
            return words.any { text.contains(it) }
        }

        private fun matchesAny(name: String): Boolean =
            matches(name, KIND_RAIN) || matches(name, KIND_COLD) || matches(name, KIND_HOT)

        private fun classify(code: Int, temp: Double): String? = when {
            code in 51..67 || code in 80..82 || code in 95..99 -> KIND_RAIN
            temp <= AppConstants.Weather.COLD_C -> KIND_COLD
            temp >= AppConstants.Weather.HOT_C -> KIND_HOT
            else -> null
        }

        private fun https(url: String): String = url.takeIf { it.startsWith("https://") }.orEmpty()

        private val RAIN_WORDS = listOf("tea", "chai", "biscuit", "snack", "maggi", "noodle", "milk", "bread", "soup")
        private val COLD_WORDS = listOf("tea", "chai", "soup", "ghee", "honey", "milk")
        private val HOT_WORDS = listOf("juice", "drink", "curd", "dahi", "water", "coconut", "lassi", "soda", "ice")
    }
}

private data class Snapshot(val tempC: Double, val code: Int)

@Serializable
private data class MeteoResponse(val current: MeteoCurrent = MeteoCurrent())

@Serializable
private data class MeteoCurrent(
    @kotlinx.serialization.SerialName("temperature_2m") val temperature: Double = 0.0,
    @kotlinx.serialization.SerialName("weather_code") val code: Int = 0,
)

@Serializable
data class WeatherCache(
    val shopId: String = "",
    val shopName: String = "",
    val shopImage: String = "",
    val items: List<WeatherItem> = emptyList(),
)

@Serializable
data class WeatherItem(
    val name: String,
    val imageUrl: String = "",
)
