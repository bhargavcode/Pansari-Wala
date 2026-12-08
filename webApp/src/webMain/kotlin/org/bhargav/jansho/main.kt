package org.bhargav.jansho

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import org.bhargav.jansho.api.ApiRuntime
import org.bhargav.jansho.di.initKoin
import org.bhargav.jansho.landing.LandingApp
import org.bhargav.jansho.master.MasterAdminApp
import org.bhargav.jansho.navigation.LaunchIntent
import org.bhargav.jansho.product.AppProduct
import org.bhargav.jansho.product.AppProductHolder
import org.bhargav.jansho.util.AppConstants

private var koinStarted = false

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    if (!koinStarted) {
        ApiRuntime.baseUrl = if (isDevWebHost()) {
            AppConstants.DEV_API_BASE_URL
        } else {
            AppConstants.PROD_API_BASE_URL
        }
        // Body logging of large admin payloads stalls the browser; only trace on localhost.
        ApiRuntime.isDebugBuild = isLocalWebHost()
        initKoin()
        koinStarted = true
    }
    val route = currentWebRoute()
    if (route == WebRoute.PosApp && consumePosRegisterDeepLink()) LaunchIntent.openShopRegistration = true
    ComposeViewport {
        WithScriptFallbackFonts {
            when (route) {
                WebRoute.Landing -> LandingApp()
                WebRoute.MasterAdmin -> MasterAdminApp()
                WebRoute.UserApp -> {
                    AppProductHolder.current = AppProduct.USER
                    App()
                }
                WebRoute.PosApp -> {
                    AppProductHolder.current = AppProduct.POS
                    PosWebSessionGuard { App() }
                }
            }
        }
    }
}
