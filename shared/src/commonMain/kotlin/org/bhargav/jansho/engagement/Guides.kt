package org.bhargav.jansho.engagement

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.guide_got_it
import org.bhargav.jansho.generated.resources.guide_delivery_earnings_body
import org.bhargav.jansho.generated.resources.guide_delivery_earnings_title
import org.bhargav.jansho.generated.resources.guide_delivery_home_body
import org.bhargav.jansho.generated.resources.guide_delivery_home_title
import org.bhargav.jansho.generated.resources.guide_delivery_job_body
import org.bhargav.jansho.generated.resources.guide_delivery_job_title
import org.bhargav.jansho.generated.resources.guide_library_title
import org.bhargav.jansho.generated.resources.guide_pos_dashboard_body
import org.bhargav.jansho.generated.resources.guide_pos_dashboard_title
import org.bhargav.jansho.generated.resources.guide_pos_inventory_body
import org.bhargav.jansho.generated.resources.guide_pos_inventory_title
import org.bhargav.jansho.generated.resources.guide_pos_online_body
import org.bhargav.jansho.generated.resources.guide_pos_online_title
import org.bhargav.jansho.generated.resources.guide_pos_order_body
import org.bhargav.jansho.generated.resources.guide_pos_order_title
import org.bhargav.jansho.generated.resources.guide_pos_orders_body
import org.bhargav.jansho.generated.resources.guide_pos_orders_title
import org.bhargav.jansho.generated.resources.guide_pos_printer_body
import org.bhargav.jansho.generated.resources.guide_pos_printer_title
import org.bhargav.jansho.generated.resources.guide_pos_reports_body
import org.bhargav.jansho.generated.resources.guide_pos_reports_title
import org.bhargav.jansho.generated.resources.guide_pos_settings_body
import org.bhargav.jansho.generated.resources.guide_pos_settings_title
import org.bhargav.jansho.generated.resources.guide_pos_suppliers_body
import org.bhargav.jansho.generated.resources.guide_pos_suppliers_title
import org.bhargav.jansho.generated.resources.guide_pos_udhaar_body
import org.bhargav.jansho.generated.resources.guide_pos_udhaar_title
import org.bhargav.jansho.generated.resources.guide_show_again
import org.bhargav.jansho.generated.resources.guide_user_address_body
import org.bhargav.jansho.generated.resources.guide_user_address_title
import org.bhargav.jansho.generated.resources.guide_user_cart_body
import org.bhargav.jansho.generated.resources.guide_user_cart_title
import org.bhargav.jansho.generated.resources.guide_user_checkout_body
import org.bhargav.jansho.generated.resources.guide_user_checkout_title
import org.bhargav.jansho.generated.resources.guide_user_credit_body
import org.bhargav.jansho.generated.resources.guide_user_credit_title
import org.bhargav.jansho.generated.resources.guide_user_home_body
import org.bhargav.jansho.generated.resources.guide_user_home_title
import org.bhargav.jansho.generated.resources.guide_user_offers_body
import org.bhargav.jansho.generated.resources.guide_user_offers_title
import org.bhargav.jansho.generated.resources.guide_user_orders_body
import org.bhargav.jansho.generated.resources.guide_user_orders_title
import org.bhargav.jansho.generated.resources.guide_user_product_body
import org.bhargav.jansho.generated.resources.guide_user_product_title
import org.bhargav.jansho.generated.resources.guide_user_profile_body
import org.bhargav.jansho.generated.resources.guide_user_profile_title
import org.bhargav.jansho.generated.resources.guide_user_shop_body
import org.bhargav.jansho.generated.resources.guide_user_shop_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

data class GuideEntry(
    val id: String,
    val app: String,
    val screen: String,
    val title: StringResource,
    val body: StringResource,
)

