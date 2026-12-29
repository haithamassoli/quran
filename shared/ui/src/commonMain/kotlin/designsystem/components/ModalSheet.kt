package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.MutableWindowInsets
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.toSize
import com.haithamassoli.aywabayan.ui.designsystem.SheetNotices
import com.haithamassoli.aywabayan.ui.designsystem.SystemBack
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens

/**
 * Every modal sheet of the app: Material's, hidden or fully expanded (the sheets are short enough that a half-open
 * state would only add a step), and one that follows a finger wherever it takes hold of it. Use it instead of
 * [ModalBottomSheet], which a drag by the scrolling body does not close on iOS, for two reasons:
 *
 * - **The sheet's height must not change while it is dragged.** Material's sheet reaches the top of the window and
 *   pads its content by what is left of the status bar over it, so a sheet about as tall as the window gets shorter
 *   on its way down. A new height places the sheet's anchors anew, and Material then snaps the sheet back to the
 *   open one, unless a drag holds it; a drag that comes from the scrolling body does not. The sheet shook under the
 *   finger and stayed. This one ends below the status bar instead, and keeps its height.
 * - **The sheet must learn how fast the finger left the body** ([BodyFlingToSheet]).
 *
 * @param onBack the page before, while the sheet shows one of its inner pages: the system's back then goes there
 *   instead of closing the sheet, as the arrow in the sheet does.
 * @param toBottomEdge the content reaches the bottom edge of the window, behind the navigation bar, and keeps clear
 *   of the bar by itself, inside its scroll: what does not fit then shows that it goes on.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModalSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: (@Composable () -> Unit)? = { SheetDragHandle() },
    onBack: (() -> Unit)? = null,
    toBottomEdge: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val bodyFling = remember { BodyFlingToSheet() }
    // All that Material would pad the content by at the top: the status bar, a camera cutout, a caption bar.
    val aboveSheet = remember { MutableWindowInsets() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier.windowInsetsPadding(aboveSheet),
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        sheetMaxWidth = maxWidth,
        containerColor = containerColor,
        contentColor = contentColor,
        scrimColor = scrimColor,
        dragHandle = dragHandle,
        contentWindowInsets = {
            // Read here because this runs in the sheet's own window: on Android the reader hides the system bars of
            // the window behind it, whose insets are others.
            val insets = BottomSheetDefaults.modalWindowInsets
            SideEffect { aboveSheet.insets = insets.only(WindowInsetsSides.Top) }
            if (toBottomEdge) WindowInsets() else insets.only(WindowInsetsSides.Bottom)
        },
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = onBack == null),
    ) {
        SystemBack(onBack)
        // Between the scrolling bodies and the sheet's own nested scroll handling, so it sees their flings first.
        Box(Modifier.sheetEdge(containerColor).nestedScroll(bodyFling)) {
            Column(content = content)
            SheetNotices()
        }
    }
}

/**
 * Traces the sheet where it is as black as the page it covers. A border on the sheet itself would stay in place while
 * the sheet slides: Material moves what it draws under the caller's modifier. The content moves with the sheet, but
 * begins below the handle, so the line is drawn from the sheet's own corner, above the content's.
 */
@Composable
private fun Modifier.sheetEdge(container: Color): Modifier {
    val colors = AyWaBayanThemeTokens.colors
    val stroke = colors.edgeStroke?.takeIf { container == colors.quranBackground } ?: return this
    val shape = BottomSheetDefaults.ExpandedShape
    var sheet by remember { mutableStateOf(Rect.Zero) }
    return onPlaced { content ->
        val parent = content.parentLayoutCoordinates ?: return@onPlaced
        sheet = Rect(-content.positionInParent(), parent.size.toSize())
    }.drawWithContent {
        drawContent()
        val width = stroke.width.toPx()
        // Longer than the sheet, which clips it: the line has no end above the bottom edge of the window.
        val outline = shape.createOutline(Size(sheet.width - width, sheet.height * 2), layoutDirection, this)
        translate(sheet.left + width / 2, sheet.top + width / 2) {
            drawOutline(outline, stroke.brush, style = Stroke(width))
        }
    }
}

/**
 * Gives the sheet the release velocity of a drag that pulled it down by its scrolling body.
 *
 * Once a body is scrolled to its top, the rest of a downward drag moves the sheet, and on release the body flings
 * first and hands the sheet what it did not use. On iOS a scroll container swallows a fling slower than 500 px/s
 * without moving, as UIScrollView does, so the sheet would settle as if the finger had stopped: it would close only
 * when pulled past half its height, where the same drag by the header, let go while moving, closes it after 56 dp.
 * When the drag moved the sheet and the body kept the whole fling, this passes it on. Android's scroll containers
 * hand back what they cannot scroll, so nothing changes there.
 */
private class BodyFlingToSheet : NestedScrollConnection {
    private var movedSheet = false

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        // What the body leaves of a drag goes to the sheet.
        if (source == NestedScrollSource.UserInput && available.y != 0f) movedSheet = true
        return Offset.Zero
    }

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity {
        val swallowed = movedSheet && available.y == 0f
        movedSheet = false
        // The sheet, the next parent, receives what is available minus what this returns.
        return if (swallowed) Velocity(0f, -consumed.y) else Velocity.Zero
    }
}
