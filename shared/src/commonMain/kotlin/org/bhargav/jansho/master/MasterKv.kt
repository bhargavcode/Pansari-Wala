package org.bhargav.jansho.master

expect fun masterKvGet(key: String): String?
expect fun masterKvSet(key: String, value: String)
expect fun masterKvRemove(key: String)
expect fun masterSessionGet(key: String): String?
expect fun masterSessionSet(key: String, value: String)
expect fun masterSessionRemove(key: String)
expect fun leaveMasterSite()
