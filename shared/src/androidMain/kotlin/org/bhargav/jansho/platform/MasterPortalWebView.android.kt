package org.bhargav.jansho.platform

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.bhargav.jansho.feature.master.sanitizedMasterToken
import org.bhargav.jansho.util.AppConstants

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun MasterPortalWebView(
    url: String,
    token: String,
    modifier: Modifier,
) {
    val safeToken = sanitizedMasterToken(token) ?: return
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val host = request.url.host.orEmpty()
                        return host !in MASTER_PORTAL_HOSTS
                    }
                }
                val origin = url.substringBefore(AppConstants.MasterWeb.PORTAL_PATH).ifBlank { url }
                val html = masterBootstrapHtml(safeToken)
                loadDataWithBaseURL(origin, html, "text/html", "utf-8", null)
            }
        },
    )
}

internal fun masterBootstrapHtml(token: String): String {
    val key = AppConstants.MasterWeb.TOKEN_STORAGE_KEY
    val path = AppConstants.MasterWeb.PORTAL_PATH
    return "<!DOCTYPE html><html><head><meta charset=\"utf-8\"></head><body><script>" +
        "try{localStorage.setItem('$key','$token');sessionStorage.setItem('$key','$token');}catch(e){}" +
        "location.replace('$path');</script></body></html>"
}

private val MASTER_PORTAL_HOSTS = setOf(
    AppConstants.PUBLIC_DOMAIN,
    "www.${AppConstants.PUBLIC_DOMAIN}",
    AppConstants.DEV_API_HOST,
)
