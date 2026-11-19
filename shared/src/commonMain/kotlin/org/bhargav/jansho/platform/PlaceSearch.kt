package org.bhargav.jansho.platform

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import io.ktor.serialization.kotlinx.json.json
import org.bhargav.jansho.api.createPlatformHttpClient
import org.bhargav.jansho.api.installJanshoHttpLogging
import org.bhargav.jansho.api.shouldInstallHttpLogging
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.util.generateId

data class PlacePrediction(
    val placeId: String,
    val description: String,
)

data class PlaceDetails(
    val formattedAddress: String,
    val locality: String,
    val lat: Double,
    val lng: Double,
    val street: String = "",
    val city: String = "",
    val state: String = "",
    val pin: String = "",
    val country: String = "",
)

/** Street, locality, city, state PIN, country — the order used on Indian addresses. */
fun indianPostalLine(
    street: String,
    locality: String,
    city: String,
    state: String,
    pin: String,
    country: String,
): String {
    val area = listOf(locality, city).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val region = listOf(state.trim(), pin.filter(Char::isDigit).take(AppConstants.ShopRegistration.ZIP_LENGTH))
        .filter { it.isNotEmpty() }
        .joinToString(" ")
    val parts = (listOf(street.trim()) + area + listOf(region)).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return ""
    val nation = country.trim().ifBlank { AppConstants.ShopRegistration.DEFAULT_COUNTRY }
    return (parts + nation).joinToString(", ")
}

fun PlaceDetails.postalAddress(): String =
    indianPostalLine(street, locality, city, state, pin, country).ifBlank { formattedAddress }

internal fun indianPlace(
    street: String,
    locality: String,
    city: String,
    state: String,
    pin: String,
    country: String,
    lat: Double,
    lng: Double,
    formattedFallback: String = "",
): PlaceDetails? {
    val nation = when (country.trim().uppercase()) {
        "", "IN" -> AppConstants.ShopRegistration.DEFAULT_COUNTRY
        else -> country.trim()
    }
    val code = pin.filter(Char::isDigit).take(AppConstants.ShopRegistration.ZIP_LENGTH)
    val line = indianPostalLine(street, locality, city, state, code, nation)
    if (line.isBlank() && formattedFallback.isBlank()) return null
    return PlaceDetails(
        formattedAddress = line.ifBlank { formattedFallback },
        locality = locality.ifBlank { city },
        lat = lat,
        lng = lng,
        street = street.trim(),
        city = city.trim(),
        state = state.trim(),
        pin = code,
        country = nation,
    )
}

/**
 * Google Places session: autocomplete keystrokes + the final details lookup share one token so
 * Google bills them as a single session. Reset after details are fetched.
 */
private var placesSessionToken: String? = null

private fun sessionToken(): String = placesSessionToken ?: generateId("ps").also { placesSessionToken = it }

private const val GOOGLE_OK = "OK"

/** Google Places Autocomplete, restricted to India. */
suspend fun searchPlaces(query: String): List<PlacePrediction> {
    if (query.isBlank()) return emptyList()
    val client = placesHttpClient()
    return try {
        val body = runCatching {
            client.get(AppConstants.GOOGLE_PLACES_AUTOCOMPLETE_URL) {
                googleCall("in")
                parameter("input", query)
                parameter("components", "country:in")
                parameter("sessiontoken", sessionToken())
            }.body<PlacesAutocompleteResponse>()
        }.getOrNull()
        if (body?.status == GOOGLE_OK) body.predictions.map { PlacePrediction(it.placeId, it.description) } else emptyList()
    } catch (_: Throwable) {
        emptyList()
    } finally {
        client.close()
    }
}

suspend fun fetchPlaceDetails(placeId: String): PlaceDetails? {
    val client = placesHttpClient()
    return try {
        val body = client.get(AppConstants.GOOGLE_PLACES_DETAILS_URL) {
            googleCall("in")
            parameter("place_id", placeId)
            parameter("fields", "formatted_address,geometry,address_components,name")
            parameter("sessiontoken", sessionToken())
        }.body<PlacesDetailsResponse>()
        placesSessionToken = null
        if (body.status != "OK") return null
        val result = body.result ?: return null
        val loc = result.geometry?.location ?: return null
        placeFromComponents(
            result.addressComponents,
            result.formattedAddress.ifBlank { result.name.orEmpty() },
            loc.lat,
            loc.lng,
        )
    } catch (_: Throwable) {
        null
    } finally {
        client.close()
    }
}

