package org.bhargav.jansho

import androidx.compose.runtime.CompositionLocalProvider
import org.bhargav.jansho.designsystem.FloatingKeyboardHost
import org.bhargav.jansho.designsystem.LocalFloatingKeyboardEligible
import org.bhargav.jansho.designsystem.hasSoftKeyboard
import org.bhargav.jansho.navigation.RetainAcrossRemount
import org.bhargav.jansho.platform.BrowserBackBridge
import org.bhargav.jansho.platform.WebExitGuard
import org.bhargav.jansho.platform.OtpStatusHost
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.i18n.AppLocaleProvider
import org.bhargav.jansho.navigation.AppNavGraph
import org.bhargav.jansho.navigation.DeliveryNavGraph
import org.bhargav.jansho.navigation.UserNavGraph
import org.bhargav.jansho.notification.NotificationGateway
import org.bhargav.jansho.notification.NotificationPromptGate
import org.bhargav.jansho.notification.PartnerOfferSocket
import org.bhargav.jansho.notification.PushRegistrar
import org.bhargav.jansho.notification.AppInstallReporter
import org.bhargav.jansho.platform.PartnerLocationTracker
import org.bhargav.jansho.product.AppProduct
import org.bhargav.jansho.product.currentAppProduct
import org.bhargav.jansho.settings.AppUserSettings
import org.bhargav.jansho.settings.ThemeMode
import org.bhargav.jansho.theme.JanshoTheme
import org.koin.compose.koinInject
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import kotlinx.coroutines.launch
import org.bhargav.jansho.data.sync.OfflineOrderSync
import org.bhargav.jansho.designsystem.PermissionRationaleSheet
import org.jetbrains.compose.resources.stringResource
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.notification_rationale_allow
import org.bhargav.jansho.generated.resources.notification_rationale_footer
import org.bhargav.jansho.generated.resources.notification_rationale_message
import org.bhargav.jansho.generated.resources.notification_rationale_point_alerts
import org.bhargav.jansho.generated.resources.notification_rationale_point_delivery
import org.bhargav.jansho.generated.resources.notification_rationale_point_orders
import org.bhargav.jansho.generated.resources.maintenance_body
import org.bhargav.jansho.generated.resources.notification_rationale_title
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.api.ApiException
import org.bhargav.jansho.designsystem.ConnectionProblemScreen
import org.bhargav.jansho.designsystem.PosConnectionCard
import org.bhargav.jansho.designsystem.SlowConnectionHint
import org.bhargav.jansho.engagement.EngagementSignals
import org.bhargav.jansho.engagement.MaintenanceScreen
import org.bhargav.jansho.net.ConnectionKind
import org.bhargav.jansho.net.ConnectionSignals
import org.bhargav.jansho.platform.isNetworkAvailable

