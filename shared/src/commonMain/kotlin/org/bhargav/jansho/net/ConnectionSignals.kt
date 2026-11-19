package org.bhargav.jansho.net

import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.bhargav.jansho.api.ApiException
import org.bhargav.jansho.api.NoInternetException
import org.bhargav.jansho.engagement.EngagementSignals
import org.bhargav.jansho.platform.isNetworkAvailable
import org.bhargav.jansho.util.AppConstants

enum class ConnectionKind {
    Offline,
    Slow,
    Server,
}

/** What the app should tell the user about the network, plus the screen that can retry. */
@OptIn(ExperimentalAtomicApi::class)
object ConnectionSignals {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val inflight = AtomicInt(0)
    private val retryRef = AtomicReference<(() -> Unit)?>(null)

    private val _problem = MutableStateFlow<ConnectionKind?>(null)
    val problem: StateFlow<ConnectionKind?> = _problem.asStateFlow()

    private val _slowHint = MutableStateFlow(false)
    val slowHint: StateFlow<Boolean> = _slowHint.asStateFlow()

    fun report(kind: ConnectionKind) {
        _problem.value = kind
        if (kind != ConnectionKind.Slow) _slowHint.value = false
    }

    fun onReachable() {
        _problem.value = null
        _slowHint.value = false
    }

    fun beginCall() {
        inflight.fetchAndAdd(1)
        scope.launch {
            delay(AppConstants.SLOW_NOTICE_MS)
            if (inflight.load() > 0 && _problem.value == null) _slowHint.value = true
        }
    }

    fun endCall() {
        val left = inflight.fetchAndAdd(-1) - 1
        if (left <= 0) _slowHint.value = false
    }

    fun bindRetry(action: (() -> Unit)?) {
        retryRef.store(action)
    }

    fun fireRetry() {
        retryRef.load()?.invoke()
    }

    /** Classify a failed call. Server failures go through the existing two-strike counter. */
    fun note(error: Throwable) {
        if (error is CancellationException && error !is HttpRequestTimeoutException) return
        when (classify(error)) {
            null -> Unit
            ConnectionKind.Server -> EngagementSignals.softFailure()
            ConnectionKind.Offline -> report(ConnectionKind.Offline)
            ConnectionKind.Slow -> report(ConnectionKind.Slow)
        }
    }

    fun classify(error: Throwable): ConnectionKind? {
        if (error is NoInternetException || !isNetworkAvailable()) return ConnectionKind.Offline
        val status = (error as? ApiException)?.status
        if (status != null && status >= 500) return ConnectionKind.Server
        if (status != null) return null
        val label = error::class.simpleName.orEmpty() + " " + error.message.orEmpty()
        val dropped = label.contains("timeout", ignoreCase = true) ||
            label.contains("connect", ignoreCase = true) ||
            label.contains("socket", ignoreCase = true) ||
            label.contains("unreachable", ignoreCase = true) ||
            error is HttpRequestTimeoutException
        return if (dropped) ConnectionKind.Slow else null
    }
}
