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
import com.haithamassoli.aywabayan.ui.widgets.WidgetLookHost
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext
import java.util.concurrent.atomic.AtomicBoolean

private const val LOOKS = "widgetLooks"

/**
 * Keeps the looks of the widgets with the settings of the reminders, which a process that only draws a widget reads
 * anyway, and draws every widget again when one changes: from what each has on disk, never from the database.
 */
internal class AndroidWidgetLooks(
    private val context: Context,
) : WidgetLookHost {
    // Before Android 12 an update can give a view one colour only, not one by day and one by night.
    override val colors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    override val wallpaper = colors
    override val transparency = colors

    /** Whether a drawing is queued that has not begun, and so will show the newest looks. */
    private val queued = AtomicBoolean()

    fun attach() = WidgetLooks.attach(this, context.reminderPreferences.getString(LOOKS, null).orEmpty())

    override fun save(json: String) {
        context.reminderPreferences.edit { putString(LOOKS, json) }
        if (queued.compareAndSet(false, true)) {
            reminderWork {
                queued.set(false)
                redraw()
            }
        }
    }

    private suspend fun redraw() {
        context.refreshWidgets()
        context.showTasbih()
        val koin = GlobalContext.get()
        koin.get<AndroidReadingWidgets>().run {
            drawBookmarks()
            drawWird()
            drawAyah()
        }
        koin.get<AndroidWirdWidgets>().draw()
        // What the players show belongs to the main thread, where the recitation reports to them.
        withContext(Dispatchers.Main) { koin.get<AndroidListeningWidgets>().render() }
    }
}
