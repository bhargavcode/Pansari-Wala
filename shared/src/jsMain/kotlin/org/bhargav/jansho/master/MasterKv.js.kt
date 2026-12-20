package org.bhargav.jansho.master

import kotlinx.browser.window

actual fun masterKvGet(key: String): String? = window.localStorage.getItem(key)
actual fun masterKvSet(key: String, value: String) { window.localStorage.setItem(key, value) }
actual fun masterKvRemove(key: String) { window.localStorage.removeItem(key) }
actual fun masterSessionGet(key: String): String? = window.sessionStorage.getItem(key)
actual fun masterSessionSet(key: String, value: String) { window.sessionStorage.setItem(key, value) }
actual fun masterSessionRemove(key: String) { window.sessionStorage.removeItem(key) }
actual fun leaveMasterSite() { window.location.assign("/") }
