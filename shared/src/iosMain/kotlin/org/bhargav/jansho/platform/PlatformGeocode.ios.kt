package org.bhargav.jansho.platform

import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.CoreLocation.CLGeocoder
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLPlacemark

actual fun googleApiHeaders(): Map<String, String> = emptyMap()

@OptIn(ExperimentalForeignApi::class)
actual suspend fun platformReverseGeocode(lat: Double, lng: Double): PlaceDetails? {
    val geocoder = CLGeocoder()
    val location = CLLocation(latitude = lat, longitude = lng)
    val mark = suspendCancellableCoroutine { cont: CancellableContinuation<CLPlacemark?> ->
        geocoder.reverseGeocodeLocation(location) { marks, _ ->
            val first = marks?.firstOrNull() as? CLPlacemark
            if (cont.isActive) cont.resume(first)
        }
        cont.invokeOnCancellation { geocoder.cancelGeocode() }
    } ?: return null
    val street = listOfNotNull(mark.subThoroughfare, mark.thoroughfare)
        .filter { it.isNotBlank() }
        .joinToString(" ")
    return indianPlace(
        street = street,
        locality = mark.subLocality.orEmpty(),
        city = mark.locality.orEmpty().ifBlank { mark.subAdministrativeArea.orEmpty() },
        state = mark.administrativeArea.orEmpty(),
        pin = mark.postalCode.orEmpty(),
        country = mark.country.orEmpty(),
        lat = lat,
        lng = lng,
        formattedFallback = listOf(street, mark.subLocality, mark.locality, mark.administrativeArea, mark.postalCode, mark.country)
            .map { it.orEmpty() }
            .filter { it.isNotBlank() }
            .joinToString(", "),
    )
}
