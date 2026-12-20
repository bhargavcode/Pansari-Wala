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

private val osmPlaceCache = mutableMapOf<String, PlaceDetails>()

/** Google Places Autocomplete, restricted to India. OpenStreetMap is used when Google returns nothing. */
suspend fun searchPlaces(query: String): List<PlacePrediction> {
    if (query.isBlank()) return emptyList()
    return googleSearch(query).ifEmpty { nominatimSearch(query) }.ifEmpty { photonSearch(query) }
}

suspend fun fetchPlaceDetails(placeId: String): PlaceDetails? {
    if (placeId.startsWith(AppConstants.NOMINATIM_PLACE_PREFIX)) {
        return osmPlaceCache[placeId] ?: nominatimLookup(placeId)
    }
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
    } ?: searchPlaces(query).firstOrNull()?.let { fetchPlaceDetails(it.placeId) }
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
    } ?: nominatimReverse(lat, lng) ?: photonReverse(lat, lng)
}

private suspend fun googleSearch(query: String): List<PlacePrediction> {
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

private suspend fun nominatimSearch(query: String): List<PlacePrediction> {
    val client = placesHttpClient()
    return try {
        val rows = runCatching {
            client.get(AppConstants.NOMINATIM_SEARCH_URL) {
                nominatimCall()
                parameter("q", query)
                parameter("countrycodes", "in")
                parameter("limit", "5")
            }.body<List<NominatimPlace>>()
        }.getOrDefault(emptyList())
        val found = rows.mapNotNull { row ->
            val id = nominatimId(row) ?: return@mapNotNull null
            row.toPlace()?.let { osmPlaceCache[id] = it }
            PlacePrediction(id, row.displayName)
        }
        if (found.isNotEmpty() || query.contains("India", ignoreCase = true)) found
        else nominatimSearch("$query, India")
    } catch (_: Throwable) {
        emptyList()
    } finally {
        client.close()
    }
}

private suspend fun photonSearch(query: String): List<PlacePrediction> {
    val client = placesHttpClient()
    return try {
        val body = runCatching {
            client.get(AppConstants.PHOTON_SEARCH_URL) {
                parameter("q", query)
                parameter("limit", "8")
                parameter("lang", "en")
                parameter("bbox", AppConstants.INDIA_PHOTON_BBOX)
            }.body<PhotonResponse>()
        }.getOrNull() ?: return emptyList()
        body.features.mapNotNull { feature ->
            if (feature.properties.countrycode.isNotBlank() && feature.properties.countrycode != "IN") return@mapNotNull null
            val id = photonId(feature.properties) ?: return@mapNotNull null
            val details = feature.toPlace() ?: return@mapNotNull null
            osmPlaceCache[id] = details
            PlacePrediction(id, details.formattedAddress)
        }
    } catch (_: Throwable) {
        emptyList()
    } finally {
        client.close()
    }
}

private suspend fun photonReverse(lat: Double, lng: Double): PlaceDetails? {
    val client = placesHttpClient()
    return try {
        runCatching {
            client.get(AppConstants.PHOTON_REVERSE_URL) {
                parameter("lat", lat)
                parameter("lon", lng)
                parameter("lang", "en")
            }.body<PhotonResponse>()
        }.getOrNull()?.features?.firstOrNull()?.toPlace(lat, lng)
    } catch (_: Throwable) {
        null
    } finally {
        client.close()
    }
}

private fun photonId(props: PhotonProperties): String? {
    val letter = props.osmType.take(1).uppercase()
    if (letter !in setOf("N", "W", "R") || props.osmId == 0L) return null
    return AppConstants.NOMINATIM_PLACE_PREFIX + letter + props.osmId
}

private fun PhotonFeature.toPlace(fallbackLat: Double? = null, fallbackLng: Double? = null): PlaceDetails? {
    val coords = geometry.coordinates
    val lng = coords.getOrNull(0) ?: fallbackLng ?: return null
    val lat = coords.getOrNull(1) ?: fallbackLat ?: return null
    val props = properties
    val street = listOf(props.housenumber, props.street.ifBlank { props.name }).filter { it.isNotBlank() }.joinToString(" ")
    val city = props.city.ifBlank { props.county }
    val formatted = listOf(props.name, props.street, props.district, city, props.state, props.postcode, props.country)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(", ")
    return indianPlace(
        street = street,
        locality = props.district.ifBlank { props.name },
        city = city,
        state = props.state,
        pin = props.postcode,
        country = props.country,
        lat = lat,
        lng = lng,
        formattedFallback = formatted,
    )
}

private suspend fun nominatimLookup(placeId: String): PlaceDetails? {
    val osmId = placeId.removePrefix(AppConstants.NOMINATIM_PLACE_PREFIX)
    if (osmId.isBlank()) return null
    val client = placesHttpClient()
    return try {
        val rows = runCatching {
            client.get(AppConstants.NOMINATIM_LOOKUP_URL) {
                nominatimCall()
                parameter("osm_ids", osmId)
            }.body<List<NominatimPlace>>()
        }.getOrDefault(emptyList())
        rows.firstOrNull()?.toPlace()
    } catch (_: Throwable) {
        null
    } finally {
        client.close()
    }
}

private suspend fun nominatimReverse(lat: Double, lng: Double): PlaceDetails? {
    val client = placesHttpClient()
    return try {
        runCatching {
            client.get(AppConstants.NOMINATIM_REVERSE_URL) {
                nominatimCall()
                parameter("lat", lat)
                parameter("lon", lng)
            }.body<NominatimPlace>()
        }.getOrNull()?.takeIf { it.displayName.isNotBlank() }?.toPlace(lat, lng)
    } catch (_: Throwable) {
        null
    } finally {
        client.close()
    }
}

private fun io.ktor.client.request.HttpRequestBuilder.nominatimCall() {
    header("User-Agent", AppConstants.NOMINATIM_USER_AGENT)
    header("Accept", "application/json")
    parameter("format", "jsonv2")
    parameter("addressdetails", "1")
}

private fun nominatimId(row: NominatimPlace): String? {
    val letter = when (row.osmType.lowercase()) {
        "node" -> "N"
        "way" -> "W"
        "relation" -> "R"
        else -> return null
    }
    if (row.osmId == 0L) return null
    return AppConstants.NOMINATIM_PLACE_PREFIX + letter + row.osmId
}

private fun NominatimPlace.toPlace(fallbackLat: Double? = null, fallbackLng: Double? = null): PlaceDetails? {
    val lat = lat.toDoubleOrNull() ?: fallbackLat ?: return null
    val lng = lon.toDoubleOrNull() ?: fallbackLng ?: return null
    val area = address.suburb.ifBlank { address.neighbourhood }.ifBlank { address.village }
    val city = address.city.ifBlank { address.town }.ifBlank { address.county }
    return indianPlace(
        street = address.road,
        locality = area,
        city = city,
        state = address.state,
        pin = address.postcode,
        country = address.country,
        lat = lat,
        lng = lng,
        formattedFallback = displayName,
    )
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

@Serializable
private data class NominatimPlace(
    @SerialName("osm_type") val osmType: String = "",
    @SerialName("osm_id") val osmId: Long = 0,
    val lat: String = "",
    val lon: String = "",
    @SerialName("display_name") val displayName: String = "",
    val address: NominatimAddress = NominatimAddress(),
)

@Serializable
private data class NominatimAddress(
    val road: String = "",
    val suburb: String = "",
    val neighbourhood: String = "",
    val village: String = "",
    val town: String = "",
    val city: String = "",
    val county: String = "",
    val state: String = "",
    val postcode: String = "",
    val country: String = "",
)

@Serializable
private data class PhotonResponse(
    val features: List<PhotonFeature> = emptyList(),
)

@Serializable
private data class PhotonFeature(
    val geometry: PhotonGeometry = PhotonGeometry(),
    val properties: PhotonProperties = PhotonProperties(),
)

@Serializable
private data class PhotonGeometry(
    val coordinates: List<Double> = emptyList(),
)

@Serializable
private data class PhotonProperties(
    val name: String = "",
    val street: String = "",
    val housenumber: String = "",
    val district: String = "",
    val city: String = "",
    val county: String = "",
    val state: String = "",
    val postcode: String = "",
    val country: String = "",
    val countrycode: String = "",
    @SerialName("osm_type") val osmType: String = "",
    @SerialName("osm_id") val osmId: Long = 0,
)