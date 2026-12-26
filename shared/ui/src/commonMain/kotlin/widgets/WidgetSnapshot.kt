package com.haithamassoli.aywabayan.ui.widgets

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.haithamassoli.aywabayan.ui.settings.WidgetColors
import com.haithamassoli.aywabayan.ui.settings.WidgetPalette
import kotlinx.serialization.Serializable

/** What [WidgetLooks.snapshot] writes. `WidgetLooks.swift` reads it: a name changed here changes there. */
@Serializable
internal data class WidgetSnapshot(
    val themes: Map<String, Theme>,
    val widgets: Map<String, Widget>,
) {
    @Serializable
    data class Theme(
        val light: Map<String, Int>,
        val dark: Map<String, Int>,
    )

    @Serializable
    data class Widget(
        val theme: String,
        val appearance: String,
        val western: Boolean,
    )
}

internal fun WidgetColors.toSnapshot() = WidgetSnapshot.Theme(light.toRgb(), dark.toRgb())

private fun WidgetPalette.toRgb(): Map<String, Int> =
    mapOf(
        "panel" to panel,
        "tile" to tile,
        "text" to text,
        "secondaryText" to secondaryText,
        "accent" to accent,
        "onAccent" to onAccent,
        "track" to track,
        "primary" to primary,
        "onPrimary" to onPrimary,
        "secondary" to secondary,
        "onSecondary" to onSecondary,
        "tertiary" to tertiary,
        "onTertiary" to onTertiary,
    ).mapValues { (_, color) -> color.rgb }

private val Color.rgb: Int get() = toArgb() and 0xFFFFFF
