package org.bhargav.jansho.analytics

private class WasmAnalytics : Analytics {
    override fun log(event: AnalyticsEvent) {
        // Ready to swap for a platform analytics SDK.
    }
}

actual fun createAnalytics(): Analytics = WasmAnalytics()
