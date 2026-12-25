package com.haithamassoli.aywabayan.widgets

import android.app.PendingIntent
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import com.haithamassoli.aywabayan.R

/** [layout] with all of it answering to [tap], but for the parts given a tap of their own. */
internal fun Context.panel(
    @LayoutRes layout: Int,
    tap: PendingIntent,
): RemoteViews =
    RemoteViews(packageName, layout).apply {
        setOnClickPendingIntent(android.R.id.background, tap)
    }

/** A sentence alone in the panel, for a widget that has nothing else to show. */
internal fun Context.message(
    @StringRes text: Int,
    tap: PendingIntent,
): RemoteViews = panel(R.layout.widget_message, tap).apply { setTextViewText(R.id.message, getString(text)) }

/** Gives the room of a hidden view to the ones beside it. */
internal fun RemoteViews.show(
    id: Int,
    shown: Boolean,
) = setViewVisibility(id, if (shown) View.VISIBLE else View.GONE)
