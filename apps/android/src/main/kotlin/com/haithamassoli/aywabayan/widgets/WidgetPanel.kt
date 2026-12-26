package com.haithamassoli.aywabayan.widgets

import android.app.PendingIntent
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.settings.HomeWidget

/**
 * [layout] for [widget] with all of it answering to [tap], but for the parts given a tap of their own. [ground] is the
 * colour of its panel, the one the layout has.
 */
internal fun Context.panel(
    @LayoutRes layout: Int,
    tap: PendingIntent,
    widget: HomeWidget,
    ground: WidgetTone = WidgetTone.PANEL,
): RemoteViews =
    RemoteViews(packageName, layout).apply {
        setOnClickPendingIntent(android.R.id.background, tap)
        paint(widget) { panel(ground) }
    }

/** A sentence alone in the panel, for a widget that has nothing else to show. */
internal fun Context.message(
    @StringRes text: Int,
    tap: PendingIntent,
    widget: HomeWidget,
): RemoteViews =
    panel(R.layout.widget_message, tap, widget, WidgetTone.PRIMARY).apply {
        setTextViewText(R.id.message, getString(text))
        paint(widget) {
            icon(R.id.widget_decor, WidgetTone.TEXT)
            badge(R.id.message_icon)
            text(R.id.message, WidgetTone.ON_PRIMARY)
        }
    }

/** Gives the room of a hidden view to the ones beside it. */
internal fun RemoteViews.show(
    id: Int,
    shown: Boolean,
) = setViewVisibility(id, if (shown) View.VISIBLE else View.GONE)
