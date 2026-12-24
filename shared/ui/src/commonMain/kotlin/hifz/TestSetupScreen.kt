package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.hifz.HifzMarking
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzRequest
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.mushaf
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.SectionTitle
import com.haithamassoli.aywabayan.ui.reader.decimalLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_juz
import com.haithamassoli.aywabayan.ui.resources.hifz_juz_exam
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_complete
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_continue
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_first
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_join
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_order
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_place
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_previous
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_surahs
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_count
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_kinds
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_lines
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_opening
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_prompt
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_start
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_which
import com.haithamassoli.aywabayan.ui.resources.ic_check
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** What a juz test, an exam or a practice asks before it starts. */
@Composable
internal fun TestSetupScreen(
    kind: HifzTestKind,
    onBack: () -> Unit,
    start: (HifzTestSpec) -> Unit,
    viewModel: HifzViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    when {
        now == null -> HifzScaffold(stringResource(kind.title), onBack) {}
        kind == HifzTestKind.JUZ -> JuzSetup(now, onBack, start)
        else -> RangeSetup(kind, now, onBack, start)
    }
}

/** One tap: only the ajza' the reader knows something of are there. */
@Composable
private fun JuzSetup(
    now: HifzNow,
    onBack: () -> Unit,
    start: (HifzTestSpec) -> Unit,
) {
    HifzScaffold(stringResource(Res.string.hifz_juz_exam), onBack) {
        SectionTitle(Res.string.hifz_setup_which)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GridGap),
            verticalArrangement = Arrangement.spacedBy(GridGap),
        ) {
            for (juz in 1..MushafUnits.JUZS) {
                if (now.view.juzs[juz - 1].known == 0) continue
                val name = stringResource(Res.string.hifz_juz, juz.toArabicIndicDigits())
                Surface(
                    onClick = { start(juzTestOf(juz)) },
                    shape = RoundedCornerShape(18.dp),
                    color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
                    contentColor = AyWaBayanThemeTokens.colors.text,
                    modifier = Modifier.size(60.dp).semantics { contentDescription = name },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            juz.toArabicIndicDigits(),
                            Modifier.clearAndSetSemantics {},
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeSetup(
    kind: HifzTestKind,
    now: HifzNow,
    onBack: () -> Unit,
    start: (HifzTestSpec) -> Unit,
) {
    val exam = kind == HifzTestKind.EXAM
    val pages = remember(now) { now.record.units.map { it.mushaf.page } }
    val goal = now.record.plan.goal
    var first by rememberSaveable { mutableStateOf(goal?.firstPage ?: pages.firstOrNull() ?: 1) }
    var last by rememberSaveable { mutableStateOf(goal?.lastPage ?: pages.lastOrNull() ?: Mushaf.PAGE_COUNT) }
    var count by rememberSaveable { mutableStateOf(if (exam) EXAM_COUNT else PRACTICE_COUNT) }
    var lines by rememberSaveable { mutableStateOf(if (exam) EXAM_LINES else PRACTICE_LINES) }
    var prompt by rememberSaveable { mutableStateOf(HifzMarking().prompt) }
    var opening by rememberSaveable { mutableStateOf(HifzMarking().opening) }
    var kinds by rememberSaveable {
        mutableStateOf(
            listOf(HifzQuestionKind.JOIN, HifzQuestionKind.SIMILAR, HifzQuestionKind.ORDER).joinToString(","),
        )
    }
    val chosen = kinds.split(',').mapNotNull { name -> HifzQuestionKind.entries.firstOrNull { it.name == name } }
    HifzScaffold(
        stringResource(kind.title),
        onBack,
        foot = {
            PrimaryButton(
                stringResource(Res.string.hifz_setup_start),
                enabled = exam || chosen.isNotEmpty(),
                onClick = {
                    val asked = if (exam) listOf(HifzQuestionKind.CONTINUE) else chosen
                    val request = HifzRequest(first, last, asked, count, lines, leaning = !exam)
                    start(HifzTestSpec(kind, request, HifzMarking(prompt, opening).takeIf { exam }))
                },
            )
        },
    ) {
        if (!exam) {
            KindChips(chosen) { kinds = it.joinToString(",") { kind -> kind.name } }
        }
        HifzGroup {
            PageRows(first, last) { from, to ->
                first = from
                last = to
            }
            NumberRow(stringResource(Res.string.hifz_setup_count), count, MOST_QUESTIONS, ListItemDefaults.shapes()) {
                count = it
            }
            NumberRow(stringResource(Res.string.hifz_setup_lines), lines, MOST_LINES, ListItemDefaults.shapes()) {
                lines = it
            }
            if (exam) {
                MarkRow(Res.string.hifz_setup_prompt, PromptMarks, prompt) { prompt = it }
                MarkRow(Res.string.hifz_setup_opening, OpeningMarks, opening) { opening = it }
            }
        }
    }
}

@Composable
private fun ColumnScope.KindChips(
    chosen: List<HifzQuestionKind>,
    change: (List<HifzQuestionKind>) -> Unit,
) {
    SectionTitle(Res.string.hifz_setup_kinds)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (kind in HifzQuestionKind.entries) {
            val on = kind in chosen
            FilterChip(
                selected = on,
                onClick = { change(if (on) chosen - kind else chosen + kind) },
                label = { Text(stringResource(kind.title)) },
                leadingIcon = if (on) CheckMark else null,
                shapes = FilterChipDefaults.shapes(),
            )
        }
    }
}

/** Marks are kept in hundredths, so that a quarter of one stays exact. */
@Composable
private fun MarkRow(
    title: StringResource,
    values: List<Int>,
    value: Int,
    change: (Int) -> Unit,
) {
    SettingsChoicesRow(
        stringResource(title),
        values.map { decimalLabel(it / HUNDREDTHS) },
        values.indexOf(value),
        { change(values[it]) },
        ListItemDefaults.shapes(),
    )
}

internal val HifzQuestionKind.title: StringResource
    get() =
        when (this) {
            HifzQuestionKind.CONTINUE -> Res.string.hifz_kind_continue
            HifzQuestionKind.COMPLETE -> Res.string.hifz_kind_complete
            HifzQuestionKind.PREVIOUS -> Res.string.hifz_kind_previous
            HifzQuestionKind.FIRST -> Res.string.hifz_kind_first
            HifzQuestionKind.JOIN -> Res.string.hifz_kind_join
            HifzQuestionKind.SURAHS -> Res.string.hifz_kind_surahs
            HifzQuestionKind.ORDER -> Res.string.hifz_kind_order
            HifzQuestionKind.PLACE -> Res.string.hifz_kind_place
            HifzQuestionKind.SIMILAR -> Res.string.hifz_kind_similar
        }

private const val EXAM_COUNT = 5
private const val EXAM_LINES = 15
private const val PRACTICE_COUNT = 8
private const val PRACTICE_LINES = 3
private const val MOST_QUESTIONS = 50
private const val MOST_LINES = 30
private const val HUNDREDTHS = 100.0
private val PromptMarks = listOf(25, 50, 100)
private val OpeningMarks = listOf(50, 100, 200)

/** On a chosen chip: colour alone would not say which are chosen. */
private val CheckMark: @Composable () -> Unit = {
    Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(18.dp))
}
