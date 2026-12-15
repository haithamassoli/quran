package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_blue
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_green
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_orange
import com.haithamassoli.aywabayan.ui.resources.practice_color_blue
import com.haithamassoli.aywabayan.ui.resources.practice_color_gray
import com.haithamassoli.aywabayan.ui.resources.practice_color_green
import com.haithamassoli.aywabayan.ui.resources.practice_color_orange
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

/** The colour's name alone, «برتقالي», beside its swatch. */
internal val MarkColor.shortLabel: StringResource
    get() =
        when (this) {
            MarkColor.ORANGE -> Res.string.practice_color_orange
            MarkColor.BLUE -> Res.string.practice_color_blue
            MarkColor.GREEN -> Res.string.practice_color_green
            MarkColor.GRAY -> Res.string.practice_color_gray
        }

@Composable
internal fun MarkDot(
    color: MarkColor,
    modifier: Modifier = Modifier,
) {
    Spacer(modifier.size(12.dp).background(AyWaBayanThemeTokens.colors.markTint(color), CircleShape))
}

/**
 * The selected colour also changes shape, so readers can identify it without relying on hue.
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
            val corner by animateDpAsState(if (chosen) 7.dp else 15.dp, MaterialTheme.motionScheme.fastSpatialSpec())
            val shape = RoundedCornerShape(corner)
            Box(
                Modifier
                    .size(48.dp)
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
                            shape,
                        ).padding(if (chosen) 3.dp else 0.dp)
                        .background(colors.markHighlight(color), shape),
                )
            }
        }
    }
}

/**
 * The swatches with their names, where there is room for them: the selected one is filled with its highlight,
 * outlined and squarer, so it does not rest on hue either. Wraps onto a second line at large text sizes. When
 * choosing the selected swatch again removes the mark, [removeLabel] names that action for screen readers.
 */
@Composable
internal fun LabelledMarkSwatches(
    selected: MarkColor?,
    choose: (MarkColor) -> Unit,
    modifier: Modifier = Modifier,
    removeLabel: String? = null,
) {
    val colors = AyWaBayanThemeTokens.colors
    FlowRow(
        modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MarkColor.entries.forEach { color ->
            val chosen = selected == color
            val corner by animateDpAsState(if (chosen) 6.dp else 10.dp, MaterialTheme.motionScheme.fastSpatialSpec())
            Row(
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(
                        if (chosen) colors.markHighlight(color) else MaterialTheme.colorScheme.surfaceContainerLowest,
                    ).border(
                        if (chosen) 2.dp else 0.dp,
                        if (chosen) colors.markTint(color) else Color.Transparent,
                        CircleShape,
                    ).then(
                        if (chosen && removeLabel != null) {
                            // A radio button that is already on does nothing by convention: say what it does here.
                            Modifier
                                .clickable(onClickLabel = removeLabel, role = Role.RadioButton) { choose(color) }
                                .semantics { this.selected = true }
                        } else {
                            Modifier.selectable(chosen, role = Role.RadioButton) { choose(color) }
                        },
                    ).padding(start = 10.dp, end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.size(20.dp).background(colors.markTint(color), RoundedCornerShape(corner)))
                Text(stringResource(color.shortLabel), color = colors.text, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private const val GRAY_HIGHLIGHT_ALPHA = 0.22f
