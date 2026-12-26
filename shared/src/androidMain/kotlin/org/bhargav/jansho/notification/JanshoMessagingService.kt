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
 * Alert pushes include a notification tray payload so backgrounded apps show the same OS banner as
 * FCM campaigns. Data still updates open screens when this callback runs in the foreground.
 */
class JanshoMessagingService : FirebaseMessagingService(), KoinComponent {
    private val handler: PushMessageHandler by inject()

    override fun onNewToken(token: String) {
        PushSignals.token.value = token
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        if (data.isEmpty()) return
        // This callback runs in the foreground, and for data-only messages in the background.
        // Background notification+data is shown by the OS and does not land here.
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
