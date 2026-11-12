package org.bhargav.jansho.platform

import org.bhargav.jansho.util.AppConstants

actual fun appBuildInfo(): AppBuildInfo =
    AppBuildInfo(versionName = AppConstants.Support.WEB_VERSION, versionCode = 0L, platform = AppConstants.Support.PLATFORM_WEB)
