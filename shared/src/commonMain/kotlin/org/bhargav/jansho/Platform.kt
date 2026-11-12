package org.bhargav.jansho

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform