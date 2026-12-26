package com.haithamassoli.aywabayan.widgets

import android.content.res.ColorStateList
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.settings.WidgetPalette
import com.haithamassoli.aywabayan.ui.settings.seeThrough
import com.haithamassoli.aywabayan.ui.widgets.WidgetAppearance
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks

/** One colour of the resources: as the phone is, and by day and by night whatever the phone is. */
internal class WidgetColor(
    @param:ColorRes val auto: Int,
    @param:ColorRes val day: Int,
    @param:ColorRes val night: Int,
) {
    @ColorRes
    fun on(appearance: WidgetAppearance): Int =
        when (appearance) {
            WidgetAppearance.AUTO -> auto
            WidgetAppearance.LIGHT -> day
            WidgetAppearance.DARK -> night
        }
}

/** The roles of [WidgetPalette], each with the resource that has it in the colours of the wallpaper. */
internal enum class WidgetTone(
    val wallpaper: WidgetColor,
    val of: (WidgetPalette) -> Color,
) {
    PANEL(
        WidgetColor(R.color.wallpaper_background, R.color.wallpaper_background_day, R.color.wallpaper_background_night),
        WidgetPalette::panel,
    ),
    TILE(
        WidgetColor(R.color.wallpaper_tile, R.color.wallpaper_tile_day, R.color.wallpaper_tile_night),
        WidgetPalette::tile,
    ),
    TEXT(
        WidgetColor(R.color.wallpaper_foreground, R.color.wallpaper_foreground_day, R.color.wallpaper_foreground_night),
        WidgetPalette::text,
    ),
    SECONDARY_TEXT(
        WidgetColor(R.color.wallpaper_secondary, R.color.wallpaper_secondary_day, R.color.wallpaper_secondary_night),
        WidgetPalette::secondaryText,
    ),
    ACCENT(
        WidgetColor(R.color.wallpaper_accent, R.color.wallpaper_accent_day, R.color.wallpaper_accent_night),
        WidgetPalette::accent,
    ),
    ON_ACCENT(
        WidgetColor(R.color.wallpaper_on_accent, R.color.wallpaper_on_accent_day, R.color.wallpaper_on_accent_night),
        WidgetPalette::onAccent,
    ),
    TRACK(
        WidgetColor(R.color.wallpaper_track, R.color.wallpaper_track_day, R.color.wallpaper_track_night),
        WidgetPalette::track,
    ),
    PRIMARY(
        WidgetColor(
            R.color.wallpaper_primary_container,
            R.color.wallpaper_primary_container_day,
            R.color.wallpaper_primary_container_night,
        ),
        WidgetPalette::primary,
    ),
    ON_PRIMARY(
        WidgetColor(
            R.color.wallpaper_on_primary_container,
            R.color.wallpaper_on_primary_container_day,
            R.color.wallpaper_on_primary_container_night,
        ),
        WidgetPalette::onPrimary,
    ),
    SECONDARY(
        WidgetColor(
            R.color.wallpaper_secondary_container,
            R.color.wallpaper_secondary_container_day,
            R.color.wallpaper_secondary_container_night,
        ),
        WidgetPalette::secondary,
    ),
    ON_SECONDARY(
        WidgetColor(
            R.color.wallpaper_on_secondary_container,
            R.color.wallpaper_on_secondary_container_day,
            R.color.wallpaper_on_secondary_container_night,
        ),
        WidgetPalette::onSecondary,
    ),
    TERTIARY(
        WidgetColor(
            R.color.wallpaper_tertiary_container,
            R.color.wallpaper_tertiary_container_day,
            R.color.wallpaper_tertiary_container_night,
        ),
        WidgetPalette::tertiary,
    ),
    ON_TERTIARY(
        WidgetColor(
            R.color.wallpaper_on_tertiary_container,
            R.color.wallpaper_on_tertiary_container_day,
            R.color.wallpaper_on_tertiary_container_night,
        ),
        WidgetPalette::onTertiary,
    ),
}

