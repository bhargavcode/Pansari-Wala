package org.bhargav.jansho.notification

import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.domain.model.OrderStatus
import org.bhargav.jansho.domain.model.PaymentIntentStatus
import org.bhargav.jansho.generated.resources.notify_payment_confirm_body
import org.bhargav.jansho.generated.resources.notify_payment_confirm_title
import org.bhargav.jansho.generated.resources.notify_payment_failed_body
import org.bhargav.jansho.generated.resources.notify_payment_failed_title
import org.bhargav.jansho.generated.resources.notify_payment_refunded_body
import org.bhargav.jansho.generated.resources.notify_payment_refunded_title
import org.bhargav.jansho.generated.resources.notify_payment_success_body
import org.bhargav.jansho.generated.resources.notify_payment_success_title
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.util.AppConstants.Push
import org.bhargav.jansho.util.generateId
import org.jetbrains.compose.resources.getString
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.notify_delivery_offer_body
import org.bhargav.jansho.generated.resources.notify_delivery_offer_title
import org.bhargav.jansho.generated.resources.notify_issue_resolved_body
import org.bhargav.jansho.generated.resources.notify_issue_resolved_body_version
import org.bhargav.jansho.generated.resources.notify_issue_resolved_title
import org.bhargav.jansho.generated.resources.notify_registration_reminder_body
import org.bhargav.jansho.generated.resources.notify_registration_reminder_title
import org.bhargav.jansho.generated.resources.notify_cart_nudge_body
import org.bhargav.jansho.generated.resources.notify_cart_nudge_title
import org.bhargav.jansho.generated.resources.notify_onboard_nudge_body
import org.bhargav.jansho.generated.resources.notify_onboard_nudge_title
import org.bhargav.jansho.generated.resources.notify_udhaar_due_body
import org.bhargav.jansho.generated.resources.notify_udhaar_due_title

