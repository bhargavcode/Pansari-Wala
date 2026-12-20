package org.bhargav.jansho.master

import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ReportProblem
import org.bhargav.jansho.generated.resources.master_nav_subscriptions
import org.bhargav.jansho.generated.resources.master_nav_app_usage
import org.bhargav.jansho.generated.resources.master_nav_engage
import org.bhargav.jansho.generated.resources.master_nav_issues
import org.bhargav.jansho.generated.resources.master_nav_messages
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import org.bhargav.jansho.settings.ThemeMode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.bhargav.jansho.util.AppClock
import org.bhargav.jansho.designsystem.AdaptivePane
import org.bhargav.jansho.designsystem.WindowWidthClass
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import org.bhargav.jansho.platform.BrowserBackBridge
import org.bhargav.jansho.platform.WebExitGuard
import org.bhargav.jansho.theme.JanshoTheme
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.generated.resources.master_login_required
import org.bhargav.jansho.generated.resources.master_network_error
import org.bhargav.jansho.generated.resources.master_session_expired
import org.jetbrains.compose.resources.stringResource
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.login_password
import org.bhargav.jansho.generated.resources.login_sign_in
import org.bhargav.jansho.generated.resources.login_email_username
import org.bhargav.jansho.generated.resources.master_admin_title
import org.bhargav.jansho.generated.resources.master_back_to_site
import org.bhargav.jansho.generated.resources.master_console_title
import org.bhargav.jansho.generated.resources.master_forgot_password
import org.bhargav.jansho.generated.resources.master_login_hint
import org.bhargav.jansho.generated.resources.master_menu
import org.bhargav.jansho.generated.resources.master_nav_dashboard
import org.bhargav.jansho.generated.resources.master_nav_logout
import org.bhargav.jansho.generated.resources.master_nav_partners
import org.bhargav.jansho.generated.resources.master_nav_platform
import org.bhargav.jansho.generated.resources.master_nav_products
import org.bhargav.jansho.generated.resources.master_nav_settings
import org.bhargav.jansho.generated.resources.master_nav_shops
import org.bhargav.jansho.generated.resources.master_nav_transactions
import org.bhargav.jansho.generated.resources.master_nav_users
import org.bhargav.jansho.generated.resources.master_remember_me
import org.bhargav.jansho.generated.resources.master_request_access

