package com.haithamassoli.aywabayan.shortcuts

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.haithamassoli.aywabayan.MainActivity
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.navigation.AppShortcut
import com.haithamassoli.aywabayan.ui.navigation.AppShortcutHost
import com.haithamassoli.aywabayan.ui.navigation.AppShortcutItem
import com.haithamassoli.aywabayan.ui.navigation.AppShortcuts

/**
 * The shortcuts of a long press on the launcher icon, which the shared code lists (`navigation/AppShortcuts.kt`).
 *
 * Dynamic shortcuts, not a `shortcuts.xml`: the static ones always start the activity with `FLAG_ACTIVITY_CLEAR_TASK`,
 * which would end a recitation take or the page the reader was on, and their XML names one application ID where
 * the debug and beta builds have their own. They appear from the first launch on, which the data pack needs anyway.
 * Updates come only while the app is in the foreground, where the launcher does not rate-limit them.
 */
internal class AndroidAppShortcuts(
    private val context: Context,
) : AppShortcutHost {
    override fun publish(items: List<AppShortcutItem>): Boolean {
        val shortcuts =
            items.mapIndexed { rank, item ->
                ShortcutInfoCompat
                    .Builder(context, item.shortcut.id)
                    .setShortLabel(item.title)
                    .setLongLabel(item.longTitle)
                    .setIcon(IconCompat.createWithResource(context, item.shortcut.icon))
                    .setIntent(shortcutIntent(context, item.shortcut))
                    .setRank(rank)
                    .build()
            }
        // Replaces the whole list: a bookmark shortcut whose bookmarks were all taken off goes away with it. A
        // shortcut the reader pinned to the home screen stays, and opens the reader's last bookmark if there is one.
        return ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
    }
}

/**
 * Brings the running reader forward rather than a new one: the launcher adds `FLAG_ACTIVITY_NEW_TASK`, which with
 * these flags clears nothing above the one activity and hands it the intent in `onNewIntent`.
 */
private fun shortcutIntent(
    context: Context,
    shortcut: AppShortcut,
): Intent =
    Intent(context, MainActivity::class.java)
        .setAction(OPEN_SHORTCUT)
        .putExtra(EXTRA_SHORTCUT, shortcut.id)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

@get:DrawableRes
private val AppShortcut.icon: Int
    get() =
        when (this) {
            AppShortcut.SEARCH -> R.drawable.shortcut_search
            AppShortcut.DAILY -> R.drawable.shortcut_daily
            AppShortcut.LISTEN -> R.drawable.shortcut_listen
            AppShortcut.BOOKMARK -> R.drawable.shortcut_bookmark
        }

private const val OPEN_SHORTCUT = "com.haithamassoli.aywabayan.OPEN_SHORTCUT"
private const val EXTRA_SHORTCUT = "shortcut"
private const val PENDING_SHORTCUT = "pendingShortcut"

/**
 * Keeps a shortcut that has not reached its screen yet, behind the pack's installation or the tour, should Android
 * end the process meanwhile: the recreated activity has no intent to open it from. One already opened is not kept,
 * so a later recreation never opens it twice.
 */
internal fun Bundle.savePendingShortcut() {
    AppShortcuts.pending?.let { putString(PENDING_SHORTCUT, it) }
}

/** Opens again what [savePendingShortcut] kept. */
internal fun Bundle.restorePendingShortcut() {
    getString(PENDING_SHORTCUT)?.let(AppShortcuts::open)
}

/** Opens the shortcut a launcher started the activity with, if it did. */
internal fun Intent.openShortcutIfRequested(context: Context) {
    if (action != OPEN_SHORTCUT) return
    val id = getStringExtra(EXTRA_SHORTCUT) ?: return
    // Lets the launcher and the system's suggestions learn which shortcuts the reader uses.
    if (AppShortcuts.open(id)) ShortcutManagerCompat.reportShortcutUsed(context, id)
}
