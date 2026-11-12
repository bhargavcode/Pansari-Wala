package org.bhargav.jansho.platform

import kotlinx.coroutines.delay
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.util.AppConstants

/**
 * Keeps the process able to push partner GPS while online (FGS on Android, background
 * location on iOS). The actual 2-minute loop lives in the platform keep-alive.
 */
expect fun startPartnerLocationTracking()

expect fun stopPartnerLocationTracking()

internal suspend fun pushPartnerLocationOnce(location: DeviceLocation, api: JanshoApi) {
    val geo = location.currentOrDefault()
    api.updatePartnerLocation(geo.lat, geo.lng)
}

internal suspend fun partnerLocationUpdateLoop(location: DeviceLocation, api: JanshoApi) {
    while (true) {
        runCatching { pushPartnerLocationOnce(location, api) }
        delay(AppConstants.PARTNER_LOCATION_UPDATE_MS)
    }
}

class PartnerLocationTracker(
    private val preferences: AppPreferences,
) {
    suspend fun setOnlineDuty(online: Boolean) {
        preferences.setPartnerOnlineDuty(online)
        ensureTracking()
    }

    suspend fun restore() = ensureTracking()

    suspend fun ensureTracking() {
        if (preferences.hasSession()) {
            startPartnerLocationTracking()
        } else {
            stopPartnerLocationTracking()
        }
    }
}
