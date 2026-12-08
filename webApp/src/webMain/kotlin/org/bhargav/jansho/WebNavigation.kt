@file:Suppress("unused")

package org.bhargav.jansho

import kotlinx.browser.window
import org.bhargav.jansho.platform.allowBrowserLeave
import org.bhargav.jansho.util.AppConstants

fun jsPathname(): String = window.location.pathname

fun jsNavigate(path: String) {
    allowBrowserLeave()
    window.history.pushState(null, "", path)
    window.location.reload()
}

fun navigateToUserApp() = jsNavigate("/app")
fun navigateToMaster() = jsNavigate("/master")
fun navigateToLanding() = jsNavigate("/")

fun webStorageGet(key: String): String? = window.localStorage.getItem(key)
fun webStorageSet(key: String, value: String) = window.localStorage.setItem(key, value)
fun webStorageRemove(key: String) = window.localStorage.removeItem(key)

fun webSessionGet(key: String): String? = window.sessionStorage.getItem(key)
fun webSessionSet(key: String, value: String) = window.sessionStorage.setItem(key, value)
fun webSessionRemove(key: String) = window.sessionStorage.removeItem(key)

fun isLocalWebHost(): Boolean = window.location.hostname.let { it == "localhost" || it == "127.0.0.1" }

/** Local preview and the dev API host talk to the dev API. jansho.com talks to production. */
fun isDevWebHost(): Boolean = window.location.hostname.let {
    it == "localhost" || it == "127.0.0.1" || it == AppConstants.DEV_API_HOST
}
