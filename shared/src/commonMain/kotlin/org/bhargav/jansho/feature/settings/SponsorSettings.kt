package org.bhargav.jansho.feature.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.api.SponsorBookRequest
import org.bhargav.jansho.api.SponsorConfirmRequest
import org.bhargav.jansho.api.SponsorSlotDto
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.designsystem.SectionCard
import org.bhargav.jansho.platform.RazorpayCheckout
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.sponsor_active
import org.bhargav.jansho.generated.resources.sponsor_book
import org.bhargav.jansho.generated.resources.sponsor_charge
import org.bhargav.jansho.generated.resources.sponsor_days_invalid
import org.bhargav.jansho.generated.resources.sponsor_days_range
import org.bhargav.jansho.generated.resources.sponsor_pay
import org.bhargav.jansho.generated.resources.sponsor_pay_desc
import org.bhargav.jansho.generated.resources.sponsor_payment_failed
import org.bhargav.jansho.generated.resources.sponsor_pos_body
import org.bhargav.jansho.generated.resources.sponsor_pos_title
import org.bhargav.jansho.generated.resources.sponsor_position
import org.bhargav.jansho.generated.resources.sponsor_price
import org.bhargav.jansho.generated.resources.sponsor_radius
import org.bhargav.jansho.generated.resources.sponsor_saved
import org.bhargav.jansho.generated.resources.sponsor_taken
import org.bhargav.jansho.util.AppConstants
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun SponsorSettingsCard(
    api: JanshoApi = koinInject(),
    razorpay: RazorpayCheckout = koinInject(),
    preferences: AppPreferences = koinInject(),
) {
    var position by remember { mutableIntStateOf(AppConstants.SPONSOR_MIN_POSITION) }
    var radius by remember { mutableStateOf(AppConstants.SPONSOR_DEFAULT_RADIUS_KM.toInt().toString()) }
    var days by remember { mutableStateOf(AppConstants.SPONSOR_DEFAULT_DAYS.toString()) }
    var current by remember { mutableStateOf(SponsorSlotDto()) }
    var status by remember { mutableStateOf("") }
    var paying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        current = runCatching { api.sponsorSlot() }.getOrDefault(SponsorSlotDto())
    }
    val charge = (current.maxChargeInr - (position - 1) * current.stepDownInr).coerceAtLeast(0.0).toInt()
    SectionCard(title = stringResource(Res.string.sponsor_pos_title)) {
        Text(stringResource(Res.string.sponsor_pos_body), style = MaterialTheme.typography.bodySmall)
        if (current.active) {
            Text(
                stringResource(Res.string.sponsor_active, current.position, current.expiresAt.asDate()),
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(stringResource(Res.string.sponsor_position), style = MaterialTheme.typography.labelLarge)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (AppConstants.SPONSOR_MIN_POSITION..AppConstants.SPONSOR_MAX_POSITION).forEach { value ->
                FilterChip(selected = position == value, onClick = { position = value }, label = { Text(value.toString()) })
            }
        }
        Text(stringResource(Res.string.sponsor_charge, stringResource(Res.string.sponsor_price, charge.toString())))
        OutlinedTextField(
            value = radius,
            onValueChange = { radius = it.filter { ch -> ch.isDigit() }.take(2) },
            label = { Text(stringResource(Res.string.sponsor_radius)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = days,
            onValueChange = { days = it.filter { ch -> ch.isDigit() }.take(3) },
            label = { Text(stringResource(Res.string.sponsor_days_range, current.minDays, current.maxDays)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
        Button(
            enabled = !paying,
            onClick = {
                val chosenDays = days.toIntOrNull() ?: return@Button
                if (chosenDays !in current.minDays..current.maxDays) {
                    scope.launch { status = getString(Res.string.sponsor_days_invalid, current.minDays, current.maxDays) }
                    return@Button
                }
                scope.launch {
                    paying = true
                    val km = radius.toDoubleOrNull() ?: AppConstants.SPONSOR_DEFAULT_RADIUS_KM
                    runCatching {
                        val checkout = api.sponsorCheckout(SponsorBookRequest(position, km, chosenDays))
                        if (!checkout.requiresPayment) {
                            checkout.slot ?: error("SPONSOR_TAKEN")
                        } else {
                            val paid = razorpay.pay(
                                keyId = checkout.keyId,
                                orderId = checkout.razorpayOrderId,
                                amountPaise = checkout.amountPaise,
                                customerName = preferences.getShopName(),
                                customerPhone = "",
                                description = getString(Res.string.sponsor_pay_desc, position),
                            ).getOrElse { error("SPONSOR_PAY") }
                            api.confirmSponsor(SponsorConfirmRequest(paid.orderId, paid.paymentId, paid.signature))
                        }
                    }.onSuccess {
                        current = it
                        status = getString(Res.string.sponsor_saved)
                    }.onFailure { err ->
                        val message = err.message.orEmpty()
                        status = when {
                            message.contains("SPONSOR_TAKEN") -> getString(Res.string.sponsor_taken)
                            message.contains("SPONSOR_DAYS") -> getString(Res.string.sponsor_days_invalid, current.minDays, current.maxDays)
                            message.contains("SPONSOR_PAY") -> getString(Res.string.sponsor_payment_failed)
                            else -> message.ifBlank { getString(Res.string.sponsor_payment_failed) }
                        }
                    }
                    paying = false
                }
            },
        ) { Text(stringResource(if (charge > 0) Res.string.sponsor_pay else Res.string.sponsor_book)) }
    }
}

private fun Long.asDate(): String {
    if (this <= 0L) return "—"
    val days = this / 86_400_000L
    var z = days + 719_468
    val era = (if (z >= 0) z else z - 146_096) / 146_097
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146_096) / 365
    val y = yoe + era * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = mp + (if (mp < 10) 3 else -9)
    val year = y + if (m <= 2) 1 else 0
    return "$year-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
}
