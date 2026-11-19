package org.bhargav.jansho.feature.user

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.bhargav.jansho.api.CartMatchLineDto
import org.bhargav.jansho.api.CartMatchLineRequest
import org.bhargav.jansho.api.CartMatchRequest
import org.bhargav.jansho.api.EngageTouchRequest
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.api.ProductAlternativeDto
import org.bhargav.jansho.api.toModel
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.domain.model.MarketplaceShop
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.sponsor_available
import org.bhargav.jansho.generated.resources.sponsor_badge
import org.bhargav.jansho.generated.resources.sponsor_km
import org.bhargav.jansho.generated.resources.sponsor_missing
import org.bhargav.jansho.generated.resources.sponsor_offer_message
import org.bhargav.jansho.generated.resources.sponsor_price
import org.bhargav.jansho.generated.resources.sponsor_rail_title
import org.bhargav.jansho.generated.resources.sponsor_switch
import org.bhargav.jansho.generated.resources.sponsor_switch_ask
import org.bhargav.jansho.generated.resources.sponsor_switch_no
import org.bhargav.jansho.generated.resources.sponsor_switch_title
import org.bhargav.jansho.generated.resources.sponsor_switch_yes
import org.bhargav.jansho.media.NetworkImage
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun SponsoredShopRail(
    shops: List<MarketplaceShop>,
    onOpenShop: (String) -> Unit,
) {
    if (shops.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(
            stringResource(Res.string.sponsor_rail_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            shops.forEach { shop ->
                Card(
                    onClick = { onOpenShop(shop.id) },
                    modifier = Modifier.width(210.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(Res.string.sponsor_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(shop.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            stringResource(Res.string.sponsor_km, shop.distanceKm.oneDecimal()),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProductElsewhereRail(
    shopId: String,
    query: String,
    cart: CartStore,
    onSwitched: (String) -> Unit,
    api: JanshoApi = koinInject(),
    preferences: AppPreferences = koinInject(),
) {
    val trimmed = query.trim()
    if (trimmed.length < 2) return
    var offers by remember(shopId, trimmed) { mutableStateOf<List<ProductAlternativeDto>>(emptyList()) }
    var pending by remember { mutableStateOf<ProductAlternativeDto?>(null) }
    var matches by remember { mutableStateOf<List<CartMatchLineDto>>(emptyList()) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(shopId, trimmed) {
        val point = preferences.getCachedCustomerProfile()?.location ?: return@LaunchedEffect
        if (point.lat == 0.0 && point.lng == 0.0) return@LaunchedEffect
        offers = runCatching { api.productAlternatives(shopId, trimmed, point.lat, point.lng) }.getOrDefault(emptyList())
        if (offers.isNotEmpty()) {
            runCatching {
                api.engagementTouch(EngageTouchRequest(app = "USER", screen = "sponsor_offer", shopId = shopId, hint = trimmed))
            }
        }
    }
    if (offers.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            offers.forEach { offer ->
                val image = offer.product.imageUrls.firstOrNull().orEmpty()
                Card(
                    modifier = Modifier.width(260.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (offer.sponsored) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (offer.sponsored) {
                            Text(
                                stringResource(Res.string.sponsor_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (image.isNotBlank()) {
                                NetworkImage(
                                    image,
                                    Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)),
                                    contentDescription = offer.product.name,
                                )
                            }
                            Text(
                                stringResource(
                                    Res.string.sponsor_offer_message,
                                    offer.product.name,
                                    offer.shopName,
                                    stringResource(Res.string.sponsor_price, offer.price.money()),
                                    offer.distanceKm.oneDecimal(),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Button(
                            onClick = {
                                pending = offer
                                checking = true
                                scope.launch {
                                    val lines = cart.lines.value
                                    matches = if (lines.isEmpty()) {
                                        emptyList()
                                    } else {
                                        runCatching {
                                            api.matchCart(
                                                offer.product.shopId,
                                                CartMatchRequest(
                                                    lines.map {
                                                        CartMatchLineRequest(
                                                            name = it.product.name,
                                                            quantity = it.quantity,
                                                            masterProductId = it.product.masterProductId.orEmpty(),
                                                        )
                                                    },
                                                ),
                                            )
                                        }.getOrDefault(emptyList())
                                    }
                                    checking = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(Res.string.sponsor_switch)) }
                    }
                }
            }
        }
    }
    val chosen = pending
    if (chosen != null) {
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(Res.string.sponsor_switch_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (checking) {
                        Text(stringResource(Res.string.sponsor_switch_ask))
                    }
                    matches.forEach { line ->
                        Text(
                            if (line.available) {
                                stringResource(Res.string.sponsor_available, line.name)
                            } else {
                                stringResource(Res.string.sponsor_missing, line.name)
                            },
                            color = if (line.available) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Text(stringResource(Res.string.sponsor_switch_ask))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetId = chosen.product.shopId
                        cart.switchShop(targetId, chosen.shopName)
                        matches.filter { it.available }.forEach { line ->
                            val product = line.product?.toModel() ?: return@forEach
                            cart.add(product.options().first(), line.quantity)
                        }
                        pending = null
                        scope.launch {
                            runCatching {
                                api.engagementTouch(
                                    EngageTouchRequest(app = "USER", screen = "sponsor_switch", shopId = targetId, hint = trimmed),
                                )
                            }
                        }
                        onSwitched(targetId)
                    },
                    enabled = !checking,
                ) { Text(stringResource(Res.string.sponsor_switch_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text(stringResource(Res.string.sponsor_switch_no)) }
            },
        )
    }
}

private fun Double.oneDecimal(): String {
    val scaled = (this * 10).toInt() / 10.0
    return scaled.toString()
}

private fun Double.money(): String {
    val paise = (this * 100).toLong()
    val whole = paise / 100
    val frac = (paise % 100).toString().padStart(2, '0')
    return "$whole.$frac"
}