@Composable
fun MasterAdminApp(
    sessionToken: String? = null,
    onLeave: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tokenKey = AppConstants.MasterWeb.TOKEN_STORAGE_KEY
    val storedToken = remember { sessionToken ?: masterKvGet(tokenKey) ?: masterSessionGet(tokenKey) }
    val storedExpired = remember {
        storedToken != null && MasterSession.isExpired(storedToken, AppClock.nowMillis())
    }
    var token by remember { mutableStateOf(storedToken.takeUnless { storedExpired }) }
    var sessionExpired by remember { mutableStateOf(storedExpired) }
    fun clearSession() {
        masterKvRemove(tokenKey)
        masterSessionRemove(tokenKey)
        token = null
        onLeave?.invoke()
    }
    fun leave() {
        onLeave?.invoke() ?: leaveMasterSite()
    }
    LaunchedEffect(Unit) {
        if (storedExpired) clearSession()
    }
    LaunchedEffect(token) {
        val current = token ?: return@LaunchedEffect
        while (!MasterSession.isExpired(current, AppClock.nowMillis())) {
            delay(AppConstants.MasterWeb.SESSION_CHECK_INTERVAL_MS)
        }
        MasterSession.onExpired?.invoke()
    }
    DisposableEffect(Unit) {
        MasterSession.onExpired = {
            if (token != null) sessionExpired = true
            clearSession()
        }
        onDispose { MasterSession.onExpired = null }
    }
    val themeState = rememberMasterThemeState()
    val dark = when (themeState.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(LocalMasterTheme provides themeState) {
    JanshoTheme(darkTheme = dark, customTheme = themeState.accent) {
        androidx.compose.foundation.layout.Box(modifier) {
        BrowserBackBridge()
        WebExitGuard()
        if (token.isNullOrBlank()) {
            MasterLoginScreen(
                sessionExpired = sessionExpired,
                onLeave = ::leave,
                onLoggedIn = { access, rememberMe, username ->
                    if (rememberMe) {
                        masterKvSet(tokenKey, access)
                        masterSessionRemove(tokenKey)
                        masterKvSet(AppConstants.MasterWeb.REMEMBER_USER_KEY, username)
                    } else {
                        masterKvRemove(tokenKey)
                        masterSessionSet(tokenKey, access)
                        masterKvRemove(AppConstants.MasterWeb.REMEMBER_USER_KEY)
                    }
                    sessionExpired = false
                    token = access
                },
            )
        } else {
            key(token) {
                MasterShell(token = token!!, onLogout = ::clearSession, onLeave = ::leave)
            }
        }
        }
    }
    }
}

@Composable
private fun MasterLoginScreen(
    sessionExpired: Boolean,
    onLeave: () -> Unit,
    onLoggedIn: (String, Boolean, String) -> Unit,
) {
    val api = remember { MasterApi() }
    val scope = rememberCoroutineScope()
    var username by rememberSaveable {
        mutableStateOf(masterKvGet(AppConstants.MasterWeb.REMEMBER_USER_KEY).orEmpty())
    }
    var password by rememberSaveable { mutableStateOf("") }
    var rememberMe by rememberSaveable { mutableStateOf(username.isNotBlank()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoginBackground(Modifier.fillMaxSize())
        Box(Modifier.align(Alignment.TopEnd).padding(16.dp)) { MasterThemeMenu() }
        Card(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(24.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        ) {
            Column(
                Modifier.padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrandMark(size = 56)
                Text(
                    stringResource(Res.string.master_admin_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    username,
                    { username = it },
                    label = { Text(stringResource(Res.string.login_email_username)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = error != null && username.isBlank(),
                )
                OutlinedTextField(
                    password,
                    { password = it },
                    label = { Text(stringResource(Res.string.login_password)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(rememberMe, { rememberMe = it })
                    Text(stringResource(Res.string.master_remember_me))
                }
                if (sessionExpired && error == null) {
                    Text(
                        stringResource(Res.string.master_session_expired),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (hint != null) {
                    Text(hint!!, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                val requiredMsg = stringResource(Res.string.master_login_required)
                val networkMsg = stringResource(Res.string.master_network_error)
                Button(
                    enabled = !busy,
                    onClick = {
                        if (username.isBlank() || password.isBlank()) {
                            error = requiredMsg
                            return@Button
                        }
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                val res = api.login(username.trim(), password)
                                onLoggedIn(res.accessToken, rememberMe, username.trim())
                            } catch (e: MasterApiException) {
                                error = e.message
                            } catch (e: Exception) {
                                error = networkMsg
                            } finally {
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(Res.string.login_sign_in))
                    }
                }
                val loginHint = stringResource(Res.string.master_login_hint)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { hint = loginHint }) {
                        Text(stringResource(Res.string.master_forgot_password))
                    }
                    TextButton(onClick = { hint = loginHint }) {
                        Text(stringResource(Res.string.master_request_access))
                    }
                }
                OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.master_back_to_site))
                }
            }
        }
    }
}

@Composable
private fun MasterShell(token: String, onLogout: () -> Unit, onLeave: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStack = remember { mutableStateListOf<MasterDest>(MasterDest.Dashboard) }
    val dest = backStack.last()
    var drawerOpen by remember { mutableStateOf(false) }

    /** Going to a destination already in the stack pops back to it, so list → detail → list never loops. */
    fun go(d: MasterDest) {
        val existing = backStack.indexOf(d)
        if (existing >= 0) {
            while (backStack.size > existing + 1) backStack.removeAt(backStack.lastIndex)
        } else {
            backStack.add(d)
        }
        drawerOpen = false
    }

    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        drawerOpen = false
    }

    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = backStack.size > 1 || drawerOpen,
        onBackCompleted = ::back,
    )

    fun report(msg: String) {
        if (msg.isBlank()) return
        scope.launch { snackbar.showSnackbar(msg) }
    }

    AdaptivePane(Modifier.fillMaxSize()) { widthClass ->
        val compact = widthClass == WindowWidthClass.Compact || widthClass == WindowWidthClass.Medium
        Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (!compact) {
                    MasterSidebar(
                        current = dest,
                        onNavigate = ::go,
                        onLogout = onLogout,
                        onLeave = onLeave,
                        modifier = Modifier.width(AppConstants.MasterWeb.SIDEBAR_WIDTH_DP.dp).fillMaxHeight(),
                    )
                }
                Column(Modifier.fillMaxSize()) {
                    if (compact) {
                        Row(
                            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IconButton(onClick = { drawerOpen = !drawerOpen }) {
                                Icon(Icons.Default.Menu, contentDescription = stringResource(Res.string.master_menu))
                            }
                            BrandMark(size = 32)
                            Text(
                                stringResource(Res.string.master_console_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            MasterThemeMenu()
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        if (drawerOpen) {
                            MasterSidebar(
                                current = dest,
                                onNavigate = ::go,
                                onLogout = onLogout,
                                onLeave = onLeave,
                                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                            )
                        }
                    }
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                        CompositionLocalProvider(LocalMasterBack provides ::back) {
                            MasterRouter(
                                token = token,
                                dest = dest,
                                onNavigate = ::go,
                                onStatus = ::report,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MasterSidebar(
    current: MasterDest,
    onNavigate: (MasterDest) -> Unit,
    onLogout: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        Triple(MasterDest.Dashboard, Icons.Default.Dashboard, Res.string.master_nav_dashboard),
        Triple(MasterDest.Shops, Icons.Default.Store, Res.string.master_nav_shops),
        Triple(MasterDest.Products, Icons.Default.Inventory2, Res.string.master_nav_products),
        Triple(MasterDest.Users, Icons.Default.People, Res.string.master_nav_users),
        Triple(MasterDest.Partners, Icons.Default.DeliveryDining, Res.string.master_nav_partners),
        Triple(MasterDest.Transactions, Icons.AutoMirrored.Filled.ReceiptLong, Res.string.master_nav_transactions),
        Triple(MasterDest.Platform, Icons.Default.BarChart, Res.string.master_nav_platform),
        Triple(MasterDest.Subscriptions, Icons.Default.WorkspacePremium, Res.string.master_nav_subscriptions),
        Triple(MasterDest.AppUsage, Icons.Default.PhoneAndroid, Res.string.master_nav_app_usage),
        Triple(MasterDest.Engage, Icons.Default.Campaign, Res.string.master_nav_engage),
        Triple(MasterDest.Issues, Icons.Default.ReportProblem, Res.string.master_nav_issues),
        Triple(MasterDest.ServerMessages, Icons.Default.Translate, Res.string.master_nav_messages),
        Triple(MasterDest.Settings, Icons.Default.Settings, Res.string.master_nav_settings),
    )
    Row(modifier) {
    Surface(modifier = Modifier.weight(1f).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                Modifier.padding(start = 4.dp, top = 4.dp, bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BrandMark(size = 40)
                Text(
                    stringResource(Res.string.master_console_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            items.forEach { (target, icon, label) ->
                val selected = when (current) {
                    is MasterDest.ShopDetail, is MasterDest.ShopEdit, is MasterDest.ShopProducts, MasterDest.ShopCreate ->
                        target == MasterDest.Shops
                    is MasterDest.ProductEdit -> target == MasterDest.Products
                    is MasterDest.ProductTranslations -> target == if (current.shopId == null) MasterDest.Products else MasterDest.Shops
                    is MasterDest.TxnDetail -> target == MasterDest.Transactions
                    is MasterDest.UserDetail -> target == MasterDest.Users
                    is MasterDest.PartnerDetail -> target == MasterDest.Partners
                    else -> current == target
                }
                NavItem(stringResource(label), icon, selected, onClick = { onNavigate(target) })
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            NavItem(stringResource(Res.string.master_back_to_site), Icons.Default.Public, false, onLeave)
            NavItem(
                stringResource(Res.string.master_nav_logout),
                Icons.AutoMirrored.Filled.Logout,
                false,
                onLogout,
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    }
}

@Composable
private fun BrandMark(size: Int) {
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 4).dp))
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.Storefront,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size((size * 0.55f).dp),
        )
    }
}

@Composable
private fun NavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val primary = MaterialTheme.colorScheme.primary
    val bg = when {
        selected -> primary.copy(alpha = 0.12f)
        hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
        else -> Color.Transparent
    }
    val fg = if (selected) primary else tint
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) primary else if (tint == MaterialTheme.colorScheme.onSurfaceVariant) MaterialTheme.colorScheme.onSurface else tint,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
private fun MasterRouter(
    token: String,
    dest: MasterDest,
    onNavigate: (MasterDest) -> Unit,
    onStatus: (String) -> Unit,
) {
    when (dest) {
        MasterDest.Dashboard -> DashboardScreen(token, onNavigate, onStatus)
        MasterDest.Shops -> ShopsListScreen(token, onNavigate, onStatus)
        MasterDest.ShopCreate -> ShopCreateScreen(token, onNavigate, onStatus)
        is MasterDest.ShopDetail -> ShopDetailScreen(token, dest.id, onNavigate, onStatus)
        is MasterDest.ShopEdit -> ShopEditScreen(token, dest.id, onNavigate, onStatus)
        is MasterDest.ShopProducts -> ShopProductsScreen(
            token, dest.id, dest.name, onTranslate = { onNavigate(MasterDest.ProductTranslations(dest.id, dest.name)) }, onStatus,
        )
        is MasterDest.ProductTranslations -> ProductTranslationsScreen(token, dest.shopId, dest.shopName, onStatus)
        MasterDest.Products -> ProductsListScreen(token, onNavigate, onStatus)
        is MasterDest.ProductEdit -> ProductEditScreen(token, dest.id, onNavigate, onStatus)
        MasterDest.Transactions -> TransactionsScreen(token, onNavigate, onStatus)
        is MasterDest.TxnDetail -> TxnDetailScreen(token, dest.id, onNavigate, onStatus)
        MasterDest.Users -> UsersScreen(token, onNavigate, onStatus)
        is MasterDest.UserDetail -> UserDetailScreen(token, dest.id, onNavigate, onStatus)
        MasterDest.Partners -> PartnersScreen(token, onNavigate, onStatus)
        is MasterDest.PartnerDetail -> PartnerDetailScreen(token, dest.id, onNavigate, onStatus)
        MasterDest.Platform -> PlatformScreen(token, onStatus)
        MasterDest.Subscriptions -> SubscriptionsScreen(token, onStatus)
        MasterDest.AppUsage -> AppUsageScreen(token, onStatus)
        MasterDest.Engage -> EngageScreen(token, onStatus)
        MasterDest.Issues -> IssuesScreen(token, onStatus)
        MasterDest.ServerMessages -> ServerMessagesScreen(token, onStatus)
        MasterDest.Settings -> SettingsScreen(token, onStatus)
    }
}
