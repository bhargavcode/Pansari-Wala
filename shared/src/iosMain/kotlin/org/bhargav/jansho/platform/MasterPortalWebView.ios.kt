package org.bhargav.jansho.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import org.bhargav.jansho.feature.master.sanitizedMasterToken
import org.bhargav.jansho.util.AppConstants
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSURL
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun MasterPortalWebView(
    url: String,
    token: String,
    modifier: Modifier,
) {
    val safeToken = sanitizedMasterToken(token) ?: return
    UIKitView(
        modifier = modifier,
        factory = {
            val webView = WKWebView(frame = CGRectZero.readValue(), configuration = WKWebViewConfiguration())
            val origin = url.substringBefore(AppConstants.MasterWeb.PORTAL_PATH).ifBlank { url }
            val html = masterBootstrapHtml(safeToken)
            val base = NSURL.URLWithString(origin)
            webView.loadHTMLString(html, baseURL = base)
            webView
        },
    )
}

private fun masterBootstrapHtml(token: String): String {
    val key = AppConstants.MasterWeb.TOKEN_STORAGE_KEY
    val path = AppConstants.MasterWeb.PORTAL_PATH
    return "<!DOCTYPE html><html><head><meta charset=\"utf-8\"></head><body><script>" +
        "try{localStorage.setItem('$key','$token');sessionStorage.setItem('$key','$token');}catch(e){}" +
        "location.replace('$path');</script></body></html>"
}
