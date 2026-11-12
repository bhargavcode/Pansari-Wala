package org.bhargav.jansho.product

import org.bhargav.jansho.util.AppConstants
import platform.Foundation.NSBundle

actual fun currentAppProduct(): AppProduct {
    val raw = NSBundle.mainBundle.objectForInfoDictionaryKey("JanshoProduct") as? String
    return AppProduct.fromName(raw).also { AppProductHolder.current = it }
}
