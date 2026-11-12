package org.bhargav.jansho

import androidx.compose.ui.window.ComposeUIViewController
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import org.bhargav.jansho.api.ApiRuntime
import org.bhargav.jansho.di.initKoin
import org.bhargav.jansho.util.AppConstants

private var koinStarted = false

@OptIn(ExperimentalNativeApi::class)
fun MainViewController() = ComposeUIViewController {
    if (!koinStarted) {
        ApiRuntime.baseUrl = AppConstants.API_BASE_URL
        ApiRuntime.isDebugBuild = Platform.isDebugBinary
        initKoin()
        koinStarted = true
    }
    App()
}
