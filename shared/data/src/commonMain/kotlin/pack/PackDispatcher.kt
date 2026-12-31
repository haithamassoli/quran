package com.haithamassoli.aywabayan.data.pack

import kotlinx.coroutines.CoroutineDispatcher

/**
 * Where the files of the data pack and its databases are read: only reads, and all of them short.
 *
 * `Dispatchers.IO` on Android. On iOS that one never lets a thread go, and each wakes ten times a second for as long as
 * the app runs. A page reads its fifteen lines at once, so the pages alone left dozens of them (PackDispatcher.ios.kt).
 * What writes, waits for the network or opens the Keychain stays on `Dispatchers.IO`, on iOS too: it needs few threads.
 */
internal expect val packDispatcher: CoroutineDispatcher
