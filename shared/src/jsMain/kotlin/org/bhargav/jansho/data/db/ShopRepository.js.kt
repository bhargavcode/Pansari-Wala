package org.bhargav.jansho.data.db

actual fun createShopRepository(): ShopRepository = InMemoryShopRepository()
