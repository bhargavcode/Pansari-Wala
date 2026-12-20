package org.bhargav.jansho.master

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.engage_actions
import org.bhargav.jansho.generated.resources.engage_chart_bar
import org.bhargav.jansho.generated.resources.engage_chart_line
import org.bhargav.jansho.generated.resources.engage_chart_pie
import org.bhargav.jansho.generated.resources.engage_filter_pin
import org.bhargav.jansho.generated.resources.engage_filter_shop
import org.bhargav.jansho.generated.resources.engage_journey
import org.bhargav.jansho.generated.resources.engage_journey_row
import org.bhargav.jansho.generated.resources.engage_next
import org.bhargav.jansho.generated.resources.engage_none
import org.bhargav.jansho.generated.resources.engage_page
import org.bhargav.jansho.generated.resources.engage_prev
import org.bhargav.jansho.generated.resources.engage_slot_line
import org.bhargav.jansho.generated.resources.engage_slots
import org.bhargav.jansho.generated.resources.sponsor_price
import org.bhargav.jansho.generated.resources.engage_apply
import org.bhargav.jansho.generated.resources.engage_analytics
import org.bhargav.jansho.generated.resources.engage_audience_all
import org.bhargav.jansho.generated.resources.engage_audience_cart
import org.bhargav.jansho.generated.resources.engage_audience_inactive
import org.bhargav.jansho.generated.resources.engage_audience_label
import org.bhargav.jansho.generated.resources.engage_audience_onboard
import org.bhargav.jansho.generated.resources.engage_audience_product
import org.bhargav.jansho.generated.resources.engage_audience_recent
import org.bhargav.jansho.generated.resources.engage_audience_shop
import org.bhargav.jansho.generated.resources.engage_campaign_hint
import org.bhargav.jansho.generated.resources.engage_campaigns
import org.bhargav.jansho.generated.resources.engage_disable
import org.bhargav.jansho.generated.resources.engage_cart_delay
import org.bhargav.jansho.generated.resources.engage_cart_nudge
import org.bhargav.jansho.generated.resources.engage_dropoffs
import org.bhargav.jansho.generated.resources.engage_flashes
import org.bhargav.jansho.generated.resources.engage_flash_cooldown
import org.bhargav.jansho.generated.resources.engage_flash_days
import org.bhargav.jansho.generated.resources.engage_flash_max
import org.bhargav.jansho.generated.resources.engage_flash_start
import org.bhargav.jansho.generated.resources.engage_image
import org.bhargav.jansho.generated.resources.engage_maintenance
import org.bhargav.jansho.generated.resources.engage_maintenance_message
import org.bhargav.jansho.generated.resources.engage_message
import org.bhargav.jansho.generated.resources.engage_no_data
import org.bhargav.jansho.generated.resources.engage_onboard_delay
import org.bhargav.jansho.generated.resources.engage_onboard_nudge
import org.bhargav.jansho.generated.resources.engage_product_name
import org.bhargav.jansho.generated.resources.engage_run_minutes
import org.bhargav.jansho.generated.resources.engage_run_now
import org.bhargav.jansho.generated.resources.engage_save
import org.bhargav.jansho.generated.resources.engage_saved
import org.bhargav.jansho.generated.resources.engage_schedule
import org.bhargav.jansho.generated.resources.engage_screen
import org.bhargav.jansho.generated.resources.engage_sent
import org.bhargav.jansho.generated.resources.engage_shop_id
import org.bhargav.jansho.generated.resources.engage_stat_active
import org.bhargav.jansho.generated.resources.engage_stat_carts
import org.bhargav.jansho.generated.resources.engage_stat_nudges
import org.bhargav.jansho.generated.resources.engage_stat_onboarding
import org.bhargav.jansho.generated.resources.engage_title_field
import org.bhargav.jansho.generated.resources.engage_top_exit
import org.bhargav.jansho.generated.resources.master_engage_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.getString

private val AUDIENCES = listOf(
    "ALL" to Res.string.engage_audience_all,
    "OPEN_CART" to Res.string.engage_audience_cart,
    "TOP_PRODUCT" to Res.string.engage_audience_product,
    "RECENT_ORDER" to Res.string.engage_audience_recent,
    "INACTIVE" to Res.string.engage_audience_inactive,
    "SHOP_VISIT" to Res.string.engage_audience_shop,
    "ONBOARDING" to Res.string.engage_audience_onboard,
)

