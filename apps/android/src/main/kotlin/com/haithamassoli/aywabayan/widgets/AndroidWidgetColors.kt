package com.haithamassoli.aywabayan.widgets

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.ColorRes
import androidx.compose.ui.graphics.Color
import androidx.core.content.res.ResourcesCompat
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.settings.WidgetColorHost
import com.haithamassoli.aywabayan.ui.settings.WidgetPalette

/**
 * The colour resources the widgets' layouts name, for the pictures of the widgets in the app: from Android 12 on they
 * are the wallpaper's.
 */
internal class AndroidWidgetColors(
    private val context: Context,
) : WidgetColorHost {
    override fun palette(dark: Boolean): WidgetPalette {
        val night = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        val configuration = Configuration(context.resources.configuration)
        configuration.uiMode = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or night
        val themed = context.createConfigurationContext(configuration)

        fun color(
            @ColorRes id: Int,
        ) = Color(themed.getColor(id))
        return WidgetPalette(
            panel = color(R.color.widget_background),
            tile = color(R.color.widget_tile),
            text = color(R.color.widget_foreground),
            secondaryText = color(R.color.widget_secondary),
            accent = color(R.color.widget_accent),
            onAccent = color(R.color.widget_on_accent),
            track = color(R.color.widget_track),
            primary = color(R.color.widget_primary_container),
            onPrimary = color(R.color.widget_on_primary_container),
            secondary = color(R.color.widget_secondary_container),
            onSecondary = color(R.color.widget_on_secondary_container),
            tertiary = color(R.color.widget_tertiary_container),
            onTertiary = color(R.color.widget_on_tertiary_container),
            decorAlpha = ResourcesCompat.getFloat(themed.resources, R.dimen.widget_decor_alpha),
        )
    }
}
