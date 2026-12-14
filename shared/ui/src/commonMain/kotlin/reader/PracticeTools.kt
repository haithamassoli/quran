package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.CardRow
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.daily_title
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark_outline
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_history
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.listen_title
import com.haithamassoli.aywabayan.ui.resources.study_close
import com.haithamassoli.aywabayan.ui.resources.tools_quiz
import com.haithamassoli.aywabayan.ui.resources.tools_reports
import com.haithamassoli.aywabayan.ui.resources.tools_review
import com.haithamassoli.aywabayan.ui.resources.tools_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Keep the practice bar uncluttered and the exit visible even when the sheet scrolls. */
@Composable
internal fun PracticeSheet(
    title: StringResource,
    close: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(title),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                TextButton(onClick = close) { Text(stringResource(Res.string.study_close)) }
            }
            content()
        }
    }
}

internal enum class PracticeTool { MENU, REVIEW, LISTEN, QUIZ, DAILY, REPORTS }

@Composable
internal fun PracticeTools(
    practice: Memorization,
    tool: PracticeTool,
    select: (PracticeTool?) -> Unit,
    navigate: (Int) -> Unit,
    engine: Reciter,
) {
    val close = { select(null) }
    val recite: (Passage) -> Unit = { passage ->
        practice.recitation.choose()
        practice.recitation.start(engine, passage, follow = true)
    }
    when (tool) {
        PracticeTool.MENU -> {
            ToolMenu(close, select)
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

@Composable
private fun ToolMenu(
    close: () -> Unit,
    select: (PracticeTool) -> Unit,
) {
    PracticeSheet(Res.string.tools_title, close) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            val rows =
                listOf(
                    Triple(Res.drawable.ic_bookmark_outline, Res.string.tools_review, PracticeTool.REVIEW),
                    Triple(Res.drawable.ic_study_play, Res.string.listen_title, PracticeTool.LISTEN),
                    Triple(Res.drawable.ic_check, Res.string.tools_quiz, PracticeTool.QUIZ),
                    Triple(Res.drawable.ic_menu_book, Res.string.daily_title, PracticeTool.DAILY),
                    Triple(Res.drawable.ic_history, Res.string.tools_reports, PracticeTool.REPORTS),
                )
            rows.forEach { (icon, label, target) ->
                CardRow(painterResource(icon), stringResource(label), { select(target) })
            }
        }
    }
}