private val ACTIONS = listOf(
    "home", "cart", "orders", "checkout", "shop", "offers", "onboard",
    "reports", "inventory", "online", "earnings", "credit",
)

@Composable
internal fun EngageScreen(token: String, onStatus: (String) -> Unit) {
    val api = remember { MasterApi() }
    val scope = rememberCoroutineScope()
    var days by remember { mutableIntStateOf(7) }
    var bundle by remember { mutableStateOf(EngageAdminDto()) }
    var settings by remember { mutableStateOf(EngageSettingsDto()) }
    var loaded by remember { mutableStateOf(false) }

    suspend fun reload() {
        val next = api.engagement(token, days)
        bundle = next
        if (!loaded) {
            settings = next.settings
            loaded = true
        }
    }
    LaunchedEffect(token, days) {
        runCatching { reload() }.onFailure { onStatus(it.message.orEmpty()) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        MasterTopBar(stringResource(Res.string.master_engage_title))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MasterSectionCard(title = stringResource(Res.string.engage_maintenance)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(checked = settings.maintenanceEnabled, onCheckedChange = { settings = settings.copy(maintenanceEnabled = it) })
                    Text(stringResource(Res.string.engage_maintenance))
                }
                OutlinedTextField(
                    value = settings.maintenanceMessage,
                    onValueChange = { settings = settings.copy(maintenanceMessage = it) },
                    label = { Text(stringResource(Res.string.engage_maintenance_message)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(checked = settings.abandonedCartEnabled, onCheckedChange = { settings = settings.copy(abandonedCartEnabled = it) })
                    Text(stringResource(Res.string.engage_cart_nudge))
                }
                NumberField(stringResource(Res.string.engage_cart_delay), settings.abandonedCartDelayMinutes) {
                    settings = settings.copy(abandonedCartDelayMinutes = it)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(checked = settings.onboardingNudgeEnabled, onCheckedChange = { settings = settings.copy(onboardingNudgeEnabled = it) })
                    Text(stringResource(Res.string.engage_onboard_nudge))
                }
                NumberField(stringResource(Res.string.engage_onboard_delay), settings.onboardingNudgeDelayMinutes) {
                    settings = settings.copy(onboardingNudgeDelayMinutes = it)
                }
                Button(onClick = {
                    scope.launch {
                        runCatching {
                            api.saveEngagementSettings(token, settings)
                            onStatus(getString(Res.string.engage_saved))
                            reload()
                        }.onFailure { onStatus(it.message.orEmpty()) }
                    }
                }) { Text(stringResource(Res.string.engage_save)) }
            }

            MasterSectionCard(title = stringResource(Res.string.engage_analytics)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = days == 7, onClick = { days = 7 }, label = { Text("7") })
                    FilterChip(selected = days == 30, onClick = { days = 30 }, label = { Text("30") })
                }
                val stats = bundle.analytics
                Text(stringResource(Res.string.engage_stat_active, stats.activeToday))
                Text(stringResource(Res.string.engage_stat_carts, stats.openCarts))
                Text(stringResource(Res.string.engage_stat_onboarding, stats.onboardingOpen))
                Text(stringResource(Res.string.engage_stat_nudges, stats.cartNudges))
                if (stats.topExitScreen.isNotBlank()) {
                    Text(stringResource(Res.string.engage_top_exit, stats.topExitScreen, stats.topExitRate), fontWeight = FontWeight.SemiBold)
                }
                Text(stringResource(Res.string.engage_screen), style = MaterialTheme.typography.titleSmall)
                if (stats.screens.isEmpty()) Text(stringResource(Res.string.engage_no_data))
                stats.screens.forEach { row ->
                    Text("${row.app} · ${row.screen} — ${row.views} / ${row.exits}")
                }
                Text(stringResource(Res.string.engage_dropoffs), style = MaterialTheme.typography.titleSmall)
                if (stats.dropoffs.isEmpty()) Text(stringResource(Res.string.engage_no_data))
                stats.dropoffs.take(30).forEach { row ->
                    Text("${row.app} · ${row.screen} · ${row.userId}")
                }
            }

            JourneyPanel(token, days)
            CampaignCard(token, bundle.campaigns, onStatus) { scope.launch { runCatching { reload() } } }
            FlashCard(token, bundle.flashes, onStatus) { scope.launch { runCatching { reload() } } }
        }
    }
}

