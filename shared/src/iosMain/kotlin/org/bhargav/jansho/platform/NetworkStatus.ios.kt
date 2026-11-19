package org.bhargav.jansho.platform

import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.darwin.dispatch_get_main_queue

@OptIn(ExperimentalAtomicApi::class, ExperimentalForeignApi::class)
private val online = AtomicBoolean(true)

@OptIn(ExperimentalAtomicApi::class)
private val monitorStarted = AtomicBoolean(false)

@OptIn(ExperimentalAtomicApi::class, ExperimentalForeignApi::class)
actual fun isNetworkAvailable(): Boolean {
    if (monitorStarted.compareAndSet(expectedValue = false, newValue = true)) {
        val monitor = nw_path_monitor_create()
        nw_path_monitor_set_update_handler(monitor) { path ->
            online.store(nw_path_get_status(path) == nw_path_status_satisfied)
        }
        nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
        nw_path_monitor_start(monitor)
    }
    return online.load()
}
