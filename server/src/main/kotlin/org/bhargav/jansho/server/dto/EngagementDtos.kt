package org.bhargav.jansho.server.dto

import kotlinx.serialization.Serializable

@Serializable
data class EngageSettingsDto(
    val abandonedCartEnabled: Boolean = true,
    val abandonedCartDelayMinutes: Int = 60,
    val onboardingNudgeEnabled: Boolean = true,
    val onboardingNudgeDelayMinutes: Int = 60,
    val maintenanceEnabled: Boolean = false,
    val maintenanceMessage: String = "",
)

@Serializable
data class ScreenStatDto(
    val app: String,
    val screen: String,
    val views: Long = 0,
    val exits: Long = 0,
)

@Serializable
data class DropoffDto(
    val app: String,
    val userId: String,
    val screen: String,
    val at: Long,
)

@Serializable
data class EngageAnalyticsDto(
    val screens: List<ScreenStatDto> = emptyList(),
    val dropoffs: List<DropoffDto> = emptyList(),
    val activeToday: Int = 0,
    val openCarts: Int = 0,
    val onboardingOpen: Int = 0,
    val cartNudges: Int = 0,
    val topExitScreen: String = "",
    val topExitRate: Int = 0,
)

@Serializable
data class CampaignDto(
    val id: String,
    val title: String,
    val body: String,
    val imageUrl: String = "",
    /** ALL, OPEN_CART, TOP_PRODUCT, RECENT_ORDER, INACTIVE, SHOP_VISIT, or ONBOARDING. */
    val audience: String = "ALL",
    val productName: String = "",
    val action: String = "home",
    val shopId: String = "",
    val runAt: Long = 0,
    val status: String = "SCHEDULED",
    val sentCount: Int = 0,
)

@Serializable
data class CampaignWriteDto(
    val title: String,
    val body: String,
    val imageUrl: String = "",
    val audience: String = "ALL",
    val productName: String = "",
    val action: String = "home",
    val shopId: String = "",
    /** 0 runs on the next sweep. */
    val runInMinutes: Int = 0,
)

@Serializable
data class FlashAdminDto(
    val id: String,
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
data class FlashWriteDto(
    val id: String = "",
    val title: String,
    val body: String,
    val action: String = "home",
    val shopId: String = "",
    val imageUrl: String = "",
    val app: String = "USER",
    val maxShows: Int = 3,
    val cooldownHours: Int = 24,
    val startInHours: Int = 0,
    val durationDays: Int = 7,
    val enabled: Boolean = true,
)

@Serializable
data class EngageAdminDto(
    val settings: EngageSettingsDto = EngageSettingsDto(),
    val analytics: EngageAnalyticsDto = EngageAnalyticsDto(),
    val campaigns: List<CampaignDto> = emptyList(),
    val flashes: List<FlashAdminDto> = emptyList(),
)

@Serializable
data class EngageFlashDto(
    val id: String,
    val title: String,
    val body: String,
    val action: String = "home",
    val shopId: String = "",
    val imageUrl: String = "",
)

@Serializable
data class FlashSeenRequest(val id: String)

@Serializable
data class SentDto(val sent: Int)

@Serializable
data class EngageBootDto(
    val flashes: List<EngageFlashDto> = emptyList(),
)

@Serializable
data class EngageTouchBody(
    val app: String,
    val screen: String = "",
    val exit: Boolean = false,
    val step: String = "",
    val completed: Boolean = false,
    val deviceId: String = "",
    val shopId: String = "",
    val itemCount: Int = 0,
    val hint: String = "",
    val kind: String = "screen",
    val pincode: String = "",
)

@Serializable
data class JourneyPointDto(val day: String, val views: Int = 0, val exits: Int = 0)

@Serializable
data class JourneyRowDto(
    val at: Long,
    val app: String,
    val screen: String,
    val userId: String = "",
    val shopId: String = "",
    val pincode: String = "",
    val exited: Boolean = false,
)

@Serializable
data class EngageJourneyDto(
    val points: List<JourneyPointDto> = emptyList(),
    val screens: List<ScreenStatDto> = emptyList(),
    val rows: List<JourneyRowDto> = emptyList(),
    val page: Int = 0,
    val total: Int = 0,
)
