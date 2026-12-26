package org.bhargav.jansho.notification

import com.google.firebase.messaging.FirebaseMessaging
import org.bhargav.jansho.util.AppConstants

actual val pushPlatform: String? = AppConstants.Push.PLATFORM_ANDROID

actual fun requestPushToken() {
    runCatching {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            val token = task.result
            if (task.isSuccessful && !token.isNullOrBlank()) {
                PushSignals.token.value = token
            }
        }
    }
}
