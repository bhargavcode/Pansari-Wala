package org.bhargav.jansho.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.bhargav.jansho.api.ShopBillingDto
import org.bhargav.jansho.designsystem.SectionCard
import org.bhargav.jansho.domain.auth.ShopAccess
import org.bhargav.jansho.domain.auth.ShopPermission
import org.bhargav.jansho.domain.model.OrderSummary
import org.bhargav.jansho.domain.model.Product
import org.bhargav.jansho.feature.inventory.color
import org.bhargav.jansho.feature.order.NewOrdersBadge
import org.bhargav.jansho.feature.order.SubscriptionRenewBanner
import org.bhargav.jansho.feature.order.rememberNewOnlineOrderCount
import org.bhargav.jansho.i18n.localizeCustomerName
import org.bhargav.jansho.i18n.localizedLabel
import org.bhargav.jansho.i18n.localizedName
import org.bhargav.jansho.printing.formatPrintDateTime
import org.bhargav.jansho.theme.brandBlue
import org.bhargav.jansho.theme.brandBlueBright
import org.bhargav.jansho.theme.brandOrange
import org.bhargav.jansho.theme.secondaryLight
import org.bhargav.jansho.util.asMoney
import org.bhargav.jansho.util.asQuantity
import org.jetbrains.compose.resources.stringResource
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.action_edit
import org.bhargav.jansho.generated.resources.all_well_stocked
import org.bhargav.jansho.generated.resources.create_order
import org.bhargav.jansho.generated.resources.dashboard_greeting
import org.bhargav.jansho.generated.resources.dashboard_item_count
import org.bhargav.jansho.generated.resources.dashboard_subtitle
import org.bhargav.jansho.generated.resources.shopkeeper_fallback
import org.bhargav.jansho.generated.resources.inv_tab_low
import org.bhargav.jansho.generated.resources.low_stock_count
import org.bhargav.jansho.generated.resources.no_orders_yet
import org.bhargav.jansho.generated.resources.online_orders_title
import org.bhargav.jansho.generated.resources.orders_workspace_title
import org.bhargav.jansho.generated.resources.pos_home_quick_actions
import org.bhargav.jansho.generated.resources.pos_more_borrowers_title
import org.bhargav.jansho.generated.resources.printer_title
import org.bhargav.jansho.generated.resources.recent_orders_subtitle
import org.bhargav.jansho.generated.resources.recent_orders_title
import org.bhargav.jansho.generated.resources.reports_title
import org.bhargav.jansho.generated.resources.sales_orders
import org.bhargav.jansho.generated.resources.sales_revenue
import org.bhargav.jansho.generated.resources.show_full_low_stock
import org.bhargav.jansho.generated.resources.stock_left

