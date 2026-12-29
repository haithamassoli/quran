package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzSavedTest
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.ChoiceChip
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_build
import com.haithamassoli.aywabayan.ui.resources.hifz_build_edit
import com.haithamassoli.aywabayan.ui.resources.hifz_dry
import com.haithamassoli.aywabayan.ui.resources.hifz_dry_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_exam
import com.haithamassoli.aywabayan.ui.resources.hifz_keep
import com.haithamassoli.aywabayan.ui.resources.hifz_keep_edit
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_complete
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_continue
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_first
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_join
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_order
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_place
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_previous
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_surahs
import com.haithamassoli.aywabayan.ui.resources.hifz_kinds_mixed
import com.haithamassoli.aywabayan.ui.resources.hifz_kinds_own
import com.haithamassoli.aywabayan.ui.resources.hifz_length
import com.haithamassoli.aywabayan.ui.resources.hifz_length_endless
import com.haithamassoli.aywabayan.ui.resources.hifz_length_endless_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_length_questions
import com.haithamassoli.aywabayan.ui.resources.hifz_length_time
import com.haithamassoli.aywabayan.ui.resources.hifz_lines_middle
import com.haithamassoli.aywabayan.ui.resources.hifz_lines_page
import com.haithamassoli.aywabayan.ui.resources.hifz_lines_short
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_kinds
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_lines
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_start
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark_outline
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The test a reader puts together: from where, how much and which questions, on one screen that can be started as it
 * opens. An exam asks who listens and what a mistake costs instead of the kinds.
 *
 * @param saved the test of «اختباراتي» to change, by [HifzSavedTest.id].
 */
@Composable
internal fun TestBuilder(
    kind: HifzTestKind,
    saved: Long?,
    onBack: () -> Unit,
    start: (HifzTestSpec) -> Unit,
    viewModel: HifzViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    val exam = kind == HifzTestKind.EXAM
    val title = builderTitle(exam, editing = saved != null)
    if (now == null) {
        HifzScaffold(title, onBack) {}
        return
    }
    val old = remember(saved) { now.record.saved.firstOrNull { it.id == saved } }
    var written by rememberSaveable {
        mutableStateOf(Json.encodeToString(old?.let(TestDraft::of) ?: TestDraft.new(exam, now.record)))
    }
    val draft = remember(written) { Json.decodeFromString<TestDraft>(written) }
    val change = { next: TestDraft -> written = Json.encodeToString(next) }
    var tab by rememberSaveable { mutableStateOf(tabOf(draft.scope)) }
    var naming by rememberSaveable { mutableStateOf(false) }
    val pages = rememberPagesWritten(now.record)
    val whole = if (tab == ScopeTab.PAGES) draft.with(pages.known) else draft
    val ready = whole.ready(tab)
    val about = scopeText(whole.scope)
    HifzPanes(
        title,
        onBack,
        foot = { BuilderFoot(ready, editing = old != null, { naming = true }) { start(whole.spec) } },
        first = {
            ScopePicker(now, draft.scope, tab, pages, { tab = it }) { change(draft.copy(scope = it)) }
        },
        second = {
            if (exam) ExaminerChoice(draft.examiner) { change(draft.copy(examiner = it)) }
            LengthChoice(draft, change)
            if (!exam) MixChoice(draft, change)
            if (HifzQuestionKind.CONTINUE in draft.kinds) LinesChoice(draft, change)
            if (exam) MarkRows(draft, change)
            DryRow(draft, change)
        },
    )
    if (naming) {
        KeepDialog(old?.name ?: about, { naming = false }) { name ->
            naming = false
            val at = viewModel.changes.now()
            viewModel.changes.send(HifzCommand.Save(whole.saved(old?.id ?: at, name, at)), then = onBack)
        }
    }
}

@Composable
private fun builderTitle(
    exam: Boolean,
    editing: Boolean,
): String =
    stringResource(
        when {
            editing -> Res.string.hifz_build_edit
            exam -> Res.string.hifz_exam
            else -> Res.string.hifz_build
        },
    )

@Composable
private fun BuilderFoot(
    ready: Boolean,
    editing: Boolean,
    keep: () -> Unit,
    start: () -> Unit,
) {
    if (editing) {
        PrimaryButton(stringResource(Res.string.hifz_keep_edit), keep, enabled = ready, large = true)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        PrimaryButton(
            stringResource(Res.string.hifz_setup_start),
            start,
            Modifier.weight(1f),
            enabled = ready,
            icon = Res.drawable.ic_study_play,
            large = true,
        )
        val scheme = MaterialTheme.colorScheme
        FilledTonalIconButton(
            onClick = keep,
            enabled = ready,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(68.dp),
            colors =
                IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                ),
        ) {
            Icon(painterResource(Res.drawable.ic_bookmark_outline), stringResource(Res.string.hifz_keep))
        }
    }
}

