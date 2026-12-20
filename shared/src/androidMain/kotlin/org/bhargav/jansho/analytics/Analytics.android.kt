package org.bhargav.jansho.analytics

private class AndroidAnalytics : Analytics {
    override fun log(event: AnalyticsEvent) {
        // Ready to swap for FirebaseAnalytics.logEvent(event.name, Bundle)
    }
}

actual fun createAnalytics(): Analytics = AndroidAnalytics()