@Composable
fun App(
    preferences: AppPreferences = koinInject(),
    offerSocket: PartnerOfferSocket = koinInject(),
    notifications: NotificationGateway = koinInject(),
    locationTracker: PartnerLocationTracker = koinInject(),
    pushRegistrar: PushRegistrar = koinInject(),
    orderSync: OfflineOrderSync = koinInject(),
    installReporter: AppInstallReporter = koinInject(),
    api: JanshoApi = koinInject(),
) {
    // Null until prefs load: composing with defaults first would flip AppLocaleProvider's key and wipe all
    // restored saveable state (nav back stack, scroll, inputs) after every activity recreation.
    val loadedSettings by preferences.userSettings.collectAsStateWithLifecycle<AppUserSettings?>(
        initialValue = null,
    )
    val settings = loadedSettings ?: AppUserSettings()
    val product = currentAppProduct()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var showNotificationRationale by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(product) { installReporter.run(product) }

    val serverDown by EngagementSignals.down.collectAsStateWithLifecycle()
    val maintenanceOn by EngagementSignals.maintenance.collectAsStateWithLifecycle()
    val maintenanceMessage by EngagementSignals.message.collectAsStateWithLifecycle()
    val connectionProblem by ConnectionSignals.problem.collectAsStateWithLifecycle()
    val slowHint by ConnectionSignals.slowHint.collectAsStateWithLifecycle()
    fun retryConnection() {
        scope.launch {
            if (!isNetworkAvailable()) {
                ConnectionSignals.report(ConnectionKind.Offline)
                return@launch
            }
            runCatching { api.publicConfig() }
                .onSuccess {
                    EngagementSignals.success()
                    EngagementSignals.setMaintenance(it.maintenance, it.maintenanceMessage)
                    ConnectionSignals.onReachable()
                    ConnectionSignals.fireRetry()
                }
                .onFailure { error ->
                    val status = (error as? ApiException)?.status
                    if (status != null && status >= 500) EngagementSignals.hardFailure()
                    else ConnectionSignals.note(error)
                }
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { api.publicConfig() }
                .onSuccess {
                    EngagementSignals.success()
                    EngagementSignals.setMaintenance(it.maintenance, it.maintenanceMessage)
                }
                .onFailure { error ->
                    val status = (error as? ApiException)?.status
                    if (status != null && status >= 500) EngagementSignals.hardFailure()
                }
            delay(20_000)
        }
    }

    var updateAvailable by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (preferences.claimUpdateCheck(org.bhargav.jansho.util.AppClock.nowMillis())) {
            updateAvailable = runCatching { org.bhargav.jansho.platform.isStoreUpdateAvailable() }.getOrDefault(false)
        }
    }

    LaunchedEffect(product) {
        notifications.ensureChannels()
        if (product == AppProduct.POS && preferences.getRole() != org.bhargav.jansho.util.AppConstants.Roles.ADMIN) {
            orderSync.start()
        }
        when (product) {
            AppProduct.DELIVERY -> coroutineScope {
                locationTracker.restore()
                launch { pushRegistrar.run(product) }
                offerSocket.run()
            }
            AppProduct.POS, AppProduct.USER -> pushRegistrar.run(product)
        }
    }

    val homeReached by NotificationPromptGate.homeReached.collectAsStateWithLifecycle()
    LaunchedEffect(product, homeReached) {
        // POS has no phone/OTP onboarding; consumer + partner apps ask only once on their home screen.
        if (product != AppProduct.POS && !homeReached) return@LaunchedEffect
        showNotificationRationale = !preferences.isNotificationPromptShown() &&
            notifications.needsPermissionPrompt()
    }

    BrowserBackBridge()
    if (loadedSettings == null) return
    RetainAcrossRemount { AppLocaleProvider(languageCode = settings.language.code) {
        JanshoTheme(
            darkTheme = darkTheme,
            customTheme = settings.customTheme,
            fontScale = settings.fontScale,
        ) {
            val keyboardEligible = hasSoftKeyboard
            val floatingKeyboardOn by preferences.floatingKeyboard.collectAsStateWithLifecycle(initialValue = true)
            Surface(modifier = Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalFloatingKeyboardEligible provides keyboardEligible) {
                    WebExitGuard()
                    FloatingKeyboardHost(enabled = keyboardEligible && floatingKeyboardOn, preferences = preferences) {
                        when (product) {
                            AppProduct.POS -> AppNavGraph()
                            AppProduct.USER -> UserNavGraph()
                            AppProduct.DELIVERY -> DeliveryNavGraph()
                        }
                    }
                }
                OtpStatusHost()
                if (updateAvailable) {
                    org.bhargav.jansho.designsystem.AppUpdateDialog(
                        onUpdate = {
                            updateAvailable = false
                            org.bhargav.jansho.platform.startStoreUpdate()
                        },
                        onLater = { updateAvailable = false },
                    )
                }
                if (showNotificationRationale) {
                    fun close(allow: Boolean) {
                        showNotificationRationale = false
                        scope.launch { preferences.setNotificationPromptShown() }
                        if (allow) notifications.requestPermissionIfNeeded()
                    }
                    PermissionRationaleSheet(
                        icon = Icons.Default.Notifications,
                        title = stringResource(Res.string.notification_rationale_title),
                        message = stringResource(Res.string.notification_rationale_message),
                        points = listOf(
                            stringResource(Res.string.notification_rationale_point_orders),
                            stringResource(Res.string.notification_rationale_point_delivery),
                            stringResource(Res.string.notification_rationale_point_alerts),
                        ),
                        footer = stringResource(Res.string.notification_rationale_footer),
                        confirmLabel = stringResource(Res.string.notification_rationale_allow),
                        onConfirm = { close(allow = true) },
                        onDismiss = { close(allow = false) },
                    )
                }
                val blocking = when {
                    maintenanceOn -> ConnectionKind.Server
                    product != AppProduct.POS && (serverDown || connectionProblem != null) ->
                        connectionProblem ?: ConnectionKind.Server
                    product == AppProduct.POS && (serverDown || connectionProblem == ConnectionKind.Server) ->
                        ConnectionKind.Server
                    else -> null
                }
                if (maintenanceOn) {
                    val fallback = stringResource(Res.string.maintenance_body)
                    MaintenanceScreen(
                        message = if (maintenanceMessage.isNotBlank()) maintenanceMessage else fallback,
                        onRetry = { retryConnection() },
                    )
                } else if (blocking != null) {
                    ConnectionProblemScreen(kind = blocking, onRetry = { retryConnection() })
                } else if (product == AppProduct.POS && connectionProblem != null) {
                    Box(Modifier.fillMaxSize().zIndex(3f), contentAlignment = Alignment.TopCenter) {
                        PosConnectionCard(
                            kind = connectionProblem ?: ConnectionKind.Offline,
                            onRetry = { retryConnection() },
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                } else if (slowHint) {
                    Box(Modifier.fillMaxSize().zIndex(3f), contentAlignment = Alignment.TopCenter) {
                        SlowConnectionHint(Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    } }
}
