package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.sheetDragHandle
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.string
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.study_close
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Keep the practice controls uncluttered and the exit visible even when the sheet scrolls.
 *
 * @param toBottomEdge the content scrolls down to the window's edge and ends with [practiceSheetFoot] inside its
 *   scroll, instead of the sheet keeping that room below it ([ModalSheet]).
 */
@Composable
internal fun PracticeSheet(
    title: StringResource,
    close: () -> Unit,
    toBottomEdge: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val place = practiceSheetPlace()
    val colors = AyWaBayanThemeTokens.colors
    // On the white and the black background Material's sheet has the colour of the cards it holds.
    val ground = if (colors.edgeStroke == null) BottomSheetDefaults.ContainerColor else colors.groupedBackground
    ModalSheet(
        onDismiss = close,
        modifier = place.modifier,
        maxWidth = place.maxWidth,
        dragHandle = sheetDragHandle,
        toBottomEdge = toBottomEdge,
        containerColor = ground,
    ) {
        // Without the drag handle on a phone on its side, the title keeps a little room from the sheet's top edge.
        val top = if (LocalWindowShape.current.sideways) 12.dp else 0.dp
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = top, bottom = if (toBottomEdge) 0.dp else FootRoom),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(title),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                TextButton(onClick = close) { Text(stringResource(Res.string.study_close)) }
            }
            content()
        }
    }
}

/** The room below the last thing in the scroll of a [PracticeSheet] that reaches the window's bottom edge. */
@Composable
internal fun practiceSheetFoot(): PaddingValues =
    PaddingValues(bottom = FootRoom + WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding())

private val FootRoom = 20.dp

/** A sheet's width and the shift that moves it from the middle of the window to the middle of its pane. */
internal class SheetPlace(
    val modifier: Modifier,
    val maxWidth: Dp,
)

/**
 * Where the memorization's sheets open: over the panel on two panes ([PracticeLayout.Panes]), as wide as it, so that
 * a sheet neither crosses the fold nor covers the page; elsewhere as every bottom sheet does, centred at the foot of
 * the window. Every sheet of the mode opens from its controls, so the window's shape is enough to know. The compact
 * panel of a phone on its side is too narrow for a sheet's two columns: its sheets open as everywhere else.
 */
@Composable
internal fun practiceSheetPlace(): SheetPlace {
    val shape = LocalWindowShape.current
    val panes =
        (practiceLayout(shape) as? PracticeLayout.Panes)?.takeIf { !it.compact }
            ?: return SheetPlace(Modifier, BottomSheetDefaults.SheetMaxWidth)
    val pane = panes.panel(railEdges().left)
    val window = shape.size.width
    // A bottom sheet is centred in the window; the shift counts from the left edge, whatever the layout direction.
    val shift = (pane.start + pane.endInclusive) / 2 - window / 2
    return SheetPlace(Modifier.absoluteOffset(x = shift), pane.endInclusive - pane.start)
}

/** [MENU] is the tools sheet itself, which opens the others. */
internal enum class PracticeTool { MENU, REVIEW, LISTEN, REPORTS }

/** What the tools sheet opens outside [PracticeTool]: sheets and dialogs of the reader, the settings, the exit. */
internal class ToolActions(
    val marks: () -> Unit,
    val reciteRange: () -> Unit,
    /** «حفظي», with the portion of today. */
    val hifz: () -> Unit,
    val settings: () -> Unit,
    val exit: () -> Unit,
)

@Composable
internal fun PracticeTools(
    practice: Memorization,
    tool: PracticeTool,
    select: (PracticeTool?) -> Unit,
    engine: Reciter,
    actions: ToolActions,
    besidePanel: Boolean = false,
    lesson: Passage? = null,
) {
    val close = { select(null) }
    val recite: (Passage) -> Unit = { practice.recitation.recite(engine, it, follow = true) }
    when (tool) {
        PracticeTool.MENU -> {
            ToolsSheet(practice, close, select, actions, besidePanel)
        }

        PracticeTool.REVIEW -> {
            Drill(practice, close, recite)
        }

        PracticeTool.REPORTS -> {
            SavedReports(practice, close)
        }

        PracticeTool.LISTEN -> {
            ListenSheet(practice, lesson, close) {
                close()
                recite(it)
            }
        }
    }
}
