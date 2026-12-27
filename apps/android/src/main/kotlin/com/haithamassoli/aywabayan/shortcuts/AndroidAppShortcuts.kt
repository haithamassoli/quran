package com.haithamassoli.aywabayan.shortcuts

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.core.content.getSystemService
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.haithamassoli.aywabayan.AppActivity
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.icons.component
import com.haithamassoli.aywabayan.icons.iconInUse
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
    /** Under the lock that `AndroidAppIcons` changes the icon under: the list belongs to the icon in use. */
    @Synchronized
    override fun publish(items: List<AppShortcutItem>): Boolean {
        val icon = context.iconInUse().component(context)
        val shortcuts =
            items.mapIndexed { rank, item ->
                ShortcutInfoCompat
                    .Builder(context, item.shortcut.id)
                    .setShortLabel(item.title)
                    .setLongLabel(item.longTitle)
                    .setIcon(IconCompat.createWithResource(context, item.shortcut.icon))
                    .setIntent(openIntent(context, item.shortcut.id))
                    .setActivity(icon)
                    .setRank(rank)
                    .build()
            }
        // Replaces the whole list: a bookmark shortcut whose bookmarks were all taken off goes away with it. A
        // shortcut the reader pinned to the home screen stays, and opens the reader's last bookmark if there is one.
        return ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
    }

    /**
     * Hands the shortcuts over to another [icon] of the app, while the one that has them is still enabled: with it the
     * system would take the listed ones away and turn off those pinned to the home screen, for good. A pinned one gets
     * its intent again too, as it can be from a version whose activity had the name of an icon. `false` when the system
     * did not take them all.
     *
     * Asked of the system itself and not of androidx, which before Android 11 leaves out, without a word, a shortcut
     * whose icon is not given again.
     */
    fun moveTo(icon: ComponentName): Boolean {
        val manager = context.getSystemService<ShortcutManager>() ?: return true
        val listed = manager.dynamicShortcuts.map { it.id }
        val pinned = manager.pinnedShortcuts.map { it.id } - listed.toSet()
        // Those only pinned go one by one. The system counts all of one call against the most an icon may list, five
        // before Android 10, and throws above it.
        val calls = listOf(listed) + pinned.map { listOf(it) }
        return try {
            calls.filter { it.isNotEmpty() }.all { ids -> manager.updateShortcuts(ids.map { shortcutOn(icon, it) }) }
        } catch (e: IllegalArgumentException) {
            // A phone that allows fewer.
            Log.w(TAG, "The shortcuts stay with the icon before", e)
            false
        }
    }

    /** What changes of the shortcut [id]; the system keeps its name, picture and place. */
    private fun shortcutOn(
        icon: ComponentName,
        id: String,
    ) = ShortcutInfo
        .Builder(context, id)
        .setActivity(icon)
        .setIntent(openIntent(context, id))
        .build()
}

/**
 * Opens the app link [id] (`AppLink`). Brings the running reader forward rather than a new one: the launcher adds
 * `FLAG_ACTIVITY_NEW_TASK`, which with these flags clears nothing above the one activity and hands it the intent in
 * `onNewIntent`.
 */
internal fun openIntent(
    context: Context,
    id: String,
): Intent =
    Intent(context, AppActivity::class.java)
        .setAction(OPEN_SHORTCUT)
        .putExtra(EXTRA_SHORTCUT, id)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

/**
 * A widget's tap on the app link [id]. The data tells one link's intent from another's: Android compares pending
 * intents without their extras, and every bookmark of a widget would open the same one.
 */
internal fun Context.linkIntent(id: String): PendingIntent =
    PendingIntent.getActivity(
        this,
        0,
        openIntent(this, id).setData(Uri.fromParts("aywabayan", id, null)),
        PendingIntent.FLAG_IMMUTABLE,
    )

/** A widget's or a reminder's tap that opens the screen [action] asks for, over the one the reader left. */
internal fun Context.actionIntent(action: String): PendingIntent =
    PendingIntent.getActivity(
        this,
        0,
        Intent(this, AppActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

/** A widget's tap that only opens the app, where the reader left it. */
internal fun Context.appIntent(): PendingIntent =
    PendingIntent.getActivity(
        this,
        0,
        Intent(this, AppActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

@get:DrawableRes
private val AppShortcut.icon: Int
    get() =
        when (this) {
            AppShortcut.SEARCH -> R.drawable.shortcut_search
            AppShortcut.WIRD, AppShortcut.KHATMA -> R.drawable.shortcut_wird
            AppShortcut.DAILY -> R.drawable.shortcut_daily
            AppShortcut.LISTEN -> R.drawable.shortcut_listen
            AppShortcut.BOOKMARK -> R.drawable.shortcut_bookmark
        }

private const val TAG = "AppShortcuts"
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

/** Opens the shortcut, the widget's link or the address ([LinkActivity]) the activity was started with, if it was. */
internal fun Intent.openShortcutIfRequested(context: Context) {
    if (action != OPEN_SHORTCUT) return
    val id = getStringExtra(EXTRA_SHORTCUT) ?: return
    // Lets the launcher and the system's suggestions learn which shortcuts the reader uses. A widget's own links, such
    // as one bookmark, are not among them.
    if (AppShortcuts.open(id) && AppShortcut.of(id) != null) ShortcutManagerCompat.reportShortcutUsed(context, id)
}