suspend fun geocodeAddress(query: String): PlaceDetails? {
    if (query.isBlank()) return null
    val client = placesHttpClient()
    return try {
        val body = runCatching {
            client.get(AppConstants.GOOGLE_GEOCODE_URL) {
                googleCall("IN")
                parameter("address", query)
                parameter("components", "country:IN")
            }.body<GeocodeResponse>()
        }.getOrNull()
        body?.results?.firstOrNull()?.takeIf { body.status == GOOGLE_OK }?.let { result ->
            val loc = result.geometry?.location ?: return null
            placeFromComponents(result.addressComponents, result.formattedAddress.ifBlank { query }, loc.lat, loc.lng)
        }
    } catch (_: Throwable) {
        null
    } finally {
        client.close()
    }
}

suspend fun reverseGeocode(lat: Double, lng: Double): PlaceDetails? {
    platformReverseGeocode(lat, lng)?.let { return it }
    val client = placesHttpClient()
    return try {
        val body = runCatching {
            client.get(AppConstants.GOOGLE_GEOCODE_URL) {
                googleCall("in")
                parameter("latlng", "$lat,$lng")
            }.body<GeocodeResponse>()
        }.getOrNull()
        body?.results?.firstOrNull()?.takeIf { body.status == GOOGLE_OK }?.let { result ->
            placeFromComponents(result.addressComponents, result.formattedAddress, lat, lng)
        }
    } catch (_: Throwable) {
        null
    } finally {
        client.close()
    }
}

private fun io.ktor.client.request.HttpRequestBuilder.googleCall(region: String) {
    parameter("key", AppConstants.GOOGLE_MAPS_API_KEY)
    parameter("language", "en")
    parameter("region", region)
    googleApiHeaders().forEach { (name, value) -> header(name, value) }
}

private fun placeFromComponents(
    components: List<PlaceAddressComponent>,
    formatted: String,
    lat: Double,
    lng: Double,
): PlaceDetails? {
    fun part(type: String) = components.firstOrNull { type in it.types }?.longName.orEmpty()
    val street = listOf(part("street_number"), part("route")).filter { it.isNotBlank() }.joinToString(" ")
    val area = part("sublocality_level_1").ifBlank { part("sublocality") }.ifBlank { part("neighborhood") }
    val city = part("locality").ifBlank { part("administrative_area_level_3") }
        .ifBlank { part("administrative_area_level_2") }
    return indianPlace(
        street = street.ifBlank { formatted.substringBefore(",").takeIf { components.isEmpty() }.orEmpty() },
        locality = area,
        city = city,
        state = part("administrative_area_level_1"),
        pin = part("postal_code"),
        country = part("country"),
        lat = lat,
        lng = lng,
        formattedFallback = formatted,
    )
}

private fun placesHttpClient(): HttpClient = createPlatformHttpClient().config {
    install(HttpTimeout) {
        connectTimeoutMillis = AppConstants.HTTP_EXTERNAL_TIMEOUT_MS
        requestTimeoutMillis = AppConstants.HTTP_EXTERNAL_TIMEOUT_MS
        socketTimeoutMillis = AppConstants.HTTP_EXTERNAL_TIMEOUT_MS
    }
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; isLenient = true })
    }
    if (shouldInstallHttpLogging()) {
        install(Logging) { installJanshoHttpLogging() }
    }
}

/** Device geocoder. Null when this platform has none, so the Google lookup is used. */
expect suspend fun platformReverseGeocode(lat: Double, lng: Double): PlaceDetails?

/** Package and certificate headers so an Android-restricted Maps key can call Geocoding. */
expect fun googleApiHeaders(): Map<String, String>

@Serializable
private data class PlacesAutocompleteResponse(
    val status: String = "",
    val predictions: List<PlacePredictionDto> = emptyList(),
)

@Serializable
private data class PlacePredictionDto(
    val description: String = "",
    @SerialName("place_id") val placeId: String = "",
)

@Serializable
private data class PlacesDetailsResponse(
    val status: String = "",
    val result: PlaceDetailsResult? = null,
)

@Serializable
private data class PlaceDetailsResult(
    val name: String? = null,
    @SerialName("formatted_address") val formattedAddress: String = "",
    val geometry: PlaceGeometry? = null,
    @SerialName("address_components") val addressComponents: List<PlaceAddressComponent> = emptyList(),
)

@Serializable
private data class GeocodeResponse(
    val status: String = "",
    val results: List<GeocodeResult> = emptyList(),
)

@Serializable
private data class GeocodeResult(
    @SerialName("formatted_address") val formattedAddress: String = "",
    val geometry: PlaceGeometry? = null,
    @SerialName("address_components") val addressComponents: List<PlaceAddressComponent> = emptyList(),
)

@Serializable
private data class PlaceGeometry(
    val location: PlaceLatLng? = null,
)

@Serializable
private data class PlaceLatLng(
    val lat: Double = 0.0,
    val lng: Double = 0.0,
)

@Serializable
private data class PlaceAddressComponent(
    @SerialName("long_name") val longName: String = "",
    val types: List<String> = emptyList(),
)