/** One thing to choose under its title, apart from the one before it. */
@Composable
internal fun Part(
    title: StringResource,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(title)
        content()
    }
}

/** An exam is of a number of questions, as official ones are. */
@Composable
private fun LengthChoice(
    draft: TestDraft,
    change: (TestDraft) -> Unit,
) {
    Part(Res.string.hifz_length) {
        if (!draft.exam) {
            ConnectedChoices(
                listOf(
                    stringResource(Res.string.hifz_length_questions),
                    stringResource(Res.string.hifz_length_time),
                    stringResource(Res.string.hifz_length_endless),
                ),
                draft.length.ordinal,
                { change(draft.copy(length = TestLength.entries[it])) },
            )
        }
        when (draft.length) {
            TestLength.QUESTIONS -> {
                val label = @Composable { n: Int ->
                    if (draft.exam) counted(n, QuestionForms) else n.toArabicIndicDigits()
                }
                Chips(Counts, draft.count, label) { change(draft.copy(count = it)) }
            }

            TestLength.TIME -> {
                Chips(Times, draft.minutes, { counted(it, MinuteForms) }) { change(draft.copy(minutes = it)) }
            }

            TestLength.ENDLESS -> {
                Quiet(stringResource(Res.string.hifz_length_endless_hint))
            }
        }
    }
}

/** One of [values]; one chosen in an earlier version that is not among them stands beside them. */
@Composable
private fun Chips(
    values: List<Int>,
    chosen: Int,
    label: @Composable (Int) -> String,
    choose: (Int) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (value in (values + chosen).distinct().sorted()) {
            ChoiceChip(label(value), value == chosen) { choose(value) }
        }
    }
}

@Composable
private fun LinesChoice(
    draft: TestDraft,
    change: (TestDraft) -> Unit,
) {
    Part(Res.string.hifz_setup_lines) {
        Chips(
            LineChoices,
            draft.lines,
            { lines ->
                when (lines) {
                    LineChoices[0] -> stringResource(Res.string.hifz_lines_short)
                    LineChoices[1] -> stringResource(Res.string.hifz_lines_middle)
                    LineChoices[2] -> stringResource(Res.string.hifz_lines_page)
                    else -> counted(lines, LineForms)
                }
            },
        ) { change(draft.copy(lines = it)) }
    }
}

@Composable
private fun MixChoice(
    draft: TestDraft,
    change: (TestDraft) -> Unit,
) {
    Part(Res.string.hifz_setup_kinds) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (mix in TestMix.entries) {
                val label =
                    when (mix) {
                        TestMix.CONTINUE -> Res.string.hifz_kind_continue
                        TestMix.MIXED -> Res.string.hifz_kinds_mixed
                        TestMix.OWN -> Res.string.hifz_kinds_own
                    }
                // What was asked until now is where the reader begins to choose.
                ChoiceChip(stringResource(label), draft.mix == mix) {
                    val own = if (mix == TestMix.OWN) draft.own.ifEmpty { draft.kinds } else draft.own
                    change(draft.copy(mix = mix, own = own))
                }
            }
        }
        if (draft.mix != TestMix.OWN) return@Part
        RoundCard {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (kind in HifzQuestionKind.entries) {
                    val on = kind in draft.own
                    FilterChip(
                        selected = on,
                        onClick = { change(draft.copy(own = if (on) draft.own - kind else draft.own + kind)) },
                        label = { Text(stringResource(kind.title)) },
                        leadingIcon = if (on) CheckMark else null,
                        shapes = FilterChipDefaults.shapes(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DryRow(
    draft: TestDraft,
    change: (TestDraft) -> Unit,
) {
    RoundGroup {
        SettingsSwitchRow(
            stringResource(Res.string.hifz_dry),
            stringResource(Res.string.hifz_dry_hint),
            draft.dry,
            { change(draft.copy(dry = it)) },
        )
    }
}

private val HifzQuestionKind.title: StringResource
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

/** On a chosen chip: colour alone would not say which are chosen. */
private val CheckMark: @Composable () -> Unit = {
    Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(18.dp))
}
