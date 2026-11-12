package org.bhargav.jansho.util

internal actual fun platformNowMillis(): Long = kotlin.js.Date.now().toLong()
