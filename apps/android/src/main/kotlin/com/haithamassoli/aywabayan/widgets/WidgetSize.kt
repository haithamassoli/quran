package com.haithamassoli.aywabayan.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Size
import android.util.SizeF
import android.widget.RemoteViews
import androidx.core.os.BundleCompat

/** What a widget two, three or four cells wide and two high measures on a common phone, in dp. */
internal val TWO_CELLS = Size(170, 200)
internal val THREE_CELLS = Size(260, 200)
internal val FOUR_CELLS = Size(350, 200)

/** «مسرح», four cells wide and high. */
internal val STAGE_CELLS = Size(350, 400)

/** In dp: below it a widget has the height of one cell, and keeps to one line of things beside each other. */
internal const val LOW = 150

/** In dp: below it, one cell of a phone held sideways, the padding of the panel is halved for what stands in it. */
internal const val TINY = 64

/** In dp: from it on a widget is three cells high, and what stood side by side fits under each other. */
internal const val TALL = 300

/** In dp: below it a widget has no room for two things and their texts side by side. */
internal const val NARROW = 230

/**
 * In dp, every size the launcher may show the widget at, so that turning the phone or unfolding it needs no update:
 * from Android 12 as it lists them, before it the portrait one and then the landscape one. [usual] stands in for a
 * launcher that reports a size only after the first update.
 */
internal fun AppWidgetManager.sizesOf(
    id: Int,
    usual: Size,
): List<Size> {
    val options = getAppWidgetOptions(id)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val listed =
            BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        val sizes =
            listed
                .orEmpty()
                .map { Size(it.width.toInt(), it.height.toInt()) }
                .filter { it.width > 0 && it.height > 0 }
                .distinct()
        if (sizes.isNotEmpty()) return sizes.take(MOST_SIZES)
    }
    val portrait =
        options.size(
            AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
            AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,
        )
    val landscape =
        options.size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    return listOf(portrait ?: usual, landscape ?: portrait ?: usual).distinct()
}

private fun Bundle.size(
    width: String,
    height: String,
): Size? = Size(getInt(width), getInt(height)).takeIf { it.width > 0 && it.height > 0 }

/** [views] for each of [sizes], of which the launcher shows the one that fits. */
internal fun fitting(
    sizes: List<Size>,
    views: List<RemoteViews>,
): RemoteViews =
    when {
        views.size == 1 -> {
            views.single()
        }

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            RemoteViews(sizes.map { SizeF(it.width.toFloat(), it.height.toFloat()) }.zip(views).toMap())
        }

        else -> {
            val (portrait, landscape) = views
            RemoteViews(landscape, portrait)
        }
    }

/** The most sizes one update may hold. */
private const val MOST_SIZES = 16

/**
 * The padding of [view], [usual] dp as its layout has it, or less in a widget below [TINY]. Set in both cases: a
 * launcher reuses the views of one size for another.
 */
internal fun RemoteViews.pad(
    context: Context,
    size: Size,
    usual: Int = PANEL_PADDING,
    view: Int = android.R.id.background,
    least: Int = TIGHT,
) {
    val density = context.resources.displayMetrics.density
    val padding = ((if (size.height < TINY) least else usual) * density).toInt()
    setViewPadding(view, padding, padding, padding, padding)
}

/** `widget_padding`, in dp. */
private const val PANEL_PADDING = 8
private const val TIGHT = 4

/** How much larger than usual the reader has set the texts of the system. */
internal val Context.fontScale: Float get() = resources.configuration.fontScale

/** Draws each size once for all the widgets among [ids] that have the same ones. */
internal inline fun AppWidgetManager.update(
    ids: IntArray,
    usual: Size,
    views: (Size) -> RemoteViews,
) {
    for ((sizes, same) in ids.groupBy { sizesOf(it, usual) }) {
        updateAppWidget(same.toIntArray(), fitting(sizes, sizes.map { views(it) }))
    }
}
