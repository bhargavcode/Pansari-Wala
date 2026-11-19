package org.bhargav.jansho.platform

import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Build
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

actual fun googleApiHeaders(): Map<String, String> {
    val context = AndroidActivityHolder.activity?.applicationContext ?: return emptyMap()
    val cert = runCatching { signingSha1(context) }.getOrNull() ?: return emptyMap()
    return mapOf(
        "X-Android-Package" to context.packageName,
        "X-Android-Cert" to cert,
    )
}

actual suspend fun platformReverseGeocode(lat: Double, lng: Double): PlaceDetails? {
    val context = AndroidActivityHolder.activity?.applicationContext ?: return null
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context, Locale("en", "IN"))
    val addresses = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(results: MutableList<Address>) {
                        if (cont.isActive) cont.resume(results)
                    }
                    override fun onError(errorMessage: String?) {
                        if (cont.isActive) cont.resume(emptyList())
                    }
                })
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching { geocoder.getFromLocation(lat, lng, 1).orEmpty() }.getOrDefault(emptyList())
        }
    }
    val address = addresses.firstOrNull() ?: return null
    val street = listOf(address.subThoroughfare, address.thoroughfare)
        .filter { !it.isNullOrBlank() }
        .joinToString(" ")
    val area = address.subLocality.orEmpty()
    val city = address.locality.orEmpty().ifBlank { address.subAdminArea.orEmpty() }
    return indianPlace(
        street = street,
        locality = area,
        city = city,
        state = address.adminArea.orEmpty(),
        pin = address.postalCode.orEmpty(),
        country = address.countryName.orEmpty(),
        lat = lat,
        lng = lng,
        formattedFallback = address.getAddressLine(0).orEmpty(),
    )
}

private fun signingSha1(context: android.content.Context): String? {
    val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
    }
    val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        packageInfo.signingInfo?.apkContentsSigners
    } else {
        @Suppress("DEPRECATION")
        packageInfo.signatures
    }
    val bytes = signatures?.firstOrNull()?.toByteArray() ?: return null
    return MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02X".format(it) }
}
