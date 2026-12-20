package org.bhargav.jansho.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import kotlinx.browser.window
import org.bhargav.jansho.feature.master.sanitizedMasterToken
import org.bhargav.jansho.util.AppConstants

@Composable
actual fun MasterPortalWebView(
    url: String,
    token: String,
    modifier: Modifier,
) {
    LaunchedEffect(url, token) {
        val safe = sanitizedMasterToken(token) ?: return@LaunchedEffect
        window.localStorage.setItem(AppConstants.MasterWeb.TOKEN_STORAGE_KEY, safe)
        window.sessionStorage.setItem(AppConstants.MasterWeb.TOKEN_STORAGE_KEY, safe)
        window.location.assign(url)
    }
}
