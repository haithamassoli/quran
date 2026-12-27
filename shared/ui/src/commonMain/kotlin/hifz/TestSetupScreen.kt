package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.decimalLabel
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.SectionTitle
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_examiner
import com.haithamassoli.aywabayan.ui.resources.hifz_examiner_app
import com.haithamassoli.aywabayan.ui.resources.hifz_examiner_app_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_examiner_person
import com.haithamassoli.aywabayan.ui.resources.hifz_examiner_person_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_complete
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_continue
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_first
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_join
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_order
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_place
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_previous
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_surahs
import com.haithamassoli.aywabayan.ui.resources.hifz_pick_juzs
import com.haithamassoli.aywabayan.ui.resources.hifz_pick_only
import com.haithamassoli.aywabayan.ui.resources.hifz_pick_surahs
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_count
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_from_juz
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_kinds
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_lines
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_marks
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_opening
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_prompt
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_start
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_to_juz
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_which
import com.haithamassoli.aywabayan.ui.resources.ic_check
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** What a test of a juz or a surah, an exam or a practice asks before it starts. */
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
        kind == HifzTestKind.JUZ -> PickScreen(now, onBack, start)
        else -> RangeSetup(kind, now, onBack, start)
    }
}

/** One tap on a juz or a surah starts its test. Only those the reader knows something of are there. */
@Composable
private fun PickScreen(
    now: HifzNow,
    onBack: () -> Unit,
    start: (HifzTestSpec) -> Unit,
) {
    var bySurah by rememberSaveable { mutableStateOf(false) }
    val surahs =
        remember(now.record.units) {
            now.record.units
                .map { it.mushaf.surah }
                .distinct()
        }
    HifzFrame(stringResource(Res.string.hifz_setup_which), onBack) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = HifzWidth).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            ) {
                item {
                    ConnectedChoices(
                        listOf(stringResource(Res.string.hifz_pick_juzs), stringResource(Res.string.hifz_pick_surahs)),
                        if (bySurah) 1 else 0,
                        { bySurah = it == 1 },
                    )
                }
                item {
                    Hint(
                        stringResource(Res.string.hifz_pick_only),
                        Modifier.padding(start = 4.dp, top = 12.dp, end = 4.dp, bottom = 12.dp),
                    )
                }
                if (bySurah) {
                    itemsIndexed(surahs, { _, surah -> surah }) { index, surah ->
                        HifzRow(
                            surahName(surah),
                            null,
                            onClick = { start(surahTestOf(surah)) },
                            Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
                            joinedShape(index, surahs.size),
                        )
                    }
                } else {
                    item { JuzGrid(now) { start(juzTestOf(it)) } }
                }
            }
        }
    }
}

