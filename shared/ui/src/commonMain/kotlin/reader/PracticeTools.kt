package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.dailyPages
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.DailyPlan
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkDot
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.daily_far
import com.haithamassoli.aywabayan.ui.resources.daily_fresh
import com.haithamassoli.aywabayan.ui.resources.daily_near
import com.haithamassoli.aywabayan.ui.resources.daily_title
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark_outline
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_history
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_similar
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.listen_title
import com.haithamassoli.aywabayan.ui.resources.practice_daily_begin
import com.haithamassoli.aywabayan.ui.resources.practice_daily_begin_hint
import com.haithamassoli.aywabayan.ui.resources.practice_daily_complete
import com.haithamassoli.aywabayan.ui.resources.practice_daily_done
import com.haithamassoli.aywabayan.ui.resources.practice_daily_next
import com.haithamassoli.aywabayan.ui.resources.practice_exit
import com.haithamassoli.aywabayan.ui.resources.practice_hide_page
import com.haithamassoli.aywabayan.ui.resources.practice_marked_words
import com.haithamassoli.aywabayan.ui.resources.practice_marks
import com.haithamassoli.aywabayan.ui.resources.practice_revise
import com.haithamassoli.aywabayan.ui.resources.practice_settings
import com.haithamassoli.aywabayan.ui.resources.practice_show_page
import com.haithamassoli.aywabayan.ui.resources.practice_this_page
import com.haithamassoli.aywabayan.ui.resources.practice_train
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots
import com.haithamassoli.aywabayan.ui.resources.recite_range
import com.haithamassoli.aywabayan.ui.resources.similar_title
import com.haithamassoli.aywabayan.ui.resources.study_close
import com.haithamassoli.aywabayan.ui.resources.tools_quiz
import com.haithamassoli.aywabayan.ui.resources.tools_reports
import com.haithamassoli.aywabayan.ui.resources.tools_review
import com.haithamassoli.aywabayan.ui.resources.tools_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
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
