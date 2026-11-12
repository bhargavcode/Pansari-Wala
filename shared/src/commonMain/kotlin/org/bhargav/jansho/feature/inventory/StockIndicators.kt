package org.bhargav.jansho.feature.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import org.bhargav.jansho.domain.model.StockLevel
import org.bhargav.jansho.theme.stockCriticalColor
import org.bhargav.jansho.theme.stockHealthyColor
import org.bhargav.jansho.theme.stockLowColor
import org.bhargav.jansho.theme.stockOutColor
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.inv_stock_critical
import org.bhargav.jansho.generated.resources.inv_stock_healthy
import org.bhargav.jansho.generated.resources.inv_stock_low
import org.bhargav.jansho.generated.resources.inv_stock_out
import org.bhargav.jansho.generated.resources.inv_expired_on
import org.bhargav.jansho.generated.resources.inv_expires_in_days
import org.bhargav.jansho.generated.resources.inv_expires_on

/** Gauge is full at this multiple of the low-stock threshold. */
private const val GAUGE_FULL_AT_THRESHOLD_MULTIPLE = 3.0

fun StockLevel.color(): Color = when (this) {
    StockLevel.OUT_OF_STOCK -> stockOutColor
    StockLevel.CRITICAL -> stockCriticalColor
    StockLevel.LOW -> stockLowColor
    StockLevel.HEALTHY -> stockHealthyColor
}

val StockLevel.label: StringResource
    get() = when (this) {
        StockLevel.OUT_OF_STOCK -> Res.string.inv_stock_out
        StockLevel.CRITICAL -> Res.string.inv_stock_critical
        StockLevel.LOW -> Res.string.inv_stock_low
        StockLevel.HEALTHY -> Res.string.inv_stock_healthy
    }

/** 0..1 fill for a stock gauge; healthy stock above 3× threshold reads as full. */
fun stockFraction(stockQty: Double, lowStockThreshold: Double): Float {
    if (stockQty <= 0.0) return 0f
    val full = if (lowStockThreshold > 0.0) lowStockThreshold * GAUGE_FULL_AT_THRESHOLD_MULTIPLE else stockQty
    return (stockQty / full).coerceIn(0.0, 1.0).toFloat()
}

@Composable
fun StockBadge(level: StockLevel, modifier: Modifier = Modifier) {
    val color = level.color()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Text(
                text = stringResource(level.label),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = color,
            )
        }
    }
}

@Composable
fun StockGauge(stockQty: Double, lowStockThreshold: Double, modifier: Modifier = Modifier) {
    val level = StockLevel.of(stockQty, lowStockThreshold)
    LinearProgressIndicator(
        progress = { stockFraction(stockQty, lowStockThreshold) },
        modifier = modifier.clip(RoundedCornerShape(50)),
        color = level.color(),
        trackColor = level.color().copy(alpha = 0.18f),
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
fun ExpiryDot() {
    Box(Modifier.size(8.dp).clip(CircleShape).background(stockCriticalColor))
}

/** "Expired on …" (red) / "Expires in N days" (amber, within the alert window) / "Exp …" (neutral). */
@Composable
fun ExpiryStatusChip(product: org.bhargav.jansho.domain.model.Product, modifier: Modifier = Modifier) {
    val expiry = product.expiryDate ?: return
    val now = org.bhargav.jansho.util.AppClock.nowMillis()
    val days = ((expiry - now) / org.bhargav.jansho.util.MILLIS_PER_DAY).toInt()
    val date = org.bhargav.jansho.designsystem.formatDayMillis(expiry)
    val (color, text) = when {
        expiry < now -> stockOutColor to stringResource(Res.string.inv_expired_on, date)
        days <= org.bhargav.jansho.util.AppConstants.EXPIRY_ALERT_DAYS ->
            stockLowColor to stringResource(Res.string.inv_expires_in_days, days.coerceAtLeast(0))
        else -> MaterialTheme.colorScheme.onSurfaceVariant to stringResource(Res.string.inv_expires_on, date)
    }
    Surface(modifier = modifier, shape = RoundedCornerShape(50), color = color.copy(alpha = 0.14f)) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Text(text, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
        }
    }
}
