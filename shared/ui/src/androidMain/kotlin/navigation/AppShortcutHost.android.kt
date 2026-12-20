package com.haithamassoli.aywabayan.ui.navigation

import org.koin.mp.KoinPlatform

/**
 * The app's icon shortcuts. The app module publishes them through ShortcutManagerCompat, with its own icons and its
 * activity, and registers this in Koin, as it does the widgets. Called on main.
 */
interface AppShortcutHost {
    /** False when the launcher refused the list. */
    fun publish(items: List<AppShortcutItem>): Boolean
}

internal actual fun publishAppShortcuts(items: List<AppShortcutItem>): Boolean =
    KoinPlatform.getKoin().getOrNull<AppShortcutHost>()?.publish(items) ?: true
