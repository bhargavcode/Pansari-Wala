package org.bhargav.jansho.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import org.bhargav.jansho.platform.AndroidActivityHolder
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.koin.core.component.KoinComponent
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.notif_channel_description
import org.koin.core.component.inject

private const val DEFAULT_CHANNEL_ID = "jansho_default"
private const val DEFAULT_CHANNEL_NAME = "Jansho"
private const val EXTRA_ORDER_ID = "order_id"
private const val EXTRA_NOTIFICATION_TYPE = "notification_type"

/** Forwards a notification-tap launch intent to [NotificationOpenRequests]; extras are cleared so it fires once. */
fun handleNotificationIntent(intent: Intent?) {
    intent?.dataString?.let(NotificationOpenRequests::fromDeepLink)?.let { request ->
        NotificationOpenRequests.open(request)
        intent.data = null
        return
    }
    val type = intent?.getStringExtra(EXTRA_NOTIFICATION_TYPE) ?: return
    NotificationOpenRequests.open(
        NotificationOpenRequest(type = type, orderId = intent.getStringExtra(EXTRA_ORDER_ID)),
    )
    intent.removeExtra(EXTRA_NOTIFICATION_TYPE)
    intent.removeExtra(EXTRA_ORDER_ID)
}

private class AndroidNotificationGateway(
    private val context: Context,
) : NotificationGateway {
    override fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            DEFAULT_CHANNEL_ID,
            DEFAULT_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = runBlocking { getString(Res.string.notif_channel_description) }
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    override fun requestPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val activity = AndroidActivityHolder.activity ?: return
        if (activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            return
        }
        activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
    }

    override suspend fun needsPermissionPrompt(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    override fun show(notification: ShopNotification) {
        ensureChannels()
        NotificationRouter.emit(notification)

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        launchIntent?.putExtra(EXTRA_NOTIFICATION_TYPE, notification.type)
        if (notification.orderId != null) {
            launchIntent?.putExtra(EXTRA_ORDER_ID, notification.orderId)
        }
        val notifyId = (notification.key ?: notification.id).hashCode()
        val pending = PendingIntent.getActivity(
            context,
            notifyId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, DEFAULT_CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        fun publish(picture: android.graphics.Bitmap?) {
            val next = builder
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(notification.title)
                .setContentText(notification.body)
                .setContentIntent(pending)
                .setAutoCancel(true)
            if (picture != null) {
                next.setStyle(
                    Notification.BigPictureStyle().bigPicture(picture).setSummaryText(notification.body),
                )
            }
            try {
                manager.notify(notification.orderId, notifyId, next.build())
            } catch (_: SecurityException) {
                // Missing POST_NOTIFICATIONS on API 33+ — in-app router still received the event.
            }
        }
        val image = notification.imageUrl?.takeIf { it.startsWith("https://") }
        val picture = image?.let { url ->
            runCatching {
                val connection = java.net.URL(url).openConnection()
                connection.connectTimeout = 2_500
                connection.readTimeout = 2_500
                connection.getInputStream().use { android.graphics.BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
        publish(picture)
    }

    override fun clearOrder(orderId: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            manager.activeNotifications
                .filter { it.tag == orderId }
                .forEach { manager.cancel(it.tag, it.id) }
        }
    }
}

private class AndroidNotificationGatewayFromKoin : NotificationGateway, KoinComponent {
    private val context: Context by inject()
    private val delegate by lazy { AndroidNotificationGateway(context) }
    override fun ensureChannels() = delegate.ensureChannels()
    override fun requestPermissionIfNeeded() = delegate.requestPermissionIfNeeded()
    override suspend fun needsPermissionPrompt(): Boolean = delegate.needsPermissionPrompt()
    override fun show(notification: ShopNotification) = delegate.show(notification)
    override fun clearOrder(orderId: String) = delegate.clearOrder(orderId)
}

actual fun createNotificationGateway(): NotificationGateway = AndroidNotificationGatewayFromKoin()