@Composable
private fun CampaignCard(token: String, existing: List<CampaignDto>, onStatus: (String) -> Unit, onSaved: () -> Unit) {
    val api = remember { MasterApi() }
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var image by remember { mutableStateOf("") }
    var product by remember { mutableStateOf("") }
    var audience by remember { mutableStateOf("ALL") }
    var action by remember { mutableStateOf("home") }
    var shopId by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("0") }
    MasterSectionCard(title = stringResource(Res.string.engage_campaigns)) {
        Text(stringResource(Res.string.engage_campaign_hint), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(title, { title = it }, label = { Text(stringResource(Res.string.engage_title_field)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(body, { body = it }, label = { Text(stringResource(Res.string.engage_message)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(image, { image = it }, label = { Text(stringResource(Res.string.engage_image)) }, modifier = Modifier.fillMaxWidth())
        AudienceMenu(audience) { audience = it }
        if (audience == "TOP_PRODUCT") {
            OutlinedTextField(product, { product = it }, label = { Text(stringResource(Res.string.engage_product_name)) }, modifier = Modifier.fillMaxWidth())
        }
        ActionChips(action) { action = it }
        OutlinedTextField(shopId, { shopId = it }, label = { Text(stringResource(Res.string.engage_shop_id)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(minutes, { minutes = it.filter { ch -> ch.isDigit() }.take(5) }, label = { Text(stringResource(Res.string.engage_run_minutes)) }, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            scope.launch {
                runCatching {
                    api.saveCampaign(
                        token,
                        CampaignWriteDto(title, body, image, audience, product, action, shopId, minutes.toIntOrNull() ?: 0),
                    )
                    title = ""
                    body = ""
                    onStatus(getString(Res.string.engage_saved))
                    onSaved()
                }.onFailure { onStatus(it.message.orEmpty()) }
            }
        }) { Text(stringResource(Res.string.engage_schedule)) }
        existing.forEach { campaign ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${campaign.status} · ${campaign.title} · ${campaign.sentCount}", modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    scope.launch {
                        runCatching {
                            val sent = api.runCampaign(token, campaign.id)
                            onStatus(getString(Res.string.engage_sent, sent))
                            onSaved()
                        }.onFailure { onStatus(it.message.orEmpty()) }
                    }
                }) { Text(stringResource(Res.string.engage_run_now)) }
            }
        }
    }
}

@Composable
private fun FlashCard(token: String, existing: List<FlashAdminDto>, onStatus: (String) -> Unit, onSaved: () -> Unit) {
    val api = remember { MasterApi() }
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var image by remember { mutableStateOf("") }
    var action by remember { mutableStateOf("home") }
    var shopId by remember { mutableStateOf("") }
    var app by remember { mutableStateOf("USER") }
    var maxShows by remember { mutableStateOf("3") }
    var cooldown by remember { mutableStateOf("24") }
    var startHours by remember { mutableStateOf("0") }
    var days by remember { mutableStateOf("7") }
    MasterSectionCard(title = stringResource(Res.string.engage_flashes)) {
        OutlinedTextField(title, { title = it }, label = { Text(stringResource(Res.string.engage_title_field)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(body, { body = it }, label = { Text(stringResource(Res.string.engage_message)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(image, { image = it }, label = { Text(stringResource(Res.string.engage_image)) }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("USER", "POS", "DELIVERY", "ALL").forEach { value ->
                FilterChip(selected = app == value, onClick = { app = value }, label = { Text(value) })
            }
        }
        ActionChips(action) { action = it }
        OutlinedTextField(shopId, { shopId = it }, label = { Text(stringResource(Res.string.engage_shop_id)) }, modifier = Modifier.fillMaxWidth())
        NumberText(stringResource(Res.string.engage_flash_max), maxShows) { maxShows = it }
        NumberText(stringResource(Res.string.engage_flash_cooldown), cooldown) { cooldown = it }
        NumberText(stringResource(Res.string.engage_flash_start), startHours) { startHours = it }
        NumberText(stringResource(Res.string.engage_flash_days), days) { days = it }
        Button(onClick = {
            scope.launch {
                runCatching {
                    api.saveFlash(
                        token,
                        FlashWriteDto(
                            title = title,
                            body = body,
                            imageUrl = image,
                            action = action,
                            shopId = shopId,
                            app = app,
                            maxShows = maxShows.toIntOrNull() ?: 3,
                            cooldownHours = cooldown.toIntOrNull() ?: 24,
                            startInHours = startHours.toIntOrNull() ?: 0,
                            durationDays = days.toIntOrNull() ?: 7,
                        ),
                    )
                    title = ""
                    body = ""
                    onStatus(getString(Res.string.engage_saved))
                    onSaved()
                }.onFailure { onStatus(it.message.orEmpty()) }
            }
        }) { Text(stringResource(Res.string.engage_save)) }
        existing.forEach { flash ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${flash.app} · ${flash.title} · ${flash.action}", modifier = Modifier.weight(1f))
                if (flash.enabled) {
                    TextButton(onClick = {
                        scope.launch {
                            runCatching {
                                api.saveFlash(
                                    token,
                                    FlashWriteDto(
                                        id = flash.id,
                                        title = flash.title,
                                        body = flash.body,
                                        imageUrl = flash.imageUrl,
                                        action = flash.action,
                                        shopId = flash.shopId,
                                        app = flash.app,
                                        maxShows = flash.maxShows,
                                        cooldownHours = flash.cooldownHours,
                                        enabled = false,
                                    ),
                                )
                                onSaved()
                            }.onFailure { onStatus(it.message.orEmpty()) }
                        }
                    }) { Text(stringResource(Res.string.engage_disable)) }
                }
            }
        }
    }
}

@Composable
private fun JourneyPanel(token: String, days: Int) {
    val api = remember { MasterApi() }
    var shop by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var appliedShop by remember { mutableStateOf("") }
    var appliedPin by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(0) }
    var chart by remember { mutableStateOf("line") }
    var journey by remember { mutableStateOf(EngageJourneyDto()) }
    var slots by remember { mutableStateOf(emptyList<SponsorSlotDto>()) }
    LaunchedEffect(token) {
        slots = runCatching { api.sponsorSlots(token) }.getOrDefault(emptyList())
    }
    LaunchedEffect(token, days, appliedShop, appliedPin, page) {
        journey = runCatching { api.engagementJourney(token, days, appliedShop, appliedPin, page) }.getOrDefault(EngageJourneyDto())
    }
    MasterSectionCard(title = stringResource(Res.string.engage_journey)) {
        OutlinedTextField(shop, { shop = it.take(64) }, label = { Text(stringResource(Res.string.engage_filter_shop)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(pin, { pin = it.filter { ch -> ch.isDigit() }.take(6) }, label = { Text(stringResource(Res.string.engage_filter_pin)) }, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            appliedShop = shop.trim()
            appliedPin = pin.trim()
            page = 0
        }) { Text(stringResource(Res.string.engage_apply)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = chart == "pie", onClick = { chart = "pie" }, label = { Text(stringResource(Res.string.engage_chart_pie)) })
            FilterChip(selected = chart == "line", onClick = { chart = "line" }, label = { Text(stringResource(Res.string.engage_chart_line)) })
            FilterChip(selected = chart == "bar", onClick = { chart = "bar" }, label = { Text(stringResource(Res.string.engage_chart_bar)) })
        }
        val color = MaterialTheme.colorScheme.primary
        when (chart) {
            "pie" -> PieChart(journey.screens.map { it.screen to it.views.toFloat() }, color)
            "bar" -> BarChart(journey.screens.map { it.views.toFloat() }, color)
            else -> LineChart(journey.points.map { it.views.toFloat() }, color)
        }
        Text(stringResource(Res.string.engage_page, page + 1, journey.total))
        journey.rows.forEach { row ->
            Text(
                stringResource(
                    Res.string.engage_journey_row,
                    formatEpochDate(row.at),
                    row.app,
                    row.screen,
                    row.shopId.ifBlank { stringResource(Res.string.engage_none) },
                    row.pincode.ifBlank { stringResource(Res.string.engage_none) },
                ),
            )
        }
        if (journey.rows.isEmpty()) Text(stringResource(Res.string.engage_no_data))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { if (page > 0) page -= 1 }, enabled = page > 0) { Text(stringResource(Res.string.engage_prev)) }
            TextButton(onClick = { if ((page + 1) * 8 < journey.total) page += 1 }, enabled = (page + 1) * 8 < journey.total) {
                Text(stringResource(Res.string.engage_next))
            }
        }
        Text(stringResource(Res.string.engage_slots), style = MaterialTheme.typography.titleSmall)
        if (slots.isEmpty()) Text(stringResource(Res.string.engage_no_data))
        slots.forEach { slot ->
            Text(
                stringResource(
                    Res.string.engage_slot_line,
                    slot.position,
                    slot.shopName,
                    slot.category,
                    slot.radiusKm.toInt(),
                    stringResource(Res.string.sponsor_price, slot.chargeInr.toString()),
                    formatEpochDate(slot.expiresAt),
                ),
            )
        }
    }
}

@Composable
private fun LineChart(values: List<Float>, color: Color) {
    if (values.isEmpty()) return
    val max = values.max().coerceAtLeast(1f)
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
        val step = if (values.size <= 1) size.width else size.width / (values.size - 1)
        values.forEachIndexed { index, value ->
            if (index == 0) return@forEachIndexed
            val y1 = size.height - (values[index - 1] / max) * size.height
            val y2 = size.height - (value / max) * size.height
            drawLine(color, Offset(step * (index - 1), y1), Offset(step * index, y2), strokeWidth = 4f)
        }
    }
}

@Composable
private fun BarChart(values: List<Float>, color: Color) {
    if (values.isEmpty()) return
    val max = values.max().coerceAtLeast(1f)
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
        val gap = 8f
        val bar = (size.width - gap * values.size) / values.size
        values.forEachIndexed { index, value ->
            val h = (value / max) * size.height
            drawRoundRect(
                color,
                topLeft = Offset(index * (bar + gap), size.height - h),
                size = Size(bar, h),
                cornerRadius = CornerRadius(8f, 8f),
            )
        }
    }
}

@Composable
private fun PieChart(slices: List<Pair<String, Float>>, color: Color) {
    val total = slices.sumOf { it.second.toDouble() }.toFloat()
    if (total <= 0f) return
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
        val diameter = size.height
        var start = -90f
        slices.forEachIndexed { index, slice ->
            val sweep = 360f * (slice.second / total)
            drawArc(
                color = color.copy(alpha = (1f - index * 0.1f).coerceIn(0.35f, 1f)),
                startAngle = start,
                sweepAngle = sweep,
                useCenter = true,
                size = Size(diameter, diameter),
            )
            start += sweep
        }
    }
    slices.take(6).forEach { (name, value) -> Text("$name · ${value.toInt()}") }
}

@Composable
private fun AudienceMenu(selected: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = AUDIENCES.firstOrNull { it.first == selected }?.second ?: Res.string.engage_audience_all
    Text(stringResource(Res.string.engage_audience_label))
    Box {
        OutlinedButton(onClick = { open = true }) { Text(stringResource(label)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            AUDIENCES.forEach { (id, text) ->
                DropdownMenuItem(
                    text = { Text(stringResource(text)) },
                    onClick = { onSelect(id); open = false },
                )
            }
        }
    }
}

@Composable
private fun ActionChips(selected: String, onSelect: (String) -> Unit) {
    Text(stringResource(Res.string.engage_actions))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ACTIONS.take(6).forEach { value ->
            FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(value) })
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ACTIONS.drop(6).forEach { value ->
            FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(value) })
        }
    }
}

@Composable
private fun NumberField(label: String, value: Int, onChange: (Int) -> Unit) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { raw -> onChange(raw.filter { it.isDigit() }.take(5).toIntOrNull() ?: 0) },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun NumberText(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() }.take(5)) },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
    )
}
