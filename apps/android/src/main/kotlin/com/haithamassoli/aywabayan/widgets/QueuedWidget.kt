package com.haithamassoli.aywabayan.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import com.haithamassoli.aywabayan.reminders.receive

/**
 * Placed, resized, removed or restored by the launcher: [draw] this kind again, in the reminders' queue. The widgets of
 * the player are not among these, as the recitation reports to them on the main thread.
 */
internal abstract class QueuedWidget(
    private val draw: suspend Context.() -> Unit,
) : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) = redraw(context)

    /** Each has a layout for the size it is given. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) = redraw(context)

    /** Nothing is left to draw; the alarm that renews this kind may have to go. */
    override fun onDisabled(context: Context) = redraw(context)

    private fun redraw(context: Context) = receive { context.draw() }
}
