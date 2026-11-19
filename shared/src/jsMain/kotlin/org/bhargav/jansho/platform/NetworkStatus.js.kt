package org.bhargav.jansho.platform

private fun browserOnline(): Boolean = js("typeof navigator === 'undefined' ? true : navigator.onLine")

actual fun isNetworkAvailable(): Boolean = browserOnline()
