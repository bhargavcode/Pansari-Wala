package org.bhargav.jansho.engagement

import org.bhargav.jansho.navigation.AppRoute
import org.bhargav.jansho.navigation.DeliveryRoute
import org.bhargav.jansho.navigation.UserRoute
import org.bhargav.jansho.util.AppConstants.Notification

fun shopRef(action: String, shopId: String?): String =
    if (shopId.isNullOrBlank()) action else "$action|$shopId"

fun isEngageNotification(type: String): Boolean =
    type == Notification.TYPE_CART || type == Notification.TYPE_ONBOARD ||
        type == Notification.TYPE_ENGAGE || type == Notification.TYPE_WEATHER

fun userEngageRoute(type: String, ref: String?): UserRoute? = when (type) {
    Notification.TYPE_CART -> ref?.takeIf { it.isNotBlank() }?.let { UserRoute.Cart(it) } ?: UserRoute.Shell
    Notification.TYPE_ONBOARD -> UserRoute.ProfileSetup
    Notification.TYPE_ENGAGE -> userAction(ref)
    Notification.TYPE_WEATHER -> userAction(ref)
    else -> null
}

fun posEngageRoute(type: String, ref: String?): AppRoute? = when (type) {
    Notification.TYPE_CART -> AppRoute.OrderEditor()
    Notification.TYPE_ONBOARD -> AppRoute.RegisterShop
    Notification.TYPE_ENGAGE -> posAction(ref)
    else -> null
}

fun deliveryEngageRoute(type: String, ref: String?): DeliveryRoute? = when (type) {
    Notification.TYPE_ONBOARD -> DeliveryRoute.Register
    Notification.TYPE_ENGAGE -> if (actionOf(ref) == "earnings") DeliveryRoute.Earnings else DeliveryRoute.Home
    else -> null
}

private fun userAction(ref: String?): UserRoute {
    val (action, shop) = splitRef(ref)
    return when (action) {
        "cart" -> shop?.let { UserRoute.Cart(it) } ?: UserRoute.Shell
        "orders" -> UserRoute.OrdersList
        "checkout" -> shop?.let { UserRoute.Checkout(it) } ?: UserRoute.Shell
        "shop" -> shop?.let { UserRoute.ShopCatalog(it) } ?: UserRoute.Shell
        "offers" -> shop?.let { UserRoute.ShopOffers(it) } ?: UserRoute.Shell
        "onboard" -> UserRoute.ProfileSetup
        "credit" -> UserRoute.Borrowed
        else -> UserRoute.Shell
    }
}

private fun posAction(ref: String?): AppRoute = when (actionOf(ref)) {
    "orders" -> AppRoute.OrdersWorkspace()
    "online" -> AppRoute.OnlineOrders
    "reports" -> AppRoute.Reports
    "inventory" -> AppRoute.InventoryList()
    "cart" -> AppRoute.OrderEditor()
    "onboard" -> AppRoute.RegisterShop
    else -> AppRoute.Dashboard
}

private fun actionOf(ref: String?): String = ref.orEmpty().substringBefore('|').ifBlank { "home" }

private fun splitRef(ref: String?): Pair<String, String?> {
    val raw = ref.orEmpty()
    val shop = raw.substringAfter('|', "").ifBlank { null }
    return actionOf(raw) to shop
}

fun UserRoute.engageScreen(): String = when (this) {
    UserRoute.Splash -> "splash"
    UserRoute.SelectLanguage -> "language"
    UserRoute.PhoneAuth, UserRoute.PhoneOtp -> "phone"
    UserRoute.ProfileSetup -> "profile_name"
    is UserRoute.ProfileAddress -> "profile_address"
    UserRoute.Address -> "address"
    UserRoute.Shell -> "home"
    is UserRoute.ShopCatalog -> "shop"
    is UserRoute.ShopCategory -> "category"
    is UserRoute.ShopProduct -> "product"
    is UserRoute.ShopOffers -> "offers"
    is UserRoute.Checkout -> "checkout"
    is UserRoute.ThankYou -> "thank_you"
    is UserRoute.PaymentStatus -> "payment"
    is UserRoute.OrderDetails -> "order"
    UserRoute.OrdersList -> "orders"
    UserRoute.Transactions -> "transactions"
    UserRoute.Help -> "help"
    UserRoute.NotificationPrefs -> "notifications"
    is UserRoute.Cart -> "cart"
    UserRoute.LanguagePrefs -> "language_prefs"
    UserRoute.ThemePrefs -> "theme"
    UserRoute.SpendReport -> "spend"
    UserRoute.Borrowed -> "credit"
    is UserRoute.BorrowedShop -> "credit"
    is UserRoute.SpendDetails -> "spend"
}

fun DeliveryRoute.engageScreen(): String = when (this) {
    DeliveryRoute.Splash -> "splash"
    DeliveryRoute.SelectLanguage -> "language"
    DeliveryRoute.Login, DeliveryRoute.LoginOtp -> "login"
    DeliveryRoute.Register -> "register"
    DeliveryRoute.RegisterAddress -> "register_address"
    DeliveryRoute.RegisterVehicle -> "register_vehicle"
    DeliveryRoute.RegisterOtp -> "register_otp"
    DeliveryRoute.Home -> "home"
    is DeliveryRoute.NavigateToStore -> "navigate_store"
    is DeliveryRoute.PickupItems -> "pickup"
    is DeliveryRoute.CapturePhotos -> "photos"
    is DeliveryRoute.DeliverToCustomer -> "deliver"
    is DeliveryRoute.CustomerPayment -> "payment"
    is DeliveryRoute.DeliveryComplete -> "complete"
    is DeliveryRoute.ReturnToShop -> "return"
    DeliveryRoute.Earnings -> "earnings"
    DeliveryRoute.LanguagePrefs -> "language_prefs"
    DeliveryRoute.ThemePrefs -> "theme"
    DeliveryRoute.NotificationPrefs -> "notifications"
}
