package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_blue
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_green
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_orange
import com.haithamassoli.aywabayan.ui.resources.practice_gray
import org.jetbrains.compose.resources.stringResource

internal fun AyahColors.markTint(color: MarkColor) =
    when (color) {
        MarkColor.ORANGE -> bookmarkOrange.icon
        MarkColor.BLUE -> bookmarkBlue.icon
        MarkColor.GREEN -> bookmarkGreen.icon
        MarkColor.GRAY -> secondaryText
    }

@Composable
internal fun MarkDot(color: MarkColor) {
    Spacer(
        Modifier
            .padding(
                horizontal = 4.dp,
            ).size(12.dp)
            .background(AyWaBayanThemeTokens.colors.markTint(color), CircleShape),
    )
}

@Composable
internal fun MarkPalette(
    selected: MarkColor?,
    choose: (MarkColor) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        MarkColor.entries.forEach { color ->
            val label =
                when (color) {
                    MarkColor.ORANGE -> Res.string.bookmark_color_orange
                    MarkColor.BLUE -> Res.string.bookmark_color_blue
                    MarkColor.GREEN -> Res.string.bookmark_color_green
                    MarkColor.GRAY -> Res.string.practice_gray
                }
            Row(
                Modifier
                    .weight(1f)
                    .background(
                        if (selected == color) {
                            AyWaBayanThemeTokens.colors.selection
                        } else {
                            androidx.compose.ui.graphics.Color.Transparent
                        },
                        CircleShape,
                    ).selectable(selected == color, role = Role.RadioButton) { choose(color) }
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarkDot(color)
                Text(stringResource(label))
            }
        }
    }
}
