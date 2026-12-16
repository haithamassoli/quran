package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.dailyPages
import com.haithamassoli.aywabayan.data.settings.DailyPlan
import com.haithamassoli.aywabayan.ui.designsystem.sheetWindowInsets
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.study_close
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Keep the practice controls uncluttered and the exit visible even when the sheet scrolls. */
@Composable
internal fun PracticeSheet(
    title: StringResource,
    close: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        contentWindowInsets = { sheetWindowInsets() },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp),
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

/** [MENU] is the tools sheet itself, which opens the others. */
internal enum class PracticeTool { MENU, REVIEW, LISTEN, QUIZ, DAILY, REPORTS }

/** What the tools sheet opens outside [PracticeTool]: sheets and dialogs of the reader, the settings, the exit. */
internal class ToolActions(
    val marks: () -> Unit,
    val reciteRange: () -> Unit,
    val settings: () -> Unit,
    val exit: () -> Unit,
)

@Composable
internal fun PracticeTools(
    practice: Memorization,
    tool: PracticeTool,
    select: (PracticeTool?) -> Unit,
    navigate: (Int) -> Unit,
    engine: Reciter,
    actions: ToolActions,
) {
    val close = { select(null) }
    val recite: (Passage) -> Unit = { passage ->
        practice.recitation.choose()
        practice.recitation.start(engine, passage, follow = true)
    }
    when (tool) {
        PracticeTool.MENU -> {
            ToolsSheet(practice, close, select, actions)
        }

        PracticeTool.REVIEW, PracticeTool.QUIZ -> {
            Drill(practice, tool == PracticeTool.REVIEW, close, recite)
        }

        PracticeTool.REPORTS -> {
            SavedReports(practice, close)
        }

        PracticeTool.LISTEN -> {
            ListenSheet(practice, close) {
                close()
                recite(it)
            }
        }

        PracticeTool.DAILY -> {
            DailySheet(practice, close, {
                close()
                navigate(it)
            }) { select(PracticeTool.REVIEW) }
        }
    }
}

/** Where today's plan stands, as the tools sheet sums it up. */
internal data class DailyProgress(
    val done: Int,
    val total: Int,
    val next: DailyItem?,
)

/** A page of today's plan, with the part of the plan it belongs to. */
internal data class DailyItem(
    val part: DailyPart,
    val page: Int,
)

internal enum class DailyPart { FRESH, NEAR, FAR }

/** The same pages and ticks as the checklist of «ورد اليوم», and the first page of it not ticked yet. */
internal fun DailyPlan.progress(today: Int): DailyProgress {
    val pages = dailyPages(startPage, fresh, near, far, (today - startDay).coerceAtLeast(0))
    val items =
        pages.fresh.map { DailyItem(DailyPart.FRESH, it) } +
            pages.near.map { DailyItem(DailyPart.NEAR, it) } +
            pages.far.map { DailyItem(DailyPart.FAR, it) }
    val checked = completed(today)
    return DailyProgress(
        done = items.count { it.page in checked },
        total = items.size,
        next = items.firstOrNull { it.page !in checked },
    )
}
