package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_blue
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_green
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_orange
import com.haithamassoli.aywabayan.ui.resources.practice_gray
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/*
 * The colours of a memorization mark. A mark is drawn like a bookmarked ayah, a soft highlight behind the word, so
 * the three bookmark colours reuse the bookmark swatches; grey is the neutral one for words the reader only wants
 * to find again.
 */

/** The strong colour of a mark: its dot in lists. */
internal fun AyahColors.markTint(color: MarkColor): Color =
    when (color) {
        MarkColor.ORANGE -> bookmarkOrange.icon
        MarkColor.BLUE -> bookmarkBlue.icon
        MarkColor.GREEN -> bookmarkGreen.icon
        MarkColor.GRAY -> secondaryText
    }

/** The highlight behind a marked word on the page, and the fill of its swatch. */
internal fun AyahColors.markHighlight(color: MarkColor): Color =
    when (color) {
        MarkColor.ORANGE -> bookmarkOrange.selection
        MarkColor.BLUE -> bookmarkBlue.selection
        MarkColor.GREEN -> bookmarkGreen.selection
        MarkColor.GRAY -> secondaryText.copy(alpha = GRAY_HIGHLIGHT_ALPHA)
    }

internal val MarkColor.label: StringResource
    get() =
        when (this) {
            MarkColor.ORANGE -> Res.string.bookmark_color_orange
            MarkColor.BLUE -> Res.string.bookmark_color_blue
            MarkColor.GREEN -> Res.string.bookmark_color_green
            MarkColor.GRAY -> Res.string.practice_gray
        }

@Composable
internal fun MarkDot(
    color: MarkColor,
    modifier: Modifier = Modifier,
) {
    Spacer(modifier.size(12.dp).background(AyWaBayanThemeTokens.colors.markTint(color), CircleShape))
}

/**
 * One round swatch per mark colour, the chosen one ringed. Used in the popover next to a word and in the settings,
 * so the reader recognises the same circles in both places.
 */
@Composable
internal fun MarkSwatches(
    selected: MarkColor?,
    choose: (MarkColor) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        MarkColor.entries.forEach { color ->
            val name = stringResource(color.label)
            val chosen = selected == color
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .selectable(chosen, role = Role.RadioButton) { choose(color) }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .border(
                            if (chosen) 2.dp else 1.dp,
                            if (chosen) colors.markTint(color) else colors.separator,
                            CircleShape,
                        ).padding(if (chosen) 3.dp else 0.dp)
                        .background(colors.markHighlight(color), CircleShape),
                )
            }
        }
    }
}

private const val GRAY_HIGHLIGHT_ALPHA = 0.22f