/** Shown once per screen, the first time that screen is opened. Replay from the guide library. */
val FeatureGuides: List<GuideEntry> = listOf(
    GuideEntry("pos_dashboard", "POS", "dashboard", Res.string.guide_pos_dashboard_title, Res.string.guide_pos_dashboard_body),
    GuideEntry("pos_inventory", "POS", "inventory_list", Res.string.guide_pos_inventory_title, Res.string.guide_pos_inventory_body),
    GuideEntry("pos_order", "POS", "order_editor", Res.string.guide_pos_order_title, Res.string.guide_pos_order_body),
    GuideEntry("pos_orders", "POS", "orders_workspace", Res.string.guide_pos_orders_title, Res.string.guide_pos_orders_body),
    GuideEntry("pos_online", "POS", "online_orders", Res.string.guide_pos_online_title, Res.string.guide_pos_online_body),
    GuideEntry("pos_reports", "POS", "reports", Res.string.guide_pos_reports_title, Res.string.guide_pos_reports_body),
    GuideEntry("pos_printer", "POS", "printer_settings", Res.string.guide_pos_printer_title, Res.string.guide_pos_printer_body),
    GuideEntry("pos_suppliers", "POS", "suppliers", Res.string.guide_pos_suppliers_title, Res.string.guide_pos_suppliers_body),
    GuideEntry("pos_udhaar", "POS", "borrowers", Res.string.guide_pos_udhaar_title, Res.string.guide_pos_udhaar_body),
    GuideEntry("pos_settings", "POS", "settings", Res.string.guide_pos_settings_title, Res.string.guide_pos_settings_body),
    GuideEntry("user_home", "USER", "home", Res.string.guide_user_home_title, Res.string.guide_user_home_body),
    GuideEntry("user_shop", "USER", "shop", Res.string.guide_user_shop_title, Res.string.guide_user_shop_body),
    GuideEntry("user_product", "USER", "product", Res.string.guide_user_product_title, Res.string.guide_user_product_body),
    GuideEntry("user_cart", "USER", "cart", Res.string.guide_user_cart_title, Res.string.guide_user_cart_body),
    GuideEntry("user_checkout", "USER", "checkout", Res.string.guide_user_checkout_title, Res.string.guide_user_checkout_body),
    GuideEntry("user_orders", "USER", "orders", Res.string.guide_user_orders_title, Res.string.guide_user_orders_body),
    GuideEntry("user_address", "USER", "address", Res.string.guide_user_address_title, Res.string.guide_user_address_body),
    GuideEntry("user_credit", "USER", "credit", Res.string.guide_user_credit_title, Res.string.guide_user_credit_body),
    GuideEntry("user_offers", "USER", "offers", Res.string.guide_user_offers_title, Res.string.guide_user_offers_body),
    GuideEntry("user_profile", "USER", "profile_name", Res.string.guide_user_profile_title, Res.string.guide_user_profile_body),
    GuideEntry("delivery_home", "DELIVERY", "home", Res.string.guide_delivery_home_title, Res.string.guide_delivery_home_body),
    GuideEntry("delivery_job", "DELIVERY", "navigate_store", Res.string.guide_delivery_job_title, Res.string.guide_delivery_job_body),
    GuideEntry("delivery_earnings", "DELIVERY", "earnings", Res.string.guide_delivery_earnings_title, Res.string.guide_delivery_earnings_body),
)

fun guideFor(app: String, screen: String, seen: Set<String>): GuideEntry? =
    FeatureGuides.firstOrNull { it.app == app && it.screen == screen && it.id !in seen }

@Composable
fun GuideCatalogCard(app: String, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth().clickable { open = true },
    ) {
        Text(
            stringResource(Res.string.guide_library_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(Res.string.guide_library_title)) },
            text = { GuideCatalogList(app) },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(Res.string.guide_got_it)) }
            },
        )
    }
}

@Composable
fun GuideCatalogList(app: String, modifier: Modifier = Modifier) {
    val prefs = koinInject<AppPreferences>()
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf<GuideEntry?>(null) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(Res.string.guide_library_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        FeatureGuides.filter { it.app == app }.forEach { guide ->
            TextButton(onClick = { open = guide }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(guide.title), modifier = Modifier.fillMaxWidth())
            }
        }
    }
    open?.let { guide ->
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text(stringResource(guide.title)) },
            text = { Text(stringResource(guide.body)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { prefs.clearGuideSeen(guide.id) }
                    open = null
                }) { Text(stringResource(Res.string.guide_show_again)) }
            },
            dismissButton = {
                TextButton(onClick = { open = null }) { Text(stringResource(Res.string.guide_got_it)) }
            },
        )
    }
}
