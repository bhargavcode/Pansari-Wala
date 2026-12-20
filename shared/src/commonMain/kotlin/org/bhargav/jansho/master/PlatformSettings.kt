package org.bhargav.jansho.master

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.ui.semantics.Role
import org.jetbrains.compose.resources.StringResource
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.master_change_password
import org.bhargav.jansho.generated.resources.master_confirm_password
import org.bhargav.jansho.generated.resources.master_current_password
import org.bhargav.jansho.generated.resources.master_customer_charges
import org.bhargav.jansho.generated.resources.master_default_delivery_radius
import org.bhargav.jansho.generated.resources.master_delivery_per_km
import org.bhargav.jansho.generated.resources.master_delivery_surcharge
import org.bhargav.jansho.generated.resources.master_free_delivery_above
import org.bhargav.jansho.generated.resources.master_invalid_number
import org.bhargav.jansho.generated.resources.master_last_updated
import org.bhargav.jansho.generated.resources.master_max_delivery_charge
import org.bhargav.jansho.generated.resources.master_min_delivery_charge
import org.bhargav.jansho.generated.resources.master_min_order_value
import org.bhargav.jansho.generated.resources.master_min_user_search_radius
import org.bhargav.jansho.generated.resources.master_sponsor_hint
import org.bhargav.jansho.generated.resources.master_sponsor_max
import org.bhargav.jansho.generated.resources.master_sponsor_max_days
import org.bhargav.jansho.generated.resources.master_sponsor_min_days
import org.bhargav.jansho.generated.resources.master_sponsor_step
import org.bhargav.jansho.generated.resources.master_sponsor_title
import org.bhargav.jansho.generated.resources.master_new_password
import org.bhargav.jansho.generated.resources.master_offer_ttl_min
import org.bhargav.jansho.generated.resources.master_online_ordering
import org.bhargav.jansho.generated.resources.master_online_ordering_hint
import org.bhargav.jansho.generated.resources.master_partner_payout_per_km
import org.bhargav.jansho.generated.resources.master_partner_registration
import org.bhargav.jansho.generated.resources.master_partner_ring_km
import org.bhargav.jansho.generated.resources.master_partner_settings
import org.bhargav.jansho.generated.resources.master_password_changed
import org.bhargav.jansho.generated.resources.master_password_mismatch
import org.bhargav.jansho.generated.resources.master_paused_message
import org.bhargav.jansho.generated.resources.master_payment_mode_cashfree
import org.bhargav.jansho.generated.resources.master_payment_mode_cashfree_hint
import org.bhargav.jansho.generated.resources.master_payment_mode_direct_upi
import org.bhargav.jansho.generated.resources.master_payment_mode_direct_upi_hint
import org.bhargav.jansho.generated.resources.master_payment_mode_razorpay
import org.bhargav.jansho.generated.resources.master_payment_mode_razorpay_hint
import org.bhargav.jansho.generated.resources.master_payment_not_configured
import org.bhargav.jansho.generated.resources.master_payment_window
import org.bhargav.jansho.generated.resources.master_payments_hint
import org.bhargav.jansho.generated.resources.master_payments_title
import org.bhargav.jansho.generated.resources.master_platform_fee
import org.bhargav.jansho.generated.resources.master_quote_customer_pays
import org.bhargav.jansho.generated.resources.master_quote_delivery
import org.bhargav.jansho.generated.resources.master_quote_partner_earns
import org.bhargav.jansho.generated.resources.master_quote_platform_fee
import org.bhargav.jansho.generated.resources.master_quote_preview
import org.bhargav.jansho.generated.resources.master_save
import org.bhargav.jansho.generated.resources.master_save_changes
import org.bhargav.jansho.generated.resources.master_settings_saved
import org.bhargav.jansho.generated.resources.master_shop_defaults
import org.bhargav.jansho.generated.resources.master_heavy_hint
import org.bhargav.jansho.generated.resources.master_heavy_max
import org.bhargav.jansho.generated.resources.master_heavy_per_kg
import org.bhargav.jansho.generated.resources.master_heavy_threshold_kg
import org.bhargav.jansho.generated.resources.master_heavy_title

private const val PAYMENT_MODE_DIRECT_UPI = "DIRECT_UPI"
private const val PAYMENT_MODE_CASHFREE = "CASHFREE"
private const val PAYMENT_MODE_RAZORPAY = "RAZORPAY"
private const val PREVIEW_ORDER_INR = 500.0
private const val PREVIEW_DISTANCE_KM = 3.0

