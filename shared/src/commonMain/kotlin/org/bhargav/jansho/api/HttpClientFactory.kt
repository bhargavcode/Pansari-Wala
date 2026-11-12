package org.bhargav.jansho.api

import io.ktor.client.HttpClient

expect fun createPlatformHttpClient(): HttpClient
