package org.bhargav.jansho.feature.dashboard

import org.bhargav.jansho.api.ShopBillingDto
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.api.rethrowIfStructuredCancellation
import org.bhargav.jansho.api.toApiUiText
import org.bhargav.jansho.domain.auth.ShopAccess
import org.bhargav.jansho.data.db.ShopRepository
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.data.seed.SeedData
import org.bhargav.jansho.domain.model.CategoryStock
import org.bhargav.jansho.domain.model.categoryBreakdown
import org.bhargav.jansho.domain.model.OrderStatus
import org.bhargav.jansho.domain.model.OrderSummary
import org.bhargav.jansho.notification.OrderUpdates
import org.bhargav.jansho.domain.model.Product
import org.bhargav.jansho.domain.model.SalesSnapshot
import org.bhargav.jansho.domain.model.StockLevel
import org.bhargav.jansho.feature.udhaar.localUtcOffsetMinutes
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.ui.AsyncUiState
import org.bhargav.jansho.util.AppClock

data class DashboardData(
    val userName: String = "",
    val todaySales: SalesSnapshot = SalesSnapshot(0, 0.0),
    val recentOrders: List<OrderSummary> = emptyList(),
    val categoryBreakdown: List<CategoryStock> = emptyList(),
    val lowStockItems: List<Product> = emptyList(),
    val lowStockTotalCount: Int = 0,
    val totalInventoryValue: Double = 0.0,
    val totalProducts: Int = 0,
    val stockHealth: Map<StockLevel, Int> = emptyMap(),
    val topValueProducts: List<Product> = emptyList(),
)

typealias DashboardUiState = AsyncUiState<DashboardData>

class DashboardViewModel(
    private val shopRepository: ShopRepository,
    private val preferences: AppPreferences,
    private val api: JanshoApi,
) : ViewModel() {

    private val _uiState = MutableStateFlow<DashboardUiState>(AsyncUiState.Idle)
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    val access: StateFlow<ShopAccess> = preferences.shopAccess
        .stateIn(viewModelScope, SharingStarted.Eagerly, ShopAccess.FULL)

    private val onlineToday = MutableStateFlow(SalesSnapshot(0, 0.0))
    private val _billing = MutableStateFlow<ShopBillingDto?>(null)
    val billing: StateFlow<ShopBillingDto?> = _billing.asStateFlow()

    private val _udhaarDue = MutableStateFlow<Double?>(null)
    val udhaarDue: StateFlow<Double?> = _udhaarDue.asStateFlow()

    fun refreshUdhaarDue() {
        viewModelScope.launch {
            val now = AppClock.nowMillis()
            runCatching {
                api.borrowerReport(
                    fromMs = AppClock.startOfTodayMillis(),
                    toMs = now,
                    tzOffsetMin = localUtcOffsetMinutes(),
                    query = "",
                    sort = AppConstants.Udhaar.SORT_OUTSTANDING,
                    page = 0,
                    size = 1,
                )
            }
                .onSuccess { _udhaarDue.value = it.totalOutstanding }
                .onFailure { it.rethrowIfStructuredCancellation() }
        }
    }

    /** Today's online orders that are not cancelled/rejected; zero when offline or not permitted. */
    private fun refreshOnlineToday() {
        viewModelScope.launch {
            runCatching { api.shopOnlineOrders(fromMs = AppClock.startOfTodayMillis(), toMs = AppClock.nowMillis()) }
                .onSuccess { orders ->
                    val counted = orders.filter { it.status != OrderStatus.CANCELLED && it.status != OrderStatus.REJECTED }
                    val revenue = counted.sumOf { (it.subtotal - it.discount).coerceAtLeast(0.0) }
                    onlineToday.value = SalesSnapshot(counted.size, revenue)
                }
                .onFailure { it.rethrowIfStructuredCancellation() }
        }
    }

    init {
        refreshOnlineToday()
        viewModelScope.launch { OrderUpdates.events.collect { refreshOnlineToday() } }
        viewModelScope.launch {
            runCatching { api.shopProfile() }
                .onSuccess {
                    preferences.setShopAccess(it.me.role, it.me.permissions, it.me.roleTitle)
                    preferences.setShopFeatures(it.shop.features)
                }
                .onFailure { it.rethrowIfStructuredCancellation() }
            runCatching { api.shopSubscription() }
                .onSuccess { _billing.value = it.billing }
                .onFailure { it.rethrowIfStructuredCancellation() }
        }
        viewModelScope.launch {
            _uiState.value = AsyncUiState.Loading
            shopRepository.ensureSeeded()
            val shopId = preferences.getShopId() ?: SeedData.DEMO_SHOP_ID
            val name = preferences.getDisplayName().orEmpty()

            combine(
                shopRepository.observeProducts(shopId),
                shopRepository.observeRecentOrders(shopId, RECENT_ORDERS_LIMIT),
                shopRepository.observeTodaySales(shopId, AppClock.startOfTodayMillis()),
                onlineToday,
            ) { products, orders, offline, online ->
                // Room holds POS/offline sales only; online orders live on the server.
                val sales = SalesSnapshot(
                    orderCount = offline.orderCount + online.orderCount,
                    totalValue = offline.totalValue + online.totalValue,
                )
                DashboardPayload(products, orders, sales)
            }.catch { error ->
                _uiState.value = AsyncUiState.Error(error.toApiUiText())
            }.collect { payload ->
                val breakdown = payload.products.categoryBreakdown()
                val lowStock = payload.products.filter { it.isLowStock }.sortedBy { it.stockQty }

                _uiState.value = AsyncUiState.Success(
                    DashboardData(
                        userName = name,
                        todaySales = payload.sales,
                        recentOrders = payload.orders,
                        categoryBreakdown = breakdown,
                        lowStockItems = lowStock.take(LOW_STOCK_LIMIT),
                        lowStockTotalCount = lowStock.size,
                        totalInventoryValue = payload.products.sumOf { p -> p.stockValue },
                        totalProducts = payload.products.size,
                        stockHealth = payload.products.groupingBy { it.stockLevel }.eachCount(),
                        topValueProducts = payload.products
                            .filter { it.stockValue > 0.0 }
                            .sortedByDescending { it.stockValue }
                            .take(TOP_VALUE_LIMIT),
                    ),
                )
            }
        }
    }

    private data class DashboardPayload(
        val products: List<Product>,
        val orders: List<OrderSummary>,
        val sales: SalesSnapshot,
    )

    companion object {
        const val RECENT_ORDERS_LIMIT = 10
        const val LOW_STOCK_LIMIT = 15
        const val TOP_VALUE_LIMIT = 5
    }
}
