package com.haithamassoli.aywabayan.widgets

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.settings.WidgetCustomizer
import com.haithamassoli.aywabayan.ui.widgets.isCustomizable

/**
 * The look of one kind of widget over the home screen, for the launcher's «settings» of a placed one (Android 12 and
 * later: `res/xml-v31`). An older launcher would open it each time a widget is placed, before the widget shows.
 *
 * A widget has a look without it, so whatever happens here the launcher is told to keep the widget.
 */
class WidgetSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The sheet draws behind the system bars, as in the app.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val widget = widgetOf(id)
        if (widget == null) {
            finish()
            return
        }
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        setContent {
            WidgetCustomizer(widget, onDone = ::finish)
        }
    }

    /** `null` for an id that is not of a widget of this app, or no longer, and for one with nothing to choose. */
    private fun widgetOf(id: Int): HomeWidget? {
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider ?: return null
        return HomeWidget.entries.firstOrNull { it.provider.name == provider.className && it.isCustomizable }
    }
}
