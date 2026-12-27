package com.haithamassoli.aywabayan.ui.navigation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.mp.KoinPlatform

/**
 * The app's icon shortcuts. The app module publishes them through ShortcutManagerCompat, with its own icons and its
 * activity, and registers this in Koin, as it does the widgets. Called off the main thread: it asks the system for the
 * state of every icon first.
 */
interface AppShortcutHost {
    /** False when the launcher refused the list. */
    fun publish(items: List<AppShortcutItem>): Boolean
}

internal actual suspend fun publishAppShortcuts(items: List<AppShortcutItem>): Boolean {
    val host = KoinPlatform.getKoin().getOrNull<AppShortcutHost>() ?: return true
    return withContext(Dispatchers.Default) { host.publish(items) }
}