/** Landscape / tablet POS home: KPIs on top, actions + stock on the left, recent bills on the right. */
@Composable
internal fun PosWideHomeTab(
    data: DashboardData,
    access: ShopAccess,
    billing: ShopBillingDto?,
    udhaarDue: Double?,
    onCreateOrder: () -> Unit,
    onEditOrder: (String) -> Unit,
    onOpenOrder: (String) -> Unit,
    onOpenOrdersWorkspace: () -> Unit,
    onOpenOnlineOrders: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenPrinter: () -> Unit,
    onOpenBorrowers: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenProduct: (String) -> Unit,
    onShowLowStockList: () -> Unit,
    onOpenSubscription: () -> Unit,
) {
    val canBill = access.can(ShopPermission.BILLING)
    val canReports = access.can(ShopPermission.VIEW_REPORTS)
    val canOnline = access.can(ShopPermission.ONLINE_ORDERS)
    val newOnline = rememberNewOnlineOrderCount()
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val userName = data.userName.ifBlank { stringResource(Res.string.shopkeeper_fallback) }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(Res.string.dashboard_greeting, userName),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(Res.string.dashboard_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SubscriptionRenewBanner(billing, onOpenSubscription)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (canReports) {
                WideKpi(
                    label = stringResource(Res.string.sales_orders),
                    value = data.todaySales.orderCount.toString(),
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    colors = listOf(brandBlue, brandBlueBright),
                    modifier = Modifier.weight(1f),
                )
                WideKpi(
                    label = stringResource(Res.string.sales_revenue),
                    value = data.todaySales.totalValue.asMoney(),
                    icon = Icons.Default.CurrencyRupee,
                    colors = listOf(secondaryLight, brandOrange),
                    modifier = Modifier.weight(1f),
                )
            }
            WideKpi(
                label = stringResource(Res.string.inv_tab_low),
                value = data.lowStockTotalCount.toString(),
                icon = Icons.Default.Inventory2,
                colors = listOf(Color(0xFFEF6C00), Color(0xFFF9A825)),
                modifier = Modifier.weight(1f),
                onClick = onShowLowStockList,
            )
            if (canOnline) {
                WideKpi(
                    label = stringResource(Res.string.online_orders_title),
                    value = newOnline.toString(),
                    icon = Icons.Default.ShoppingBag,
                    colors = listOf(Color(0xFF2E7D32), Color(0xFF00897B)),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenOnlineOrders,
                    badge = newOnline,
                )
            }
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier.weight(0.36f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (canBill) {
                    Button(onClick = onCreateOrder, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(
                            stringResource(Res.string.create_order),
                            modifier = Modifier.padding(start = 8.dp),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                SectionCard(title = stringResource(Res.string.pos_home_quick_actions), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canBill) {
                            QuickActionRow(Icons.AutoMirrored.Filled.ReceiptLong, stringResource(Res.string.orders_workspace_title), onOpenOrdersWorkspace)
                        }
                        if (canOnline) {
                            QuickActionRow(
                                Icons.Default.ShoppingBag,
                                stringResource(Res.string.online_orders_title),
                                onOpenOnlineOrders,
                                badge = { NewOrdersBadge(newOnline) },
                            )
                        }
                        if (canReports) {
                            QuickActionRow(Icons.Default.BarChart, stringResource(Res.string.reports_title), onOpenReports)
                        }
                        if (canReports || canBill) {
                            QuickActionRow(
                                Icons.Default.AccountBalanceWallet,
                                stringResource(Res.string.pos_more_borrowers_title),
                                onOpenBorrowers,
                                trailing = udhaarDue?.asMoney(),
                            )
                        }
                        if (access.can(ShopPermission.INVENTORY)) {
                            QuickActionRow(Icons.Default.Inventory2, stringResource(Res.string.inv_tab_low), onOpenInventory)
                        }
                        if (canBill || access.can(ShopPermission.PRINT_REPORTS) || access.can(ShopPermission.SETTINGS)) {
                            QuickActionRow(Icons.Default.Print, stringResource(Res.string.printer_title), onOpenPrinter)
                        }
                    }
                }
                SectionCard(
                    title = stringResource(Res.string.low_stock_count, data.lowStockTotalCount),
                    modifier = Modifier.fillMaxWidth(),
                    action = {
                        Text(
                            stringResource(Res.string.show_full_low_stock),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable(onClick = onShowLowStockList),
                        )
                    },
                ) {
                    if (data.lowStockItems.isEmpty()) {
                        Text(
                            stringResource(Res.string.all_well_stocked),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            data.lowStockItems.take(6).forEach { product ->
                                LowStockWideRow(product, onOpenProduct)
                            }
                        }
                    }
                }
            }
            Surface(
                modifier = Modifier.weight(0.64f).fillMaxHeight(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
            ) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(Res.string.recent_orders_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                stringResource(Res.string.recent_orders_subtitle, data.recentOrders.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (canBill) {
                            Text(
                                stringResource(Res.string.orders_workspace_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable(onClick = onOpenOrdersWorkspace),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (data.recentOrders.isEmpty()) {
                        Text(
                            stringResource(Res.string.no_orders_yet),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(data.recentOrders, key = { it.id }) { order ->
                                WideOrderRow(order, canBill, onOpenOrder, onEditOrder)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WideKpi(
    label: String,
    value: String,
    icon: ImageVector,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    badge: Int = 0,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(colors))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.weight(1f))
            if (badge > 0) NewOrdersBadge(badge)
        }
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    trailing: String? = null,
    badge: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        badge?.invoke()
        trailing?.let {
            Text(it, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun LowStockWideRow(product: Product, onOpenProduct: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onOpenProduct(product.id) }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(product.localizedName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(Res.string.stock_left, product.totalStock.asQuantity(), product.unit.localizedLabel()),
                style = MaterialTheme.typography.labelSmall,
                color = product.stockLevel.color(),
            )
        }
    }
}

@Composable
private fun WideOrderRow(
    order: OrderSummary,
    canBill: Boolean,
    onOpenOrder: (String) -> Unit,
    onEditOrder: (String) -> Unit,
) {
    val name = localizeCustomerName(order.customerName)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable { onOpenOrder(order.id) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(formatPrintDateTime(order.createdAtEpochMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(order.totalValue.asMoney(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(Res.string.dashboard_item_count, order.itemCount), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (canBill) {
            FilledTonalIconButton(onClick = { onEditOrder(order.id) }) {
                Icon(Icons.Default.Edit, contentDescription = stringResource(Res.string.action_edit), modifier = Modifier.size(18.dp))
            }
        }
    }
}
