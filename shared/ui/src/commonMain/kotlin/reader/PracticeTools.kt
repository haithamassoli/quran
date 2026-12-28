package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetPlace
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.sheetIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Keep the practice controls uncluttered and their title visible even when the sheet scrolls.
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
    ModalSheet(
        onDismiss = close,
        modifier = place.modifier,
        maxWidth = place.maxWidth,
        toBottomEdge = toBottomEdge,
        // Material's sheet has, or nearly has, the colour of the cards it holds on the white and the dark backgrounds.
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = if (toBottomEdge) 0.dp else FootRoom),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetTitle(stringResource(title))
            content()
        }
    }
}

/** The room below the last thing in the scroll of a [PracticeSheet] that reaches the window's bottom edge. */
@Composable
internal fun practiceSheetFoot(): PaddingValues =
    PaddingValues(bottom = FootRoom + WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding())

private val FootRoom = 20.dp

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
            ?: return SheetPlace()
    return sheetIn(panes.panel(railEdges().left), shape.size.width)
}

/** [MENU] is the tools sheet itself, which opens the others. */
internal enum class PracticeTool { MENU, REVIEW, LISTEN, REPORTS }
