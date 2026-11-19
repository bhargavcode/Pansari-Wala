package org.bhargav.jansho

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.bhargav.jansho.api.ApiRuntime
import org.bhargav.jansho.di.initKoin
import org.bhargav.jansho.notification.NotificationGateway
import org.bhargav.jansho.platform.PartnerLocationTracker
import org.bhargav.jansho.product.AppProduct
import org.bhargav.jansho.product.AppProductHolder
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.logger.Level

class JanshoApplication : Application(), KoinComponent {
    private val notificationGateway: NotificationGateway by inject()
    private val locationTracker: PartnerLocationTracker by inject()

    override fun onCreate() {
        super.onCreate()
        AppProductHolder.current = AppProduct.fromName(BuildConfig.APP_PRODUCT)
        ApiRuntime.baseUrl = BuildConfig.API_BASE_URL
        org.bhargav.jansho.platform.FirebaseAppConfig.projectNumber = BuildConfig.FIREBASE_PROJECT_NUMBER
        ApiRuntime.isDebugBuild = BuildConfig.DEBUG
        initKoin {
            androidLogger(Level.ERROR)
            androidContext(this@JanshoApplication)
        }
        notificationGateway.ensureChannels()
        if (AppProductHolder.current == AppProduct.DELIVERY) {
            CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                locationTracker.restore()
            }
        }
    }
}
