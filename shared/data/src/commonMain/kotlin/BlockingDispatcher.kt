package com.haithamassoli.aywabayan.data

import kotlinx.coroutines.CoroutineDispatcher

/**
 * Where calls that block their thread run: files, SQLite, the Keychain. Use it in place of `Dispatchers.IO`, also for
 * a library that would choose that one by itself, as Room and Ktor do; detekt refuses the import.
 *
 * On Android it is `Dispatchers.IO`. On iOS that dispatcher never lets a thread go, and each one wakes ten times a
 * second for as long as the app runs, also while a recitation plays behind another app (BlockingDispatcher.ios.kt).
 */
expect val blockingDispatcher: CoroutineDispatcher
