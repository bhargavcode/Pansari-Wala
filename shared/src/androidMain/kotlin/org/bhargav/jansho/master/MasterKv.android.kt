package org.bhargav.jansho.master

private val memory = mutableMapOf<String, String>()
private val session = mutableMapOf<String, String>()

actual fun masterKvGet(key: String): String? = memory[key]
actual fun masterKvSet(key: String, value: String) { memory[key] = value }
actual fun masterKvRemove(key: String) { memory.remove(key) }
actual fun masterSessionGet(key: String): String? = session[key]
actual fun masterSessionSet(key: String, value: String) { session[key] = value }
actual fun masterSessionRemove(key: String) { session.remove(key) }
actual fun leaveMasterSite() = Unit
