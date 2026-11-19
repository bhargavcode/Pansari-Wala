package org.bhargav.jansho.engagement

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.bhargav.jansho.net.ConnectionKind
import org.bhargav.jansho.net.ConnectionSignals

/** Server-down and master maintenance flags. The app covers every screen while either is set. */
object EngagementSignals {
    private val _down = MutableStateFlow(false)
    val down: StateFlow<Boolean> = _down.asStateFlow()

    private val _maintenance = MutableStateFlow(false)
    val maintenance: StateFlow<Boolean> = _maintenance.asStateFlow()

    private val _message = MutableStateFlow("")
    val message: StateFlow<String> = _message.asStateFlow()

    private var streak = 0

    fun success() {
        streak = 0
        _down.value = false
        if (ConnectionSignals.problem.value == ConnectionKind.Server) {
            ConnectionSignals.onReachable()
        }
    }

    /** A single failed call is not enough; two in a row means the server is unhealthy. */
    fun softFailure() {
        streak += 1
        if (streak >= 2) _down.value = true
    }

    fun hardFailure() {
        _down.value = true
        ConnectionSignals.report(ConnectionKind.Server)
    }

    fun setMaintenance(enabled: Boolean, message: String) {
        _maintenance.value = enabled
        _message.value = message
    }
}
