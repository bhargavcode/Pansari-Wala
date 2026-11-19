package org.bhargav.jansho

import androidx.compose.ui.window.ComposeUIViewController
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import org.bhargav.jansho.api.ApiRuntime
import org.bhargav.jansho.di.initKoin
import org.bhargav.jansho.util.AppConstants
import platform.Foundation.NSBundle

private var koinStarted = false

@OptIn(ExperimentalNativeApi::class)
fun MainViewController() = ComposeUIViewController {
    if (!koinStarted) {
        val track = NSBundle.mainBundle.objectForInfoDictionaryKey("JanshoTrack") as? String
        ApiRuntime.baseUrl = if (track.equals("prod", ignoreCase = true)) {
            AppConstants.PROD_API_BASE_URL
        } else {
            AppConstants.DEV_API_BASE_URL
        }
        ApiRuntime.isDebugBuild = Platform.isDebugBinary
        initKoin()
        koinStarted = true
    }
    App()
}
