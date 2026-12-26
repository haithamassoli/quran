package com.haithamassoli.aywabayan.widgets

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import com.haithamassoli.aywabayan.listening.AndroidListeningWidgets
import com.haithamassoli.aywabayan.reading.AndroidReadingWidgets
import com.haithamassoli.aywabayan.reading.AndroidWirdWidgets
import com.haithamassoli.aywabayan.reminders.refreshWidgets
import com.haithamassoli.aywabayan.reminders.reminderPreferences
import com.haithamassoli.aywabayan.reminders.reminderWork
import com.haithamassoli.aywabayan.reminders.showTasbih
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.widgets.WidgetLookHost
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext

private const val LOOKS = "widgetLooks"

/**
 * Keeps the looks of the widgets with the settings of the reminders, which a process that only draws a widget reads
 * anyway, and draws again those that a change reaches: from what each has on disk, never from the database.
 */
internal class AndroidWidgetLooks(
    private val context: Context,
) : WidgetLookHost {
    // Before Android 12 an update can give a view one colour only, not one by day and one by night.
    override val colors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    override val wallpaper = colors
    override val transparency = colors

    /** The widgets of a drawing that is queued and has not begun, and so will show the newest looks. */
    private val waiting = mutableSetOf<HomeWidget>()

    fun attach() = WidgetLooks.attach(this, context.reminderPreferences.getString(LOOKS, null).orEmpty())

    override fun save(
        json: String,
        changed: Set<HomeWidget>,
    ) {
        context.reminderPreferences.edit { putString(LOOKS, json) }
        if (changed.isEmpty()) return
        val idle = synchronized(waiting) { waiting.isEmpty().also { waiting += changed } }
        if (idle) {
            reminderWork {
                redraw(synchronized(waiting) { waiting.toSet().also { waiting.clear() } })
            }
        }
    }

    private suspend fun redraw(widgets: Set<HomeWidget>) {
        if (widgets.any { it in OfReminders }) context.refreshWidgets()
        if (HomeWidget.TASBIH in widgets) context.showTasbih()
        val koin = GlobalContext.get()
        koin.get<AndroidReadingWidgets>().run {
            if (HomeWidget.BOOKMARKS in widgets) drawBookmarks()
            if (HomeWidget.WIRD in widgets) drawWird()
            if (HomeWidget.AYAH in widgets) drawAyah()
        }
        if (HomeWidget.DAILY_WIRD in widgets) koin.get<AndroidWirdWidgets>().draw()
        if (widgets.any { it in Players }) {
            // What the players show belongs to the main thread, where the recitation reports to them.
            withContext(Dispatchers.Main) { koin.get<AndroidListeningWidgets>().render() }
        }
    }

    private companion object {
        val OfReminders = setOf(HomeWidget.PRAYER, HomeWidget.NEXT_PRAYER, HomeWidget.DHIKR, HomeWidget.DUA)
        val Players = setOf(HomeWidget.LISTENING_COVER, HomeWidget.LISTENING_BAR, HomeWidget.LISTENING_STAGE)
    }
}
