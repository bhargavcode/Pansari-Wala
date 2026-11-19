package org.bhargav.jansho.platform

import android.net.ConnectivityManager
import android.net.NetworkCapabilities

actual fun isNetworkAvailable(): Boolean {
    val context = AndroidActivityHolder.activity?.applicationContext ?: return true
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return true
    val network = manager.activeNetwork ?: return false
    val caps = manager.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
