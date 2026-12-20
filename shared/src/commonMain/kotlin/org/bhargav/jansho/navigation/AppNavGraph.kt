package org.bhargav.jansho.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.SnackbarDuration
import org.bhargav.jansho.generated.resources.printer_print_success
import org.jetbrains.compose.resources.getString
import org.bhargav.jansho.feature.printer.resolve
import org.bhargav.jansho.feature.printer.toPrintMessage
import org.bhargav.jansho.printing.PosPrintService
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.bhargav.jansho.analytics.Analytics
import org.bhargav.jansho.analytics.AnalyticsEvent
import org.bhargav.jansho.feature.dashboard.DashboardScreen
import org.bhargav.jansho.feature.inventory.AddEditInventoryScreen
import org.bhargav.jansho.feature.inventory.InventoryListScreen
import org.bhargav.jansho.feature.inventory.DeletedProductsScreen
import org.bhargav.jansho.feature.register.ShopRegisteredScreen
import org.bhargav.jansho.feature.register.ShopRegistrationScreen
import org.bhargav.jansho.feature.inventory.MasterCatalogScreen
import org.bhargav.jansho.feature.inventory.InventoryProductDetailScreen
import org.bhargav.jansho.feature.login.LoginScreen
import org.bhargav.jansho.feature.master.MasterHomeScreen
import org.bhargav.jansho.feature.order.OrderEditorScreen
import org.bhargav.jansho.feature.order.OrdersWorkspaceScreen
import org.bhargav.jansho.feature.printer.PrinterSettingsScreen
import org.bhargav.jansho.feature.settings.SettingsScreen
import org.bhargav.jansho.feature.language.LanguageOnboardingScreen
import org.bhargav.jansho.feature.splash.SplashScreen
import org.bhargav.jansho.api.SessionExpiredBus
import org.bhargav.jansho.engagement.EngagementHost
import org.bhargav.jansho.engagement.isEngageNotification
import org.bhargav.jansho.engagement.posEngageRoute
import org.bhargav.jansho.engagement.shopRef
import org.bhargav.jansho.notification.NotificationOpenRequests
import org.bhargav.jansho.notification.NotificationRouter
import androidx.compose.runtime.collectAsState
import org.bhargav.jansho.printer.PrinterManager
import org.bhargav.jansho.util.AppConstants
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.action_show
import org.bhargav.jansho.generated.resources.error_session_expired_login
import org.bhargav.jansho.generated.resources.stock_req_action

private val navSavedStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(AppRoute.Splash::class, AppRoute.Splash.serializer())
            subclass(AppRoute.Login::class, AppRoute.Login.serializer())
            subclass(AppRoute.SelectLanguage::class, AppRoute.SelectLanguage.serializer())
            subclass(AppRoute.Dashboard::class, AppRoute.Dashboard.serializer())
            subclass(AppRoute.MasterHome::class, AppRoute.MasterHome.serializer())
            subclass(AppRoute.Settings::class, AppRoute.Settings.serializer())
            subclass(AppRoute.AddEditInventory::class, AppRoute.AddEditInventory.serializer())
            subclass(AppRoute.InventoryList::class, AppRoute.InventoryList.serializer())
            subclass(AppRoute.ProductDetail::class, AppRoute.ProductDetail.serializer())
            subclass(AppRoute.MasterCatalog::class, AppRoute.MasterCatalog.serializer())
            subclass(AppRoute.Suppliers::class, AppRoute.Suppliers.serializer())
            subclass(AppRoute.OrderEditor::class, AppRoute.OrderEditor.serializer())
            subclass(AppRoute.OrdersWorkspace::class, AppRoute.OrdersWorkspace.serializer())
            subclass(AppRoute.OnlineOrders::class, AppRoute.OnlineOrders.serializer())
            subclass(AppRoute.CustomerRatings::class, AppRoute.CustomerRatings.serializer())
            subclass(AppRoute.PrinterSettings::class, AppRoute.PrinterSettings.serializer())
            subclass(AppRoute.Reports::class, AppRoute.Reports.serializer())
            subclass(AppRoute.CategorySales::class, AppRoute.CategorySales.serializer())
            subclass(AppRoute.ProductSales::class, AppRoute.ProductSales.serializer())
            subclass(AppRoute.ShopProfile::class, AppRoute.ShopProfile.serializer())
            subclass(AppRoute.PosSettings::class, AppRoute.PosSettings.serializer())
            subclass(AppRoute.Subscription::class, AppRoute.Subscription.serializer())
            subclass(AppRoute.CommissionDay::class, AppRoute.CommissionDay.serializer())
            subclass(AppRoute.CommissionOrder::class, AppRoute.CommissionOrder.serializer())
            subclass(AppRoute.Borrowers::class, AppRoute.Borrowers.serializer())
            subclass(AppRoute.ShopOrderDetail::class, AppRoute.ShopOrderDetail.serializer())
            subclass(AppRoute.BorrowerDetail::class, AppRoute.BorrowerDetail.serializer())
            subclass(AppRoute.ProductBin::class, AppRoute.ProductBin.serializer())
            subclass(AppRoute.RegisterShop::class, AppRoute.RegisterShop.serializer())
            subclass(AppRoute.ShopRegistered::class, AppRoute.ShopRegistered.serializer())
        }
    }
}