/**
 * Puts the colours the reader chose for [widget] on what [draw] names. Before Android 12 it does nothing, as a widget
 * could be given only one colour there, wrong by day or by night: it keeps those of its layout.
 *
 * A launcher puts a new update on the views it has, so what one look sets every look has to set. Whatever a layout
 * colours is therefore named here too, also for a look that is the layout's own.
 */
internal inline fun RemoteViews.paint(
    widget: HomeWidget,
    draw: WidgetPaint.() -> Unit,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) WidgetPaint(this, widget).draw()
}

/**
 * Colours by day and by night in one update, so that the launcher's night mode recolours a widget without the app. Those
 * of the wallpaper go as resources, not as values, for the same reason: the launcher reads them again when it changes.
 */
@RequiresApi(Build.VERSION_CODES.S)
internal class WidgetPaint(
    private val views: RemoteViews,
    widget: HomeWidget,
) {
    private val look = WidgetLooks.of(widget)
    private val colors = WidgetLooks.colors(widget)?.let { if (look.transparency > 0) it.seeThrough() else it }

    /** The ground of the whole widget, the only part of it that is see-through. */
    fun panel(tone: WidgetTone) {
        // The tint is multiplied by what it is put on. So the transparency is the drawable's, and the wallpaper's
        // colours need no value of their own for each step.
        views.setInt(android.R.id.background, "setBackgroundResource", panelOf(look.transparency))
        ground(android.R.id.background, tone)
    }

    fun ground(
        id: Int,
        tone: WidgetTone,
    ) = tint(id, "setBackgroundTintList", tone)

    fun icon(
        id: Int,
        tone: WidgetTone,
    ) = tint(id, "setImageTintList", tone)

    fun text(
        id: Int,
        tone: WidgetTone,
    ) = tint(id, "setTextColor", tone)

    /** An icon and the cookie, the circle or the button behind it. */
    fun badge(
        id: Int,
        ground: WidgetTone = WidgetTone.ACCENT,
        icon: WidgetTone = WidgetTone.ON_ACCENT,
    ) {
        ground(id, ground)
        icon(id, icon)
    }

    /** A ProgressBar: the drawable of its rest is faint by itself, and stays so under the tint. */
    fun progress(
        id: Int,
        done: WidgetTone,
        rest: WidgetTone,
    ) {
        tint(id, "setProgressTintList", done)
        tint(id, "setProgressBackgroundTintList", rest)
    }

    /** Colours with a meaning, the same in every theme, as light or dark as the widget is. */
    fun badge(
        id: Int,
        ground: WidgetColor,
        icon: WidgetColor,
    ) {
        views.setColorStateList(id, "setBackgroundTintList", ground.on(look.shade))
        views.setColorStateList(id, "setImageTintList", icon.on(look.shade))
    }

    private fun tint(
        id: Int,
        method: String,
        tone: WidgetTone,
    ) {
        if (colors == null) {
            // As `seeThroughWallpaper` in WidgetPalette, which has the reason for this one only.
            val faint = look.transparency > 0 && tone == WidgetTone.SECONDARY_TEXT
            val shown = if (faint) WidgetTone.TEXT else tone
            views.setColorStateList(id, method, shown.wallpaper.on(look.shade))
        } else {
            views.setColorStateList(id, method, tone.of(colors.light).tint(), tone.of(colors.dark).tint())
        }
    }

    private fun Color.tint() = ColorStateList.valueOf(toArgb())
}

/** `widget_background`, [transparency] percent see-through, to the nearest ten. */
@DrawableRes
private fun panelOf(transparency: Int): Int = PANELS[((transparency + STEP / 2) / STEP).coerceIn(0, PANELS.lastIndex)]

private const val STEP = 10

private val PANELS =
    listOf(
        R.drawable.widget_background,
        R.drawable.widget_background_10,
        R.drawable.widget_background_20,
        R.drawable.widget_background_30,
    )

/**
 * How [widget] looks, for the key of a preview the launcher keeps: another one tells that it is out of date. The same
 * in every process, as the key is stored.
 */
internal fun lookKey(widget: HomeWidget): String =
    "${WidgetLooks.of(widget).hashCode()} ${WidgetLooks.colors(widget).hashCode()} ${WidgetLooks.western(widget)}"
