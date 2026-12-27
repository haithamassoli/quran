package com.haithamassoli.aywabayan.icons

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import androidx.core.content.getSystemService
import com.haithamassoli.aywabayan.AppActivity
import com.haithamassoli.aywabayan.shortcuts.AndroidAppShortcuts
import com.haithamassoli.aywabayan.ui.reader.recitesInBackground
import com.haithamassoli.aywabayan.ui.settings.AppIcon
import com.haithamassoli.aywabayan.ui.settings.AppIcons
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The launcher icon as one of the manifest's aliases of [AppActivity]. The system keeps which one is enabled, through
 * updates too.
 *
 * The icon changes when the reader leaves the app ([showChosen]) and not at the tap, which would close the app in the
 * middle of their choice. A choice still waiting for that is only in memory: if the system ends the process first, the
 * icon stays as it was and the settings show that one again.
 */
internal class AndroidAppIcons(
    private val context: Context,
    private val shortcuts: AndroidAppShortcuts,
) : AppIcons {
    /** The icons the system has enabled, asked at the first need: a call for each icon, which a start does without. */
    private var asked: Set<AppIcon>? = null
    private val enabled: Set<AppIcon> get() = asked ?: context.enabledIcons().also { asked = it }

    private val chosen by lazy { MutableStateFlow(enabled.inUse()) }
    override val current: StateFlow<AppIcon> by lazy { chosen.asStateFlow() }

    /** Whether the app is about to be left for a screen it opened, in the task of another app maybe. */
    private var visiting = false

    override fun choose(icon: AppIcon) {
        chosen.value = icon
    }

    /** The app opens a screen of another app, which the reader comes back from: they do not leave with it. */
    fun visitsAnother() {
        visiting = true
    }

    fun isBack() {
        visiting = false
    }

    /**
     * Changes the icon as [activity] leaves the screen, and ends its task with it: the system closes a task whose icon is
     * gone, seconds later, when the reader may have opened the app again from the new one. The next tap opens the page
     * they left, without what was open over it.
     *
     * Not while that would take something away, but at the next time they leave: a screen of another app that this one
     * opened, a take that listens in the background, the page behind the phone's lock, or the page itself, which the
     * system stops and starts again for a change such as the size of its text.
     *
     * With an icon left over from a change that did not finish, this ends it.
     */
    fun showChosen(activity: Activity) {
        val icon = chosen.value
        if (enabled == setOf(icon) || visiting || !activity.canBeClosed()) return
        val before = enabled - icon
        // Not while the shortcuts are being listed, off the main thread: they would go to the icon that is taken away.
        synchronized(shortcuts) {
            // The new one first: with none enabled, even for a moment, a launcher takes the app off the home screen.
            context.enable(icon, true)
            if (shortcuts.moveTo(icon.component(context))) {
                before.forEach { context.enable(it, false) }
                activity.finishAndRemoveTask()
            } else if (icon !in enabled) {
                // Without the old icon the shortcuts on the home screen would be turned off for good, so it stays for
                // now.
                shortcuts.moveTo(enabled.inUse().component(context))
                context.enable(icon, false)
            }
        }
        asked = context.enabledIcons()
    }
}

private fun Activity.canBeClosed(): Boolean {
    val alone = getSystemService<ActivityManager>()?.appTasks.orEmpty().all { (it.taskInfo?.numActivities ?: 0) <= 1 }
    return alone && !isChangingConfigurations && !recitesInBackground() &&
        getSystemService<PowerManager>()?.isInteractive == true
}

internal fun Context.iconInUse(): AppIcon = enabledIcons().inUse()

/** One, unless the process ended in the middle of a change. */
private fun Context.enabledIcons(): Set<AppIcon> =
    AppIcon.entries.filterTo(mutableSetOf()) {
        when (packageManager.getComponentEnabledSetting(it.component(this))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> it == AppIcon.GREEN
            else -> false
        }
    }

/** Of two, the one the reader chose: green is also there before any choice. */
private fun Set<AppIcon>.inUse(): AppIcon = firstOrNull { it != AppIcon.GREEN } ?: AppIcon.GREEN

/** The manifest's alias: a class name of the code's package, whatever the ID of the build. */
internal fun AppIcon.component(context: Context): ComponentName {
    val code = AppActivity::class.java.name.substringBeforeLast('.')
    return ComponentName(context, if (this == AppIcon.GREEN) "$code.MainActivity" else "$code.icons.$id")
}

/** Back to the manifest's own state where it says the same, so that only the icon in use is ever marked enabled. */
private fun Context.enable(
    icon: AppIcon,
    enabled: Boolean,
) {
    val state =
        when {
            enabled == (icon == AppIcon.GREEN) -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            enabled -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else -> PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
    packageManager.setComponentEnabledSetting(icon.component(this), state, PackageManager.DONT_KILL_APP)
}