@Composable
fun AppNavGraph(
    analytics: Analytics = koinInject(),
    printerManager: PrinterManager = koinInject(),
    printService: PosPrintService = koinInject(),
) {
    val backStack = retainedAcrossRemount("pos", rememberNavBackStack(navSavedStateConfiguration, AppRoute.Splash))
    var previousScreen by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val openAction = stringResource(Res.string.action_show)
    val requestStockAction = stringResource(Res.string.stock_req_action)
    val sessionExpiredMessage = stringResource(Res.string.error_session_expired_login)

    fun replaceAll(route: AppRoute) {
        backStack.clear()
        backStack.add(route)
    }

    fun push(route: AppRoute) {
        backStack.add(route)
    }

    fun pop() {
        if (backStack.size > 1) backStack.removeLastOrNull()
    }

    fun openLowStock(productId: String?) {
        if (productId != null) {
            push(AppRoute.ProductDetail(productId, requestStock = true))
        } else {
            val current = backStack.lastOrNull() as? AppRoute.InventoryList
            if (current?.lowStockOnly != true) push(AppRoute.InventoryList(lowStockOnly = true))
        }
    }

    LaunchedEffect(backStack.lastOrNull()) {
        val current = (backStack.lastOrNull() as? AppRoute)?.screenName() ?: return@LaunchedEffect
        if (current != previousScreen) {
            analytics.log(
                AnalyticsEvent.ScreenView(
                    fromScreen = previousScreen,
                    toScreen = current,
                ),
            )
            previousScreen = current
        }
    }

    LaunchedEffect(Unit) {
        SessionExpiredBus.events.collect {
            if ((backStack.lastOrNull() as? AppRoute)?.isPreLogin() == true) return@collect
            replaceAll(AppRoute.Login)
            snackbarHostState.showSnackbar(
                message = sessionExpiredMessage,
                duration = SnackbarDuration.Short,
            )
        }
    }

    LaunchedEffect(Unit) {
        NotificationRouter.events.collect { notification ->
            val result = snackbarHostState.showSnackbar(
                message = "${notification.title}: ${notification.body}",
                actionLabel = when (notification.type) {
                    AppConstants.Notification.TYPE_LOW_STOCK -> requestStockAction
                    else -> if (
                        notification.orderId != null ||
                        notification.type == AppConstants.Notification.TYPE_SUPPLY ||
                        isEngageNotification(notification.type)
                    ) openAction else null
                },
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                posEngageRoute(notification.type, notification.orderId)?.let { push(it); return@collect }
                when (notification.type) {
                    AppConstants.Notification.TYPE_LOW_STOCK -> openLowStock(notification.orderId)
                    AppConstants.Notification.TYPE_SUPPLY -> push(AppRoute.Suppliers)
                    AppConstants.Notification.TYPE_ONLINE_ORDER,
                    AppConstants.Notification.TYPE_PAYMENT_CONFIRM -> push(AppRoute.OnlineOrders)
                    else -> notification.orderId?.let { push(AppRoute.OrdersWorkspace(it)) }
                }
            }
        }
    }

    val pendingOpen by NotificationOpenRequests.pending.collectAsState()
    val currentRoute = backStack.lastOrNull()
    val canOpen = currentRoute != null && !(currentRoute as AppRoute).isPreLogin()
    LaunchedEffect(pendingOpen, canOpen) {
        val request = pendingOpen ?: return@LaunchedEffect
        if (!canOpen) return@LaunchedEffect
        NotificationOpenRequests.consume()
        posEngageRoute(request.type, request.orderId)?.let { push(it); return@LaunchedEffect }
        when {
            request.type == AppConstants.Notification.TYPE_LOW_STOCK -> openLowStock(request.orderId)
            request.type == AppConstants.Notification.TYPE_ONLINE_ORDER ||
                request.type == AppConstants.Notification.TYPE_PAYMENT_CONFIRM -> {
                if (backStack.lastOrNull() !is AppRoute.OnlineOrders) push(AppRoute.OnlineOrders)
            }
            request.type == AppConstants.Notification.TYPE_SUPPLY -> {
                if (backStack.lastOrNull() !is AppRoute.Suppliers) push(AppRoute.Suppliers)
            }
            request.orderId != null -> push(AppRoute.OrdersWorkspace(request.orderId))
        }
    }

    LaunchedEffect(printService) {
        printService.results.collect { result ->
            val message = result.fold(
                onSuccess = { getString(Res.string.printer_print_success) },
                onFailure = { it.toPrintMessage().resolve() },
            )
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    // Printer health monitoring / auto-reconnect only while signed in and the app is visible.
    val signedIn = backStack.none { (it as AppRoute).isPreLogin() }
    if (signedIn) {
        LifecycleStartEffect(printerManager) {
            printerManager.setAppInForeground(true)
            onStopOrDispose { printerManager.setAppInForeground(false) }
        }
    }

    Box(modifier = Modifier.fillMaxSize().safeDrawingPadding().animateContentSize()) {
        NavDisplay(
            backStack = backStack,
            onBack = { pop() },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberStableViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = { key ->
                when (val route = key as AppRoute) {
                    AppRoute.Splash -> NavEntry(route) {
                        SplashScreen(
                            onNavigateToLogin = {
                                replaceAll(AppRoute.Login)
                                if (LaunchIntent.consumeShopRegistration()) push(AppRoute.RegisterShop)
                            },
                            onNavigateToLanguage = { replaceAll(AppRoute.SelectLanguage) },
                            onNavigateToHome = { replaceAll(AppRoute.Dashboard) },
                            onNavigateToMaster = { replaceAll(AppRoute.MasterHome) },
                        )
                    }

                    AppRoute.SelectLanguage -> NavEntry(route) {
                        LanguageOnboardingScreen(onContinue = { replaceAll(AppRoute.Login) })
                    }

                    AppRoute.Login -> NavEntry(route) {
                        LoginScreen(
                            onLoginSuccess = { replaceAll(AppRoute.Dashboard) },
                            onMasterLoginSuccess = { replaceAll(AppRoute.MasterHome) },
                            onRegisterShop = { push(AppRoute.RegisterShop) },
                        )
                    }

                    AppRoute.RegisterShop -> NavEntry(route) {
                        ShopRegistrationScreen(
                            onBack = { pop() },
                            onRegistered = { shopName, username ->
                                replaceAll(AppRoute.ShopRegistered(shopName, username))
                            },
                        )
                    }

                    is AppRoute.ShopRegistered -> NavEntry(route) {
                        ShopRegisteredScreen(
                            shopName = route.shopName,
                            loginUsername = route.loginUsername,
                            onFinished = { replaceAll(AppRoute.Login) },
                        )
                    }

                    AppRoute.ProductBin -> NavEntry(route) {
                        DeletedProductsScreen(
                            onBack = { pop() },
                            onOpenProduct = { productId -> push(AppRoute.ProductDetail(productId)) },
                        )
                    }

                    AppRoute.MasterHome -> NavEntry(route) {
                        MasterHomeScreen(onLoggedOut = { replaceAll(AppRoute.Login) })
                    }

                    AppRoute.Dashboard -> NavEntry(route) {
                        DashboardScreen(
                            onCreateOrder = { push(AppRoute.OrderEditor()) },
                            onEditOrder = { orderId -> push(AppRoute.OrderEditor(orderId = orderId)) },
                            onOpenOrder = { orderId -> push(AppRoute.OrdersWorkspace(orderId)) },
                            onAddOrUpdateInventory = { push(AppRoute.AddEditInventory()) },
                            onShowLowStockList = { push(AppRoute.InventoryList(lowStockOnly = true)) },
                            onShowFullInventory = { push(AppRoute.InventoryList(lowStockOnly = false)) },
                            onOpenSettings = { push(AppRoute.Settings) },
                            onOpenPrinter = { push(AppRoute.PrinterSettings) },
                            onOpenOrdersWorkspace = { push(AppRoute.OrdersWorkspace()) },
                            onOpenOnlineOrders = { push(AppRoute.OnlineOrders) },
                            onOpenReports = { push(AppRoute.Reports) },
                            onOpenProfile = { push(AppRoute.ShopProfile) },
                            onOpenSubscription = { push(AppRoute.Subscription) },
                            onOpenBorrowers = { push(AppRoute.Borrowers) },
                            onOpenMasterCatalog = { push(AppRoute.MasterCatalog) },
                            onOpenProduct = { productId -> push(AppRoute.ProductDetail(productId)) },
                            onOpenPosSettings = { push(AppRoute.PosSettings) },
                            onOpenSuppliers = { push(AppRoute.Suppliers) },
                            onOpenProductBin = { push(AppRoute.ProductBin) },
                            onLogout = { replaceAll(AppRoute.Login) },
                        )
                    }

                    AppRoute.Settings -> NavEntry(route) {
                        SettingsScreen(onBack = { pop() })
                    }

                    AppRoute.PrinterSettings -> NavEntry(route) {
                        PrinterSettingsScreen(onBack = { pop() })
                    }

                    is AppRoute.AddEditInventory -> NavEntry(route) {
                        AddEditInventoryScreen(
                            productId = route.productId,
                            onBack = { pop() },
                            onSaved = { pop() },
                        )
                    }

                    is AppRoute.InventoryList -> NavEntry(route) {
                        InventoryListScreen(
                            lowStockOnly = route.lowStockOnly,
                            onBack = { pop() },
                            onOpenProduct = { productId -> push(AppRoute.ProductDetail(productId)) },
                            onAddCustomProduct = { push(AppRoute.AddEditInventory()) },
                            onAddFromMaster = { push(AppRoute.MasterCatalog) },
                            onOpenSuppliers = { push(AppRoute.Suppliers) },
                        )
                    }

                    AppRoute.Suppliers -> NavEntry(route) {
                        org.bhargav.jansho.feature.inventory.SuppliersScreen(onBack = { pop() })
                    }

                    is AppRoute.ProductDetail -> NavEntry(route) {
                        InventoryProductDetailScreen(
                            productId = route.productId,
                            openStockRequest = route.requestStock,
                            onBack = { pop() },
                            onEdit = { productId -> push(AppRoute.AddEditInventory(productId)) },
                        )
                    }

                    AppRoute.MasterCatalog -> NavEntry(route) {
                        MasterCatalogScreen(
                            onBack = { pop() },
                            onOpenProduct = { productId -> push(AppRoute.ProductDetail(productId)) },
                        )
                    }

                    is AppRoute.OrderEditor -> NavEntry(route) {
                        OrderEditorScreen(
                            orderId = route.orderId,
                            reorderFromId = route.reorderFromId,
                            onBack = { pop() },
                            onSaved = { pop() },
                            onOpenSubscription = { push(AppRoute.Subscription) },
                        )
                    }

                    is AppRoute.OrdersWorkspace -> NavEntry(route) {
                        OrdersWorkspaceScreen(
                            focusOrderId = route.orderId,
                            onBack = { pop() },
                            onEditOrder = { orderId -> push(AppRoute.OrderEditor(orderId = orderId)) },
                            onReorder = { orderId -> push(AppRoute.OrderEditor(reorderFromId = orderId)) },
                        )
                    }

                    AppRoute.OnlineOrders -> NavEntry(route) {
                        org.bhargav.jansho.feature.order.OnlineOrdersScreen(
                            onBack = { pop() },
                            onOpenCustomerRatings = { id, name -> push(AppRoute.CustomerRatings(id, name)) },
                        )
                    }

                    is AppRoute.CustomerRatings -> NavEntry(route) {
                        org.bhargav.jansho.feature.order.CustomerRatingsScreen(
                            customerId = route.customerId,
                            customerName = route.customerName,
                            onBack = { pop() },
                        )
                    }

                    AppRoute.Reports -> NavEntry(route) {
                        org.bhargav.jansho.feature.reports.ReportsScreen(
                            onBack = { pop() },
                            onOpenCategory = { category, window -> push(AppRoute.CategorySales(category, window)) },
                            onOpenOrder = { orderId, online -> push(AppRoute.ShopOrderDetail(orderId, online)) },
                        )
                    }

                    is AppRoute.ShopOrderDetail -> NavEntry(route) {
                        org.bhargav.jansho.feature.reports.ShopOrderDetailScreen(
                            orderId = route.orderId,
                            online = route.online,
                            onBack = { pop() },
                            onEditOrder = { orderId -> push(AppRoute.OrderEditor(orderId = orderId)) },
                            onReorder = { orderId -> push(AppRoute.OrderEditor(reorderFromId = orderId)) },
                        )
                    }

                    is AppRoute.CategorySales -> NavEntry(route) {
                        org.bhargav.jansho.feature.reports.CategorySalesScreen(
                            category = route.category,
                            window = route.window,
                            onBack = { pop() },
                            onOpenProduct = { id, name, window -> push(AppRoute.ProductSales(id, name, window)) },
                        )
                    }

                    is AppRoute.ProductSales -> NavEntry(route) {
                        org.bhargav.jansho.feature.reports.ProductSalesScreen(
                            productId = route.productId,
                            productName = route.productName,
                            window = route.window,
                            onBack = { pop() },
                        )
                    }

                    AppRoute.ShopProfile -> NavEntry(route) {
                        org.bhargav.jansho.feature.profile.ShopProfileScreen(
                            onBack = { pop() },
                            onOpenSubscription = { push(AppRoute.Subscription) },
                        )
                    }

                    AppRoute.PosSettings -> NavEntry(route) {
                        org.bhargav.jansho.feature.profile.ShopProfileScreen(
                            onBack = { pop() },
                            onOpenSubscription = { push(AppRoute.Subscription) },
                            settingsMode = true,
                        )
                    }

                    AppRoute.Subscription -> NavEntry(route) {
                        org.bhargav.jansho.feature.subscription.SubscriptionScreen(
                            onBack = { pop() },
                            onOpenDay = { day -> push(AppRoute.CommissionDay(day)) },
                        )
                    }

                    is AppRoute.CommissionDay -> NavEntry(route) {
                        org.bhargav.jansho.feature.subscription.CommissionDayScreen(
                            day = route.day,
                            onBack = { pop() },
                            onOpenOrder = { orderId -> push(AppRoute.CommissionOrder(route.day, orderId)) },
                        )
                    }

                    is AppRoute.CommissionOrder -> NavEntry(route) {
                        org.bhargav.jansho.feature.subscription.CommissionOrderScreen(
                            day = route.day,
                            orderId = route.orderId,
                            onBack = { pop() },
                        )
                    }

                    AppRoute.Borrowers -> NavEntry(route) {
                        org.bhargav.jansho.feature.udhaar.BorrowersReportScreen(
                            onBack = { pop() },
                            onOpenBorrower = { phone -> push(AppRoute.BorrowerDetail(phone)) },
                        )
                    }

                    is AppRoute.BorrowerDetail -> NavEntry(route) {
                        org.bhargav.jansho.feature.udhaar.BorrowerDetailScreen(
                            phone = route.phone,
                            onBack = { pop() },
                        )
                    }
                }
            },
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(16.dp),
        )
        EngagementHost(
            app = "POS",
            screen = (currentRoute as? AppRoute)?.screenName() ?: "splash",
            onOpen = { action, shopId -> posEngageRoute(AppConstants.Notification.TYPE_ENGAGE, shopRef(action, shopId))?.let(::push) },
        )
    }
}

private fun AppRoute.isPreLogin(): Boolean =
    this is AppRoute.Splash || this is AppRoute.SelectLanguage || this is AppRoute.Login ||
        this is AppRoute.RegisterShop || this is AppRoute.ShopRegistered