@Composable
private fun JuzGrid(
    now: HifzNow,
    pick: (Int) -> Unit,
) {
    val known = (1..MushafUnits.JUZS).filter { now.view.juzs[it - 1].known > 0 }
    BoxWithConstraints {
        // As many as fit at a size a thumb finds, and each as wide as its share of the row.
        val columns = ((maxWidth + GridGap) / (JuzCell + GridGap)).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(GridGap)) {
            for (row in known.chunked(columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(GridGap)) {
                    for (juz in row) JuzButton(juz, { pick(juz) }, Modifier.weight(1f))
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun JuzButton(
    juz: Int,
    pick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = juzName(juz)
    Surface(
        onClick = pick,
        shape = RoundedCornerShape(20.dp),
        color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
        contentColor = AyWaBayanThemeTokens.colors.text,
        modifier = modifier.height(JuzCell).semantics { contentDescription = name },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                juz.toArabicIndicDigits(),
                Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.titleLarge,
            )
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
    // By pages: a goal can begin and end within a juz, and keeps doing so until the reader picks another.
    var first by rememberSaveable { mutableStateOf(goal?.firstPage ?: pages.firstOrNull() ?: 1) }
    var last by rememberSaveable { mutableStateOf(goal?.lastPage ?: pages.lastOrNull() ?: Mushaf.PAGE_COUNT) }
    var count by rememberSaveable { mutableStateOf(if (exam) EXAM_COUNT else PRACTICE_COUNT) }
    var lines by rememberSaveable { mutableStateOf(if (exam) EXAM_LINES else PRACTICE_LINES) }
    var prompt by rememberSaveable { mutableStateOf(HifzMarking().prompt) }
    var opening by rememberSaveable { mutableStateOf(HifzMarking().opening) }
    var examiner by rememberSaveable { mutableStateOf(HifzExaminer.APP) }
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
                large = true,
                onClick = {
                    val asked = if (exam) listOf(HifzQuestionKind.CONTINUE) else chosen
                    val request = HifzRequest(first, last, asked, count, lines, leaning = !exam)
                    val spec = HifzTestSpec(kind, request)
                    start(if (exam) spec.copy(marking = HifzMarking(prompt, opening), examiner = examiner) else spec)
                },
            )
        },
    ) {
        if (exam) {
            ExaminerChoice(examiner) { examiner = it }
        } else {
            KindChips(chosen) { kinds = it.joinToString(",") { kind -> kind.name } }
        }
        HifzGroup {
            JuzRows(first, last) { from, to ->
                first = from
                last = to
            }
            NumberRow(stringResource(Res.string.hifz_setup_count), count, MOST_QUESTIONS) { count = it }
            if (exam || HifzQuestionKind.CONTINUE in chosen) {
                NumberRow(
                    stringResource(Res.string.hifz_setup_lines),
                    lines,
                    MOST_LINES,
                    { counted(it, LineForms) },
                ) { lines = it }
            }
        }
        if (exam) MarkRows(prompt, { prompt = it }, opening) { opening = it }
    }
}

/** The app stops the reader as an examiner does, or someone holds the phone and counts. */
@Composable
private fun ColumnScope.ExaminerChoice(
    examiner: HifzExaminer,
    choose: (HifzExaminer) -> Unit,
) {
    SectionTitle(Res.string.hifz_examiner)
    ConnectedChoices(
        listOf(stringResource(Res.string.hifz_examiner_app), stringResource(Res.string.hifz_examiner_person)),
        examiner.ordinal,
        { choose(HifzExaminer.entries[it]) },
    )
    Quiet(
        stringResource(
            when (examiner) {
                HifzExaminer.APP -> Res.string.hifz_examiner_app_hint
                HifzExaminer.PERSON -> Res.string.hifz_examiner_person_hint
            },
        ),
    )
}

/** Two ajza' in order, the way readers name what they memorized: moving one past the other takes it along. */
@Composable
private fun JuzRows(
    first: Int,
    last: Int,
    change: (Int, Int) -> Unit,
) {
    val from = juzOfPage(first)
    val to = juzOfPage(last)
    NumberRow(stringResource(Res.string.hifz_setup_from_juz), from, MushafUnits.JUZS) { juz ->
        change(MushafUnits.pagesOfJuz(juz).first, if (juz > to) MushafUnits.pagesOfJuz(juz).last else last)
    }
    NumberRow(stringResource(Res.string.hifz_setup_to_juz), to, MushafUnits.JUZS) { juz ->
        change(if (juz < from) MushafUnits.pagesOfJuz(juz).first else first, MushafUnits.pagesOfJuz(juz).last)
    }
}

private fun juzOfPage(page: Int): Int = (1..MushafUnits.JUZS).first { page in MushafUnits.pagesOfJuz(it) }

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

/** What an exam takes off. */
@Composable
private fun ColumnScope.MarkRows(
    prompt: Int,
    changePrompt: (Int) -> Unit,
    opening: Int,
    changeOpening: (Int) -> Unit,
) {
    SectionTitle(Res.string.hifz_setup_marks)
    HifzGroup {
        MarkRow(Res.string.hifz_setup_prompt, PromptMarks, prompt, changePrompt)
        MarkRow(Res.string.hifz_setup_opening, OpeningMarks, opening, changeOpening)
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
private val JuzCell = 64.dp
