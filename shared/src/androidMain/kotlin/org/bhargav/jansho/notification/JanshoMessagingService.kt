package org.bhargav.jansho.notification

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import org.bhargav.jansho.domain.model.OrderStatus
import org.bhargav.jansho.util.AppConstants.Push
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val TAG = "JanshoPush"

/**
 * Server sends data-only messages on Android so this runs in foreground, background and after the
 * process was killed: open screens update from the payload and alerts are built locally (localized).
 */
class JanshoMessagingService : FirebaseMessagingService(), KoinComponent {
    private val handler: PushMessageHandler by inject()

    override fun onNewToken(token: String) {
        PushSignals.token.value = token
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        if (data.isEmpty()) return
        // An uncaught exception here kills the whole app process, including the open partner/POS UI.
        val handled = runCatching { runBlocking { handler.handle(data) } }
        if (handled.isFailure) {
            Log.e(TAG, "Push handle failed", handled.exceptionOrNull())
            emitOrderUpdateFallback(data)
        }
    }

    /** Keep open order screens live even if localized tray work fails. */
    private fun emitOrderUpdateFallback(data: Map<String, String>) {
        if (data[Push.KEY_EVENT] != Push.EVENT_ORDER_UPDATE) return
        val orderId = data[Push.KEY_ORDER_ID]?.takeIf { it.isNotBlank() } ?: return
        val status = data[Push.KEY_STATUS]?.let { raw -> OrderStatus.entries.firstOrNull { it.name == raw } }
        OrderUpdates.emit(OrderUpdate(orderId, status))
    }
}
