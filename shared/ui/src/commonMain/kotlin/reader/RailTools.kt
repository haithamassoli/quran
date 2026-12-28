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
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_history
import com.haithamassoli.aywabayan.ui.resources.wird_title
import com.haithamassoli.aywabayan.ui.wird.WirdChip
import com.haithamassoli.aywabayan.ui.wird.WirdDoor

/** The tools of the rails [chrome] shows. Rails that hide take the open tools with them: they come back closed. */
@Composable
internal fun rememberRailTools(
    chrome: ReaderChrome,
    visible: Boolean,
    actions: ReaderActions,
): RailTools {
    val shape = LocalWindowShape.current
    val folded = chrome == ReaderChrome.COVER_RAILS || shape.sideways || tooLowToStack(shape)
    val open = remember(folded) { mutableStateOf(false) }
    LaunchedEffect(visible) { if (!visible) open.value = false }
    // Folded rails belong to low windows, whose mode menu leaves «وردي» out too: it joins what ⋯ opens.
    val wird = actions.wird.takeIf { folded }?.let { BarTool(Res.drawable.ic_history, Res.string.wird_title, it.open) }
    val items = listOfNotNull(wird) + barTools(actions)
    return RailTools(items, actions.wird.takeUnless { folded }, folded, open, LocalLayoutDirection.current)
}

/**
 * The tools of the rails: a button each, or with [folded] one button, ⋯, that opens them all beside it.
 *
 * @param items the automatic scroll and following the voice, where the mode offers them, and the display.
 */
internal class RailTools(
    private val items: List<BarTool>,
    private val wird: WirdDoor?,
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
            ToolsButton(items, open) { open = !open }
        } else {
            wird?.let { WirdChip(it) }
            items.forEach { ToolbarButton(it.icon, it.label, it.onClick) }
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
