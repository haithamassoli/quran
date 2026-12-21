package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.morphingShapes
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import org.jetbrains.compose.resources.painterResource

/** Two lines of text fit at every text size. */
@Composable
internal fun sessionBarHeight(): Dp {
    val type = MaterialTheme.typography
    return maxOf(BarHeight, lineOf(type.labelLargeEmphasized) + lineOf(type.labelMedium) + 8.dp)
}

/** Android enlarges small text more than large text, and a line grows with its own text. */
@Composable
private fun lineOf(style: TextStyle): Dp =
    with(LocalDensity.current) { style.fontSize.toDp() } * (style.lineHeight.value / style.fontSize.value)

/** One row for something that runs over the page: its end at the right, its play button at the left. */
@Composable
internal fun SessionBar(
    close: () -> Unit,
    closeLabel: String,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(sessionBarHeight()).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = close, shapes = IconButtonDefaults.shapes()) {
            Icon(painterResource(Res.drawable.ic_study_close), closeLabel, tint = AyWaBayanThemeTokens.colors.tint)
        }
        content()
    }
}

@Composable
internal fun SessionPlayButton(
    playing: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val size = IconButtonDefaults.smallContainerSize(IconButtonDefaults.IconButtonWidthOption.Wide)
    val presses = remember { MutableInteractionSource() }
    FilledIconButton(
        onClick = onClick,
        // Wider than the buttons beside it, and squarer while it plays: the state shows without reading the icon.
        modifier = modifier.size(size),
        enabled = enabled,
        shapes = morphingShapes(playing, size.height, presses),
        interactionSource = presses,
    ) {
        Icon(painterResource(if (playing) Res.drawable.ic_pause else Res.drawable.ic_study_play), label)
        if (loading) {
            CircularProgressIndicator(
                Modifier.size(36.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
            )
        }
    }
}
