package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * One of a few actions side by side ([ActionTiles]).
 *
 * @param label the one or two words under the icon.
 * @param description what a tap does, in full: for a screen reader, and for the row that stands for the tile when the
 *   text is large.
 * @param on the action has been taken on this ayah: it is a favorite, it has a note.
 */
internal class ActionTile(
    val icon: DrawableResource,
    val label: String,
    val description: String,
    val on: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * The actions of a sheet as equal tiles in one row, an icon over its name, where a card of rows would take a third of
 * the sheet. With large text the names no longer fit, and the actions are rows of a card again.
 */
@Composable
internal fun ActionTiles(tiles: List<ActionTile>) {
    if (largeText) {
        GroupedCard {
            tiles.forEachIndexed { index, tile ->
                if (index > 0) CardDivider()
                CardRow(icon = painterResource(tile.icon), title = tile.description, onClick = tile.onClick)
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
        for (tile in tiles) Tile(tile, Modifier.weight(1f))
    }
}

@Composable
private fun Tile(
    tile: ActionTile,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Surface(
        onClick = tile.onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = if (tile.on) colors.tintHighlight else colors.secondaryGroupedBackground,
        contentColor = colors.text,
    ) {
        Column(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 4.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(painterResource(tile.icon), tile.description, Modifier.size(24.dp), tint = colors.tint)
            Text(
                tile.label,
                // The icon has said it, in full.
                Modifier.clearAndSetSemantics {},
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

/** Whether the text is too large for names beside each other: three no longer fit on a phone 360 dp wide. */
internal val largeText: Boolean
    @Composable get() = LocalDensity.current.fontScale > MAX_NAMES_FONT_SCALE

private const val MAX_NAMES_FONT_SCALE = 1.35f
