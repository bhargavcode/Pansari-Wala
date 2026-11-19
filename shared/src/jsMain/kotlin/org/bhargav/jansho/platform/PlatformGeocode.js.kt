package org.bhargav.jansho.platform

actual fun googleApiHeaders(): Map<String, String> = emptyMap()

actual suspend fun platformReverseGeocode(lat: Double, lng: Double): PlaceDetails? = null
