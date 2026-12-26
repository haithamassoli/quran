package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import org.jetbrains.compose.resources.painterResource

/**
 * One choice among [choices] that are told apart by their looks: a [picture] of each over its [shortTitle], all of them
 * seen and compared at once. Screen readers hear the [title] instead.
 */
@Composable
internal fun <T> ChoiceTiles(
    choices: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    title: @Composable (T) -> String,
    shortTitle: @Composable (T) -> String,
    picture: @Composable (T) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(12.dp)) {
        // Fewer beside each other for a reader who enlarged the text, so that each name keeps its line.
        val columns = (maxWidth / (TileWidth * LocalDensity.current.fontScale)).toInt().coerceIn(2, MOST_COLUMNS)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            choices.chunked(columns).forEach { line ->
                // A name on two lines makes its neighbours as high.
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    line.forEach { choice ->
                        Tile(
                            title(choice),
                            shortTitle(choice),
                            chosen = choice == selected,
                            onClick = { onSelect(choice) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) { picture(choice) }
                    }
                    // The last line keeps the columns of the ones above it.
                    repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** The chosen one has a check too, as colour alone does not reach everyone. */
@Composable
private fun Tile(
    title: String,
    shortTitle: String,
    chosen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit,
) {
    Box(modifier) {
        Surface(
            selected = chosen,
            onClick = onClick,
            modifier = Modifier.fillMaxSize().semantics { role = Role.RadioButton },
            shape = MaterialTheme.shapes.medium,
            color = if (chosen) AyWaBayanThemeTokens.colors.tintHighlight else Color.Transparent,
            border = choiceBorder(chosen),
        ) {
            Column(
                Modifier.padding(8.dp).clearAndSetSemantics { contentDescription = title },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                picture()
                Text(
                    shortTitle,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (chosen) {
            Icon(
                painterResource(Res.drawable.ic_check),
                contentDescription = null,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-6).dp)
                        .size(20.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(3.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
internal fun choiceBorder(chosen: Boolean): BorderStroke {
    val colors = AyWaBayanThemeTokens.colors
    return BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) colors.tint else colors.separator)
}

// The least a tile takes at the usual text size: three beside each other from a width of 360 dp, four on a tablet.
private val TileWidth = 96.dp
private const val MOST_COLUMNS = 4
