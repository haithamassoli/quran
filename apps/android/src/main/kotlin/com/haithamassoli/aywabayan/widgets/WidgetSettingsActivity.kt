package com.haithamassoli.aywabayan.widgets

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.reading.AndroidWirdWidgets
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.settings.WidgetCustomizer
import com.haithamassoli.aywabayan.ui.settings.WirdWidgetChooser
import com.haithamassoli.aywabayan.ui.widgets.isCustomizable
import org.koin.core.context.GlobalContext

/**
 * The look of one kind of widget, and what one copy of «وردي» shows, over the home screen, for the launcher's
 * «settings» of a placed one (Android 12 and later: `res/xml-v31`). An older launcher would open it each time a widget
 * is placed, before the widget shows.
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
        val wird = GlobalContext.get().get<AndroidWirdWidgets>()
        // With one wird there is nothing to choose from, unless it is what the copy is kept to.
        val choices = if (widget == HomeWidget.DAILY_WIRD) wird.choices(id) else null
        val asks = choices != null && (choices.wirds.size > 1 || choices.chosen != null)
        setContent {
            var looks by rememberSaveable { mutableStateOf(!asks) }
            if (looks || choices == null) {
                WidgetCustomizer(widget, onDone = ::finish)
            } else {
                var chosen by remember { mutableStateOf(choices.chosen) }
                WirdWidgetChooser(
                    question = stringResource(R.string.widget_daily_wird_shows),
                    all = stringResource(R.string.widget_daily_wird_all),
                    wirds = choices.wirds,
                    chosen = chosen,
                    onChoose = {
                        chosen = it
                        wird.choose(id, it)
                    },
                    onLooks = { looks = true },
                    onDone = ::finish,
                )
            }
        }
    }

    /** `null` for an id that is not of a widget of this app, or no longer, and for one with nothing to choose. */
    private fun widgetOf(id: Int): HomeWidget? {
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider ?: return null
        return HomeWidget.entries.firstOrNull { it.provider.name == provider.className && it.isCustomizable }
    }
}