/** Single entry for FCM data payloads on every platform: update open screens, then tray alert if any. */
class PushMessageHandler(
    private val gateway: NotificationGateway,
    private val preferences: AppPreferences,
) {
    /** @param showAlert false when the OS already displayed the alert (iOS background APNs). */
    suspend fun handle(data: Map<String, String>, showAlert: Boolean = true) {
        if (data[Push.KEY_EVENT] == Push.EVENT_REGISTRATION_REMINDER) {
            if (showAlert && !preferences.hasSession()) gateway.show(registrationReminderNotification())
            return
        }
        if (!preferences.hasSession()) return
        when (data[Push.KEY_EVENT]) {
            Push.EVENT_ORDER_UPDATE -> handleOrderUpdate(data, showAlert)
            Push.EVENT_DELIVERY_OFFER -> handleDeliveryOffer(data, showAlert)
            Push.EVENT_ISSUE_UPDATE -> if (showAlert) issueResolvedNotification(data)?.let(gateway::show)
            Push.EVENT_PAYMENT_UPDATE, Push.EVENT_PAYMENT_CONFIRM -> handlePayment(data, showAlert)
            Push.EVENT_UDHAAR_REMINDER -> if (showAlert) udhaarReminderNotification(data)?.let(gateway::show)
            Push.EVENT_ENGAGEMENT -> if (showAlert) engagementNotification(data)?.let(gateway::show)
        }
    }

    private suspend fun engagementNotification(data: Map<String, String>): ShopNotification? {
        val kind = data[Push.KEY_ALERT].orEmpty()
        val (title, body) = when (kind) {
            Push.ALERT_CART_NUDGE -> getString(Res.string.notify_cart_nudge_title) to getString(Res.string.notify_cart_nudge_body)
            Push.ALERT_ONBOARD_NUDGE -> getString(Res.string.notify_onboard_nudge_title) to getString(Res.string.notify_onboard_nudge_body)
            else -> {
                val title = data[Push.KEY_TITLE].orEmpty()
                val body = data[Push.KEY_BODY].orEmpty()
                if (title.isBlank()) return null
                title to body
            }
        }
        val target = data[Push.KEY_TARGET].orEmpty()
        val shopId = data[Push.KEY_SHOP_ID].orEmpty()
        val type = when (target) {
            "cart" -> AppConstants.Notification.TYPE_CART
            "onboard" -> AppConstants.Notification.TYPE_ONBOARD
            else -> AppConstants.Notification.TYPE_ENGAGE
        }
        val ref = when (type) {
            AppConstants.Notification.TYPE_CART -> shopId
            AppConstants.Notification.TYPE_ENGAGE -> if (shopId.isBlank()) target else "$target|$shopId"
            else -> null
        }
        return ShopNotification(
            id = generateId("notif"),
            title = title,
            body = body,
            orderId = ref,
            type = type,
            key = data[Push.KEY_PUSH_KEY],
            imageUrl = data[Push.KEY_IMAGE]?.takeIf { it.startsWith("https://") },
        )
    }

    private suspend fun udhaarReminderNotification(data: Map<String, String>): ShopNotification? {
        val shopId = data[Push.KEY_SHOP_ID]?.takeIf { it.isNotBlank() } ?: return null
        return ShopNotification(
            id = generateId("notif"),
            title = getString(Res.string.notify_udhaar_due_title),
            body = getString(Res.string.notify_udhaar_due_body, data[Push.KEY_AMOUNT].orEmpty(), data[Push.KEY_SHOP_NAME].orEmpty()),
            orderId = shopId,
            type = AppConstants.Notification.TYPE_UDHAAR,
            key = "${Push.EVENT_UDHAAR_REMINDER}:$shopId",
        )
    }

    private suspend fun handlePayment(data: Map<String, String>, showAlert: Boolean) {
        val intentId = data[Push.KEY_INTENT_ID]?.takeIf { it.isNotBlank() } ?: return
        PaymentUpdates.emit(intentId)
        if (!showAlert || data[Push.KEY_ALERT].isNullOrBlank()) return
        val amount = data[Push.KEY_AMOUNT].orEmpty()
        val shopName = data[Push.KEY_SHOP_NAME].orEmpty()
        val orderId = data[Push.KEY_ORDER_ID].orEmpty()
        val (title, body) = when {
            data[Push.KEY_EVENT] == Push.EVENT_PAYMENT_CONFIRM ->
                getString(Res.string.notify_payment_confirm_title) to
                    getString(Res.string.notify_payment_confirm_body, amount, data[Push.KEY_CUSTOMER_NAME].orEmpty(), intentId)
            data[Push.KEY_STATUS] == PaymentIntentStatus.SUCCESS.name ->
                getString(Res.string.notify_payment_success_title) to
                    getString(Res.string.notify_payment_success_body, amount, shopName, orderId)
            data[Push.KEY_STATUS] == PaymentIntentStatus.REFUNDED.name ->
                getString(Res.string.notify_payment_refunded_title) to
                    getString(Res.string.notify_payment_refunded_body, amount, shopName)
            data[Push.KEY_STATUS] == PaymentIntentStatus.FAILED.name ->
                getString(Res.string.notify_payment_failed_title) to
                    getString(Res.string.notify_payment_failed_body, amount, shopName)
            else -> return
        }
        gateway.show(
            ShopNotification(
                id = generateId("notif"),
                title = title,
                body = body,
                orderId = intentId,
                type = if (data[Push.KEY_EVENT] == Push.EVENT_PAYMENT_CONFIRM) {
                    AppConstants.Notification.TYPE_PAYMENT_CONFIRM
                } else {
                    AppConstants.Notification.TYPE_PAYMENT
                },
                key = "${data[Push.KEY_EVENT]}:$intentId",
            ),
        )
    }

    private suspend fun registrationReminderNotification() = ShopNotification(
        id = generateId("notif"),
        title = getString(Res.string.notify_registration_reminder_title),
        body = getString(Res.string.notify_registration_reminder_body),
        type = AppConstants.Notification.TYPE_REGISTRATION,
        key = Push.EVENT_REGISTRATION_REMINDER,
    )

    private suspend fun issueResolvedNotification(data: Map<String, String>): ShopNotification? {
        val issueId = data[Push.KEY_ISSUE_ID]?.takeIf { it.isNotBlank() } ?: return null
        val feature = data[Push.KEY_FEATURE].orEmpty()
        val fixedIn = data[Push.KEY_FIXED_IN].orEmpty()
        return ShopNotification(
            id = generateId("notif"),
            title = getString(Res.string.notify_issue_resolved_title),
            body = if (fixedIn.isBlank()) {
                getString(Res.string.notify_issue_resolved_body, feature)
            } else {
                getString(Res.string.notify_issue_resolved_body_version, feature, fixedIn)
            },
            type = AppConstants.Support.NOTIFICATION_TYPE,
            key = "${Push.ALERT_ISSUE_RESOLVED}:$issueId",
        )
    }

    private suspend fun handleOrderUpdate(data: Map<String, String>, showAlert: Boolean) {
        val orderId = data[Push.KEY_ORDER_ID]?.takeIf { it.isNotBlank() } ?: return
        val status = data[Push.KEY_STATUS]?.let { raw -> OrderStatus.entries.firstOrNull { it.name == raw } }
        OrderUpdates.emit(OrderUpdate(orderId, status))
        if (showAlert) OrderAlerts.fromPush(data)?.let(gateway::show)
    }

    private suspend fun handleDeliveryOffer(data: Map<String, String>, showAlert: Boolean) {
        if (!preferences.getPartnerOnlineDuty()) return
        val offerId = data[Push.KEY_OFFER_ID]?.takeIf { it.isNotBlank() } ?: return
        val notification = deliveryOfferNotification(
            offerId = offerId,
            orderId = data[Push.KEY_ORDER_ID],
            shopName = data[Push.KEY_SHOP_NAME].orEmpty(),
            payout = data[Push.KEY_PAYOUT].orEmpty(),
        )
        if (showAlert) gateway.show(notification) else NotificationRouter.emit(notification)
    }
}

/** Same key for socket and push so one offer produces one alert. */
internal suspend fun deliveryOfferNotification(
    offerId: String,
    orderId: String?,
    shopName: String,
    payout: String,
): ShopNotification = ShopNotification(
    id = generateId("notif"),
    title = getString(Res.string.notify_delivery_offer_title),
    body = getString(Res.string.notify_delivery_offer_body, shopName, payout),
    orderId = orderId,
    offerId = offerId,
    type = AppConstants.Notification.TYPE_DELIVERY_OFFER,
    key = "${Push.ALERT_DELIVERY_OFFER}:$offerId",
)
