package org.bhargav.jansho.engagement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import org.bhargav.jansho.api.EngageFlashDto
import org.bhargav.jansho.api.EngageTouchRequest
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.feature.user.CartStore
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.flash_open
import org.bhargav.jansho.generated.resources.guide_got_it
import org.bhargav.jansho.generated.resources.guide_how
import org.bhargav.jansho.generated.resources.maintenance_retry
import org.bhargav.jansho.generated.resources.maintenance_title
import org.bhargav.jansho.media.NetworkImage
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Tracks the open screen, abandoned cart, and onboarding step, and shows one flash or guide. */
@OptIn(FlowPreview::class)
@Composable
fun BoxScope.EngagementHost(
    app: String,
    screen: String,
    onOpen: (action: String, shopId: String?) -> Unit,
    api: JanshoApi = koinInject(),
    preferences: AppPreferences = koinInject(),
    cart: CartStore = koinInject(),
) {
    var flashes by remember { mutableStateOf<List<EngageFlashDto>>(emptyList()) }
    var seen by remember { mutableStateOf(setOf<String>()) }
    var guideReady by remember { mutableStateOf(false) }
    var lastScreen by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { seen = preferences.guideSeen() }

    LaunchedEffect(Unit) {
        if (!preferences.hasSession()) return@LaunchedEffect
        flashes = runCatching { api.engagementBoot(app).flashes }.getOrDefault(emptyList())
    }

    LaunchedEffect(screen) {
        val previous = lastScreen
        lastScreen = screen
        if (screen.isBlank() || screen == "splash") return@LaunchedEffect
        val deviceId = runCatching { preferences.getOrCreateDeviceId() }.getOrDefault("")
        val signedIn = preferences.hasSession()
        if (previous != null && previous != screen && previous != "splash") {
            postTouch(api, preferences, signedIn, EngageTouchRequest(app, previous, exit = true, deviceId = deviceId))
        }
        postTouch(api, preferences, signedIn, EngageTouchRequest(app, screen, deviceId = deviceId))
        onboardStep(app, screen)?.let { (step, done) ->
            postTouch(
                api,
                preferences,
                signedIn,
                EngageTouchRequest(app = app, step = step, completed = done, deviceId = deviceId, kind = "onboard"),
            )
        }
    }

    if (app == "USER") {
        val restored by cart.restored.collectAsStateWithLifecycle()
        LaunchedEffect(restored) {
            if (!restored) return@LaunchedEffect
            combine(cart.shopId, cart.lines) { shop, lines ->
                Triple(shop.orEmpty(), lines.size, lines.firstOrNull()?.product?.name.orEmpty())
            }
                .debounce(1_200)
                .collect { (shop, count, hint) ->
                    if (!preferences.hasSession()) return@collect
                    runCatching {
                        api.engagementTouch(
                            EngageTouchRequest(app = app, shopId = shop, itemCount = count, hint = hint, kind = "cart"),
                        )
                    }
                }
        }
    }

    val flash = flashes.firstOrNull()
    LaunchedEffect(flash?.id) {
        val id = flash?.id ?: return@LaunchedEffect
        if (preferences.hasSession()) runCatching { api.engagementFlashSeen(id) }
    }

    val guide = guideFor(app, screen, seen)
    LaunchedEffect(guide?.id, flash?.id) {
        guideReady = false
        if (guide != null && flash == null) {
            delay(700)
            guideReady = true
        }
    }

    if (flash != null) {
        Card(
            Modifier.align(Alignment.TopCenter).padding(12.dp).fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (flash.imageUrl.isNotBlank()) {
                    NetworkImage(flash.imageUrl, Modifier.fillMaxWidth().height(120.dp), contentDescription = flash.title)
                }
                Text(flash.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(flash.body, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { flashes = flashes.drop(1) }) {
                        Text(stringResource(Res.string.guide_got_it))
                    }
                    Button(onClick = {
                        flashes = flashes.drop(1)
                        onOpen(flash.action, flash.shopId.ifBlank { null })
                    }) { Text(stringResource(Res.string.flash_open)) }
                }
            }
        }
    } else if (guideReady && guide != null) {
        Card(
            Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(guide.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(Res.string.guide_how), style = MaterialTheme.typography.labelMedium)
                Text(stringResource(guide.body), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = {
                    guideReady = false
                    seen = seen + guide.id
                }) {
                    Text(stringResource(Res.string.guide_got_it))
                }
            }
        }
        LaunchedEffect(guide.id) {
            preferences.markGuideSeen(guide.id)
        }
    }
}

private suspend fun postTouch(api: JanshoApi, preferences: AppPreferences, signedIn: Boolean, body: EngageTouchRequest) {
    runCatching {
        if (signedIn) api.engagementTouch(body) else api.engagementTouchGuest(body)
    }
}

/** Null when this screen is not an onboarding step. */
fun onboardStep(app: String, screen: String): Pair<String, Boolean>? = when (app) {
    "USER" -> when (screen) {
        "language", "phone" -> "phone" to false
        "profile_name" -> "name" to false
        "profile_address" -> "address" to false
        "home" -> "done" to true
        else -> null
    }
    "DELIVERY" -> when (screen) {
        "language", "login" -> "phone" to false
        "register", "register_address", "register_vehicle", "register_otp" -> screen to false
        "home" -> "done" to true
        else -> null
    }
    "POS" -> when (screen) {
        "register_shop", "shop_registered" -> "shop" to false
        "dashboard" -> "done" to true
        else -> null
    }
    else -> null
}

@Composable
fun MaintenanceScreen(message: String, onRetry: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(Res.string.maintenance_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(message, style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onRetry) { Text(stringResource(Res.string.maintenance_retry)) }
            }
        }
    }
}
