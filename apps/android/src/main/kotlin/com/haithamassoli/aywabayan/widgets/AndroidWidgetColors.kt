package com.haithamassoli.aywabayan.widgets

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.core.content.res.ResourcesCompat
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.settings.WidgetColorHost
import com.haithamassoli.aywabayan.ui.settings.WidgetPalette
import com.haithamassoli.aywabayan.ui.widgets.WidgetAppearance

/** The wallpaper's colours as the widgets have them ([WidgetTone]), for their pictures in the app. */
internal class AndroidWidgetColors(
    private val context: Context,
) : WidgetColorHost {
    override fun palette(dark: Boolean): WidgetPalette {
        val shade = if (dark) WidgetAppearance.DARK else WidgetAppearance.LIGHT

        fun color(tone: WidgetTone) = Color(context.getColor(tone.wallpaper.on(shade)))
        return WidgetPalette(
            panel = color(WidgetTone.PANEL),
            tile = color(WidgetTone.TILE),
            text = color(WidgetTone.TEXT),
            secondaryText = color(WidgetTone.SECONDARY_TEXT),
            accent = color(WidgetTone.ACCENT),
            onAccent = color(WidgetTone.ON_ACCENT),
            track = color(WidgetTone.TRACK),
            primary = color(WidgetTone.PRIMARY),
            onPrimary = color(WidgetTone.ON_PRIMARY),
            secondary = color(WidgetTone.SECONDARY),
            onSecondary = color(WidgetTone.ON_SECONDARY),
            tertiary = color(WidgetTone.TERTIARY),
            onTertiary = color(WidgetTone.ON_TERTIARY),
            decorAlpha = ResourcesCompat.getFloat(context.resources, R.dimen.widget_decor_alpha),
        )
    }
}
