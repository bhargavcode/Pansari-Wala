package org.bhargav.jansho

import android.content.Intent
import android.os.Bundle
import org.bhargav.jansho.notification.handleNotificationIntent
import org.bhargav.jansho.platform.AndroidActivityHolder
import org.bhargav.jansho.platform.RazorpayCheckoutActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : RazorpayCheckoutActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AndroidActivityHolder.activity = this
        if (savedInstanceState == null) handleNotificationIntent(intent)
        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    override fun onDestroy() {
        if (AndroidActivityHolder.activity === this) {
            AndroidActivityHolder.activity = null
        }
        super.onDestroy()
    }
}