private fun Double.plain(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()

/** Text-backed form so partially typed numbers ("1.") survive recomposition. */
private class PlatformForm(s: PlatformSettingsDto) {
    var platformFee by mutableStateOf(s.platformFeeInr.plain())
    var perKm by mutableStateOf(s.deliveryBasePerKmInr.plain())
    var surcharge by mutableStateOf(s.deliverySurchargePercent.plain())
    var minDelivery by mutableStateOf(s.minDeliveryChargeInr.plain())
    var maxDelivery by mutableStateOf(s.maxDeliveryChargeInr.plain())
    var freeAbove by mutableStateOf(s.freeDeliveryAboveInr.plain())
    var minOrder by mutableStateOf(s.minOrderValueInr.plain())
    var heavyKg by mutableStateOf(s.heavyOrderThresholdKg.plain())
    var heavyPerKg by mutableStateOf(s.heavyOrderPerKgInr.plain())
    var heavyMax by mutableStateOf(s.heavyOrderMaxInr.plain())
    var payoutPerKm by mutableStateOf(s.partnerPayoutPerKmInr.plain())
    var ringKm by mutableStateOf(s.partnerRingKm.plain())
    var offerTtl by mutableStateOf(s.offerTtlMinutes.toString())
    var defaultRadius by mutableStateOf(s.defaultShopDeliveryRadiusKm.plain())
    var minSearchRadius by mutableStateOf(s.minUserSearchRadiusKm.plain())
    var sponsorMax by mutableStateOf(s.sponsorMaxChargeInr.plain())
    var sponsorStep by mutableStateOf(s.sponsorStepDownInr.plain())
    var sponsorMinDays by mutableStateOf(s.sponsorMinDays.toString())
    var sponsorMaxDays by mutableStateOf(s.sponsorMaxDays.toString())
}

/** Mirrors the server's delivery-charge rule so admins see the effect before saving. */
private fun previewDelivery(s: PlatformSettingsDto, subtotal: Double, km: Double): Double {
    if (s.freeDeliveryAboveInr > 0 && subtotal >= s.freeDeliveryAboveInr) return 0.0
    val base = s.deliveryBasePerKmInr * km
    val charge = (base + base * s.deliverySurchargePercent / 100.0).coerceAtLeast(s.minDeliveryChargeInr)
    return if (s.maxDeliveryChargeInr > 0) charge.coerceAtMost(s.maxDeliveryChargeInr) else charge
}

@Composable
internal fun PlatformConfigSections(token: String, onStatus: (String) -> Unit) {
    val api = remember { MasterApi() }
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf<PlatformSettingsDto?>(null) }
    var form by remember { mutableStateOf<PlatformForm?>(null) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(token) {
        runCatching { api.platformSettings(token) }
            .onSuccess { saved = it; form = PlatformForm(it) }
            .onFailure { onStatus(it.message.orEmpty()) }
    }
    val base = saved ?: return
    val f = form ?: return

    val labels = PlatformLabels.current()
    fun parsed(): Result<PlatformSettingsDto> = runCatching {
        fun num(text: String, label: String) = text.trim().toDoubleOrNull() ?: throw IllegalArgumentException(label)
        base.copy(
            platformFeeInr = num(f.platformFee, labels.platformFee),
            deliveryBasePerKmInr = num(f.perKm, labels.perKm),
            deliverySurchargePercent = num(f.surcharge, labels.surcharge),
            minDeliveryChargeInr = num(f.minDelivery, labels.minDelivery),
            maxDeliveryChargeInr = num(f.maxDelivery, labels.maxDelivery),
            freeDeliveryAboveInr = num(f.freeAbove, labels.freeAbove),
            minOrderValueInr = num(f.minOrder, labels.minOrder),
            heavyOrderThresholdKg = num(f.heavyKg, labels.heavyKg),
            heavyOrderPerKgInr = num(f.heavyPerKg, labels.heavyPerKg),
            heavyOrderMaxInr = num(f.heavyMax, labels.heavyMax),
            partnerPayoutPerKmInr = num(f.payoutPerKm, labels.payoutPerKm),
            partnerRingKm = num(f.ringKm, labels.ringKm),
            offerTtlMinutes = f.offerTtl.trim().toIntOrNull() ?: throw IllegalArgumentException(labels.offerTtl),
            defaultShopDeliveryRadiusKm = num(f.defaultRadius, labels.defaultRadius),
            minUserSearchRadiusKm = num(f.minSearchRadius, labels.minSearchRadius),
            sponsorMaxChargeInr = num(f.sponsorMax, labels.sponsorMax),
            sponsorStepDownInr = num(f.sponsorStep, labels.sponsorStep),
            sponsorMinDays = f.sponsorMinDays.trim().toIntOrNull() ?: throw IllegalArgumentException(labels.sponsorMinDays),
            sponsorMaxDays = f.sponsorMaxDays.trim().toIntOrNull() ?: throw IllegalArgumentException(labels.sponsorMaxDays),
        )
    }
    val preview = parsed().getOrNull() ?: base

    ResponsiveColumns(
        left = {
            MasterSectionCard(title = stringResource(Res.string.master_customer_charges)) {
                NumberField(f.platformFee, labels.platformFee) { f.platformFee = it }
                NumberField(f.perKm, labels.perKm) { f.perKm = it }
                NumberField(f.surcharge, labels.surcharge) { f.surcharge = it }
                NumberField(f.minDelivery, labels.minDelivery) { f.minDelivery = it }
                NumberField(f.maxDelivery, labels.maxDelivery) { f.maxDelivery = it }
                NumberField(f.freeAbove, labels.freeAbove) { f.freeAbove = it }
                NumberField(f.minOrder, labels.minOrder) { f.minOrder = it }
            }
            MasterSectionCard(title = stringResource(Res.string.master_heavy_title)) {
                Text(
                    stringResource(Res.string.master_heavy_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NumberField(f.heavyKg, labels.heavyKg) { f.heavyKg = it }
                NumberField(f.heavyPerKg, labels.heavyPerKg) { f.heavyPerKg = it }
                NumberField(f.heavyMax, labels.heavyMax) { f.heavyMax = it }
            }
        },
        right = {
            MasterSectionCard(title = stringResource(Res.string.master_partner_settings)) {
                NumberField(f.payoutPerKm, labels.payoutPerKm) { f.payoutPerKm = it }
                NumberField(f.ringKm, labels.ringKm) { f.ringKm = it }
                NumberField(f.offerTtl, labels.offerTtl) { f.offerTtl = it }
            }
            MasterSectionCard(title = stringResource(Res.string.master_shop_defaults)) {
                NumberField(f.defaultRadius, labels.defaultRadius) { f.defaultRadius = it }
                NumberField(f.minSearchRadius, labels.minSearchRadius) { f.minSearchRadius = it }
            }
            MasterSectionCard(title = stringResource(Res.string.master_sponsor_title)) {
                Text(
                    stringResource(Res.string.master_sponsor_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NumberField(f.sponsorMax, labels.sponsorMax) { f.sponsorMax = it }
                NumberField(f.sponsorStep, labels.sponsorStep) { f.sponsorStep = it }
                NumberField(f.sponsorMinDays, labels.sponsorMinDays) { f.sponsorMinDays = it }
                NumberField(f.sponsorMaxDays, labels.sponsorMaxDays) { f.sponsorMaxDays = it }
            }
            QuotePreviewCard(preview)
        },
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            enabled = !saving,
            onClick = {
                scope.launch {
                    val body = parsed().getOrElse {
                        onStatus(getString(Res.string.master_invalid_number, it.message.orEmpty()))
                        return@launch
                    }
                    saving = true
                    runCatching { api.savePlatformSettings(token, body) }
                        .onSuccess { saved = it; form = PlatformForm(it); onStatus(getString(Res.string.master_settings_saved)) }
                        .onFailure { onStatus(it.message.orEmpty()) }
                    saving = false
                }
            },
        ) { Text(stringResource(Res.string.master_save_changes)) }
        if (base.updatedAt > 0) {
            Text(
                "${stringResource(Res.string.master_last_updated)}: ${formatEpochDate(base.updatedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private class PlatformLabels(
    val platformFee: String,
    val perKm: String,
    val surcharge: String,
    val minDelivery: String,
    val maxDelivery: String,
    val freeAbove: String,
    val minOrder: String,
    val heavyKg: String,
    val heavyPerKg: String,
    val heavyMax: String,
    val payoutPerKm: String,
    val ringKm: String,
    val offerTtl: String,
    val defaultRadius: String,
    val minSearchRadius: String,
    val sponsorMax: String,
    val sponsorStep: String,
    val sponsorMinDays: String,
    val sponsorMaxDays: String,
) {
    companion object {
        @Composable
        fun current() = PlatformLabels(
            platformFee = stringResource(Res.string.master_platform_fee),
            perKm = stringResource(Res.string.master_delivery_per_km),
            surcharge = stringResource(Res.string.master_delivery_surcharge),
            minDelivery = stringResource(Res.string.master_min_delivery_charge),
            maxDelivery = stringResource(Res.string.master_max_delivery_charge),
            freeAbove = stringResource(Res.string.master_free_delivery_above),
            minOrder = stringResource(Res.string.master_min_order_value),
            heavyKg = stringResource(Res.string.master_heavy_threshold_kg),
            heavyPerKg = stringResource(Res.string.master_heavy_per_kg),
            heavyMax = stringResource(Res.string.master_heavy_max),
            payoutPerKm = stringResource(Res.string.master_partner_payout_per_km),
            ringKm = stringResource(Res.string.master_partner_ring_km),
            offerTtl = stringResource(Res.string.master_offer_ttl_min),
            defaultRadius = stringResource(Res.string.master_default_delivery_radius),
            minSearchRadius = stringResource(Res.string.master_min_user_search_radius),
            sponsorMax = stringResource(Res.string.master_sponsor_max),
            sponsorStep = stringResource(Res.string.master_sponsor_step),
            sponsorMinDays = stringResource(Res.string.master_sponsor_min_days),
            sponsorMaxDays = stringResource(Res.string.master_sponsor_max_days),
        )
    }
}

@Composable
private fun QuotePreviewCard(s: PlatformSettingsDto) {
    val delivery = previewDelivery(s, PREVIEW_ORDER_INR, PREVIEW_DISTANCE_KM)
    // Partner travels shop → customer and back, matching the server's offer payout.
    val partner = s.partnerPayoutPerKmInr * PREVIEW_DISTANCE_KM * 2
    MasterSectionCard(
        title = stringResource(Res.string.master_quote_preview, PREVIEW_ORDER_INR.plain(), PREVIEW_DISTANCE_KM.plain()),
    ) {
        LabelValue(stringResource(Res.string.master_quote_platform_fee), formatInr(s.platformFeeInr))
        LabelValue(stringResource(Res.string.master_quote_delivery), formatInr(delivery))
        LabelValue(stringResource(Res.string.master_quote_customer_pays), formatInr(PREVIEW_ORDER_INR + s.platformFeeInr + delivery))
        LabelValue(stringResource(Res.string.master_quote_partner_earns), formatInr(partner))
    }
}

@Composable
private fun NumberField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { next -> if (next.all { it.isDigit() || it == '.' }) onChange(next) },
        label = { Text(label) },
        singleLine = true,
        isError = value.isNotEmpty() && value.toDoubleOrNull() == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Platform-wide on/off switches; saved immediately on toggle. */
@Composable
internal fun PlatformControlsSection(token: String, onStatus: (String) -> Unit, title: String) {
    val api = remember { MasterApi() }
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf<PlatformSettingsDto?>(null) }
    var pausedMessage by remember { mutableStateOf("") }
    LaunchedEffect(token) {
        runCatching { api.platformSettings(token) }
            .onSuccess { settings = it; pausedMessage = it.orderingPausedMessage }
            .onFailure { onStatus(it.message.orEmpty()) }
    }
    val s = settings ?: return
    fun save(next: PlatformSettingsDto) {
        scope.launch {
            runCatching { api.savePlatformSettings(token, next) }
                .onSuccess { settings = it; onStatus(getString(Res.string.master_settings_saved)) }
                .onFailure { onStatus(it.message.orEmpty()) }
        }
    }
    MasterSectionCard(title = title) {
        FeatureToggleRow(stringResource(Res.string.master_online_ordering), s.onlineOrderingEnabled) {
            save(s.copy(onlineOrderingEnabled = !s.onlineOrderingEnabled, orderingPausedMessage = pausedMessage))
        }
        Text(
            stringResource(Res.string.master_online_ordering_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = pausedMessage,
            onValueChange = { pausedMessage = it.take(200) },
            label = { Text(stringResource(Res.string.master_paused_message)) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (pausedMessage != s.orderingPausedMessage) {
            Button(onClick = { save(s.copy(orderingPausedMessage = pausedMessage)) }) {
                Text(stringResource(Res.string.master_save))
            }
        }
        HorizontalDivider()
        FeatureToggleRow(stringResource(Res.string.master_partner_registration), s.partnerRegistrationEnabled) {
            save(s.copy(partnerRegistrationEnabled = !s.partnerRegistrationEnabled, orderingPausedMessage = pausedMessage))
        }
    }
}

private class PaymentModeOption(val id: String, val label: StringResource, val hint: StringResource)

private val PAYMENT_MODES = listOf(
    PaymentModeOption(PAYMENT_MODE_DIRECT_UPI, Res.string.master_payment_mode_direct_upi, Res.string.master_payment_mode_direct_upi_hint),
    PaymentModeOption(PAYMENT_MODE_CASHFREE, Res.string.master_payment_mode_cashfree, Res.string.master_payment_mode_cashfree_hint),
    PaymentModeOption(PAYMENT_MODE_RAZORPAY, Res.string.master_payment_mode_razorpay, Res.string.master_payment_mode_razorpay_hint),
)

/** Platform-wide checkout switch; saved immediately on selection. */
@Composable
internal fun PaymentsSection(token: String, onStatus: (String) -> Unit) {
    val api = remember { MasterApi() }
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf<PlatformSettingsDto?>(null) }
    var window by remember { mutableStateOf("") }
    LaunchedEffect(token) {
        runCatching { api.platformSettings(token) }
            .onSuccess { settings = it; window = it.paymentWindowMinutes.toString() }
            .onFailure { onStatus(it.message.orEmpty()) }
    }
    val s = settings ?: return
    fun save(next: PlatformSettingsDto) {
        scope.launch {
            runCatching { api.savePaymentSettings(token, next) }
                .onSuccess { settings = it; window = it.paymentWindowMinutes.toString(); onStatus(getString(Res.string.master_settings_saved)) }
                .onFailure { onStatus(it.message.orEmpty()) }
        }
    }
    Spacer(Modifier.height(12.dp))
    MasterSectionCard(title = stringResource(Res.string.master_payments_title)) {
        Text(
            stringResource(Res.string.master_payments_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PAYMENT_MODES.forEach { option ->
            val configured = when (option.id) {
                PAYMENT_MODE_CASHFREE -> s.cashfreeConfigured
                PAYMENT_MODE_RAZORPAY -> s.razorpayConfigured
                else -> true
            }
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth().selectable(
                    selected = s.paymentMode == option.id,
                    enabled = configured,
                    role = Role.RadioButton,
                    onClick = { if (s.paymentMode != option.id) save(s.copy(paymentMode = option.id)) },
                ),
            ) {
                RadioButton(selected = s.paymentMode == option.id, onClick = null, enabled = configured)
                Column(Modifier.padding(start = 8.dp)) {
                    Text(stringResource(option.label), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(option.hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!configured) {
                        Text(
                            stringResource(Res.string.master_payment_not_configured),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        HorizontalDivider()
        NumberField(window, stringResource(Res.string.master_payment_window)) { window = it }
        val minutes = window.trim().toIntOrNull()
        if (minutes != null && minutes in 1..5 && minutes != s.paymentWindowMinutes) {
            Button(onClick = { save(s.copy(paymentWindowMinutes = minutes)) }) {
                Text(stringResource(Res.string.master_save))
            }
        }
    }
}

@Composable
internal fun AdminAccountSection(token: String, onStatus: (String) -> Unit, title: String) {
    val api = remember { MasterApi() }
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    MasterSectionCard(title = title) {
        PasswordField(current, stringResource(Res.string.master_current_password)) { current = it }
        PasswordField(next, stringResource(Res.string.master_new_password)) { next = it }
        PasswordField(confirm, stringResource(Res.string.master_confirm_password)) { confirm = it }
        Button(
            enabled = !saving && current.isNotBlank() && next.isNotBlank(),
            onClick = {
                scope.launch {
                    if (next != confirm) {
                        onStatus(getString(Res.string.master_password_mismatch))
                        return@launch
                    }
                    saving = true
                    runCatching { api.changePassword(token, current, next) }
                        .onSuccess {
                            current = ""; next = ""; confirm = ""
                            onStatus(getString(Res.string.master_password_changed))
                        }
                        .onFailure { onStatus(it.message.orEmpty()) }
                    saving = false
                }
            },
        ) { Text(stringResource(Res.string.master_change_password)) }
    }
}

@Composable
private fun PasswordField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}