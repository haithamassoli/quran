package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.wird.WirdChip

/** The tools of the rails [chrome] shows. Rails that hide take the open tools with them: they come back closed. */
@Composable
internal fun rememberRailTools(
    chrome: ReaderChrome,
    visible: Boolean,
    actions: ReaderActions,
): RailTools {
    val shape = LocalWindowShape.current
    val folded = chrome == ReaderChrome.COVER_RAILS || foldsTools(shape)
    val open = remember(folded) { mutableStateOf(false) }
    LaunchedEffect(visible) { if (!visible) open.value = false }
    return RailTools(barTools(actions), folded, open, LocalLayoutDirection.current)
}

/**
 * The tools of the rails: a button each, or with [folded] one button, ⋯, that opens them all beside it.
 */
internal class RailTools(
    private val items: List<BarTool>,
    private val folded: Boolean,
    opened: MutableState<Boolean>,
    private val direction: LayoutDirection,
) {
    var open by opened
        private set

    fun close() {
        open = false
    }

    /**
     * [action] of a button beside the tools, closing them first: what it opens would otherwise come over
     * a menu left open, and find it there on the way back.
     */
    fun closingBefore(action: () -> Unit): () -> Unit =
        {
            close()
            action()
        }

    @Composable
    fun Buttons() {
        if (folded) {
            ToolsButton(open) { open = !open }
        } else {
            items.forEach { tool ->
                val ring = tool.ring?.takeIf { it.stand.value != null }
                if (ring != null) WirdChip(ring) else ToolbarButton(tool.icon, tool.label, tool.onClick)
            }
        }
    }

    /**
     * What ⋯ opens, placed beside it by [modifier]: at its left with [fromRight], else at its right. It is measured in
     * the app's direction, so the modifier names the sides of the screen.
     */
    @Composable
    fun Menu(
        fromRight: Boolean,
        modifier: Modifier = Modifier,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            ToolsMenu(open, items, ::close, modifier, fromRight)
        }
    }
}

/**
 * A window whose left rail is too low for a button for each tool over a slider a finger can aim along: a phone on its
 * side, a low window on a tablet. The tools wait behind ⋯ there.
 */
internal fun foldsTools(shape: WindowShape): Boolean = shape.size.height < OpenToolsHeight || tooLowToStack(shape)

/** A rail with a button for each of them, in all the height between the system bars. */
private val OpenToolsHeight = 540.dp
