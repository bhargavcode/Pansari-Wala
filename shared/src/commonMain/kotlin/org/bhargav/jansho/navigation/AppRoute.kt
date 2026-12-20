package org.bhargav.jansho.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import org.bhargav.jansho.feature.reports.SalesWindow

/**
 * Typed Nav3 destinations (custom data model → destination).
 */
@Serializable
sealed interface AppRoute : NavKey {
    @Serializable
    data object Splash : AppRoute

    @Serializable
    data object Login : AppRoute

    @Serializable
    data object SelectLanguage : AppRoute

    @Serializable
    data object Dashboard : AppRoute

    @Serializable
    data object MasterHome : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data class AddEditInventory(val productId: String? = null) : AppRoute

    @Serializable
    data class InventoryList(val lowStockOnly: Boolean = false) : AppRoute

    @Serializable
    data class ProductDetail(val productId: String, val requestStock: Boolean = false) : AppRoute

    @Serializable
    data object MasterCatalog : AppRoute

    @Serializable
    data object Suppliers : AppRoute

    @Serializable
    data class OrderEditor(val orderId: String? = null, val reorderFromId: String? = null) : AppRoute

    @Serializable
    data class OrdersWorkspace(val orderId: String? = null) : AppRoute

    @Serializable
    data object OnlineOrders : AppRoute

    @Serializable
    data class CustomerRatings(val customerId: String, val customerName: String = "") : AppRoute

    @Serializable
    data object PrinterSettings : AppRoute

    @Serializable
    data object Reports : AppRoute

    @Serializable
    data class CategorySales(val category: String, val window: SalesWindow) : AppRoute

    @Serializable
    data class ProductSales(val productId: String, val productName: String, val window: SalesWindow) : AppRoute

    @Serializable
    data object ShopProfile : AppRoute

    @Serializable
    data object PosSettings : AppRoute

    @Serializable
    data object Subscription : AppRoute

    /** [day] is `yyyy-MM-dd` in shop time. */
    @Serializable
    data class CommissionDay(val day: String) : AppRoute

    @Serializable
    data class CommissionOrder(val day: String, val orderId: String) : AppRoute

    @Serializable
    data object Borrowers : AppRoute

    /** Read-only bill view; [online] picks the server copy instead of the local POS DB. */
    @Serializable
    data class ShopOrderDetail(val orderId: String, val online: Boolean) : AppRoute

    @Serializable
    data class BorrowerDetail(val phone: String) : AppRoute

    /** Deleted products holder (More tab); rows open [ProductDetail] with a recover action. */
    @Serializable
    data object ProductBin : AppRoute

    /** Self-service stepped shop onboarding opened from the login screen. */
    @Serializable
    data object RegisterShop : AppRoute

    /** Shown for a few seconds after registration, then replaced by [Login]. */
    @Serializable
    data class ShopRegistered(val shopName: String, val loginUsername: String) : AppRoute
}

fun AppRoute.screenName(): String = when (this) {
    AppRoute.Splash -> "splash"
    AppRoute.Login -> "login"
    AppRoute.SelectLanguage -> "select_language"
    AppRoute.Dashboard -> "dashboard"
    AppRoute.MasterHome -> "master_home"
    AppRoute.Settings -> "settings"
    is AppRoute.AddEditInventory -> "add_edit_inventory"
    is AppRoute.InventoryList -> "inventory_list"
    is AppRoute.ProductDetail -> "product_detail"
    AppRoute.MasterCatalog -> "master_catalog"
    AppRoute.Suppliers -> "suppliers"
    is AppRoute.OrderEditor -> "order_editor"
    is AppRoute.OrdersWorkspace -> "orders_workspace"
    AppRoute.OnlineOrders -> "online_orders"
    is AppRoute.CustomerRatings -> "customer_ratings"
    AppRoute.PrinterSettings -> "printer_settings"
    AppRoute.Reports -> "reports"
    is AppRoute.CategorySales -> "category_sales"
    is AppRoute.ProductSales -> "product_sales"
    AppRoute.ShopProfile -> "shop_profile"
    AppRoute.PosSettings -> "pos_settings"
    AppRoute.Subscription -> "subscription"
    is AppRoute.CommissionDay -> "commission_day"
    is AppRoute.CommissionOrder -> "commission_order"
    AppRoute.Borrowers -> "borrowers"
    is AppRoute.ShopOrderDetail -> "shop_order_detail"
    is AppRoute.BorrowerDetail -> "borrower_detail"
    AppRoute.ProductBin -> "product_bin"
    AppRoute.RegisterShop -> "register_shop"
    is AppRoute.ShopRegistered -> "shop_registered"
}
