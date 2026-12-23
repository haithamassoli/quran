package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkDot
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetColumns
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.daily_empty
import com.haithamassoli.aywabayan.ui.resources.daily_title
import com.haithamassoli.aywabayan.ui.resources.ic_history
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_pages_map
import com.haithamassoli.aywabayan.ui.resources.ic_similar
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.map_title
import com.haithamassoli.aywabayan.ui.resources.practice_daily_begin
import com.haithamassoli.aywabayan.ui.resources.practice_daily_complete
import com.haithamassoli.aywabayan.ui.resources.practice_daily_next
import com.haithamassoli.aywabayan.ui.resources.practice_exit
import com.haithamassoli.aywabayan.ui.resources.practice_marked_words_few
import com.haithamassoli.aywabayan.ui.resources.practice_marked_words_many
import com.haithamassoli.aywabayan.ui.resources.practice_marked_words_none
import com.haithamassoli.aywabayan.ui.resources.practice_marked_words_one
import com.haithamassoli.aywabayan.ui.resources.practice_marked_words_two
import com.haithamassoli.aywabayan.ui.resources.practice_marks
import com.haithamassoli.aywabayan.ui.resources.practice_revise
import com.haithamassoli.aywabayan.ui.resources.practice_settings
import com.haithamassoli.aywabayan.ui.resources.practice_step_label
import com.haithamassoli.aywabayan.ui.resources.recite_teacher
import com.haithamassoli.aywabayan.ui.resources.similar_title
import com.haithamassoli.aywabayan.ui.resources.tools_reports
import com.haithamassoli.aywabayan.ui.resources.tools_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * The tools sheet of the memorization mode, «أدوات الحفظ», opened from «الأدوات» ([PracticeTools]).
 */

/**
 * Every tool of the mode in one sheet, short rows rather than large cards: today's plan first, then what trains the
 * memory, what reviews it, the step of ＋ and −, and the settings and the exit at the foot. Covering or showing the
 * whole page is the eye of the top row.
 *
 * @param besidePanel the panel of two panes already shows today's plan, the training tools and the step
 *   ([PracticePanel]); the sheet keeps the rest.
 */
@Composable
internal fun ToolsSheet(
    practice: Memorization,
    close: () -> Unit,
    select: (PracticeTool) -> Unit,
    actions: ToolActions,
    besidePanel: Boolean = false,
) {
    // Each entry leaves the sheet for what it opens, as the menu it replaces did.
    val then: (() -> Unit) -> () -> Unit = { action ->
        {
            close()
            action()
        }
    }
    val options = practice.options
    val weak = remember(options) { practice.weakSpots().size }
    val today = remember { localDay() }
    // The settings and the exit lie below the fold on most phones: at the window's edge they show under the page's
    // buttons, where a margin would make the sheet look complete without them.
    PracticeSheet(Res.string.tools_title, close, toBottomEdge = true) {
        val foot = practiceSheetFoot()
        val review: @Composable ColumnScope.() -> Unit = {
            ReviseSection(practice, select, then(actions.marks), then { practice.compare() })
            if (!besidePanel) StepSection(practice)
            TeacherSection(practice)
            FootButtons(then(actions.settings), then(actions.exit))
        }
        if (besidePanel) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(foot),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = review,
            )
        } else {
            // On a phone on its side, today's plan and «تدرّب» on the right, «راجع», the step and the foot on the left.
            SheetColumns(
                gap = 10.dp,
                columnGap = 16.dp,
                columnPadding = foot,
                first = {
                    DailyCard(options.dailyPlan?.progress(today), compact = true) { select(PracticeTool.DAILY) }
                    TrainSection(weak, select, then(actions.reciteRange), compact = true)
                },
                second = review,
            )
        }
    }
}

@Composable
private fun ReviseSection(
    practice: Memorization,
    select: (PracticeTool) -> Unit,
    marks: () -> Unit,
    compare: () -> Unit,
) {
    val options = practice.options
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(Res.string.practice_revise)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            ReviseRow(
                Res.string.map_title,
                FirstRowShape,
                { select(PracticeTool.MAP) },
                {
                    Icon(
                        painterResource(Res.drawable.ic_pages_map),
                        null,
                        Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
            ) {
                Text(
                    testedPages(options.pages),
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            ReviseRow(
                Res.string.practice_marks,
                MiddleRowShape,
                marks,
                {
                    MarkDot(options.defaultColor)
                },
            ) {
                Text(
                    countString(options.marks.size, MarkedWordsForms, options.marks.size.toArabicIndicDigits()),
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            ReviseRow(Res.string.similar_title, MiddleRowShape, compare, {
                Icon(
                    painterResource(Res.drawable.ic_similar),
                    null,
                    Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            })
            ReviseRow(Res.string.tools_reports, LastRowShape, {
                select(PracticeTool.REPORTS)
            }, {
                Icon(
                    painterResource(Res.drawable.ic_history),
                    null,
                    Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            })
        }
    }
}

/**
 * «خطوة الإظهار» with آية/كلمة: the same setting as «إظهار كلمة كلمة» in the settings, set now and then rather than
 * on every page, so it waits here instead of beside ＋ and −.
 */
@Composable
private fun StepSection(practice: Memorization) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.practice_step_label),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
            )
            StepUnit(practice)
        }
    }
}

/** «وضع المعلّم», also in the settings: chosen for one recitation and not for the next, so it is close to «سمّع». */
@Composable
private fun TeacherSection(practice: Memorization) {
    val options = practice.options
    Surface(
        checked = options.teacher,
        onCheckedChange = { practice.configure(options.copy(teacher = it)) },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Switch },
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.recite_teacher),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
            )
            Switch(checked = options.teacher, onCheckedChange = null)
        }
    }
}

@Composable
private fun FootButtons(
    settings: () -> Unit,
    exit: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.heightIn(min = 2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = settings,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text(stringResource(Res.string.practice_settings), textAlign = TextAlign.Center) }
            // The exit is a plain text button: red says what it does, a filled red block made it the loudest thing here.
            TextButton(
                onClick = exit,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text(stringResource(Res.string.practice_exit), textAlign = TextAlign.Center) }
        }
    }
}

/**
 * Today's plan: a ring of the pages done and the next one, or an invitation to start a plan.
 *
 * @param compact a short row in the tools sheet, with a small ring; the panel of two panes has room for the card.
 */
@Composable
internal fun DailyCard(
    progress: DailyProgress?,
    enabled: Boolean = true,
    compact: Boolean = false,
    open: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = open,
        enabled = enabled,
        shape = RoundedCornerShape(if (compact) 18.dp else 24.dp),
        color = scheme.primary,
        contentColor = scheme.onPrimary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 8.dp else 14.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(if (compact) 44.dp else 60.dp), contentAlignment = Alignment.Center) {
                if (progress != null && progress.total > 0) {
                    CircularProgressIndicator(
                        progress = { progress.done.toFloat() / progress.total },
                        modifier = Modifier.fillMaxSize(),
                        color = scheme.onPrimary,
                        trackColor = scheme.onPrimary.copy(alpha = TRACK_ALPHA),
                        strokeWidth = if (compact) 5.dp else 7.dp,
                        gapSize = 0.dp,
                    )
                    // The line beside the ring says the same in words.
                    Text(
                        "${progress.done.toArabicIndicDigits()}/${progress.total.toArabicIndicDigits()}",
                        Modifier.clearAndSetSemantics {},
                        style =
                            if (compact) {
                                MaterialTheme.typography.labelMediumEmphasized
                            } else {
                                MaterialTheme.typography.labelLargeEmphasized
                            },
                    )
                } else {
                    Icon(painterResource(Res.drawable.ic_menu_book), null, Modifier.size(if (compact) 24.dp else 30.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                val typography = MaterialTheme.typography
                Text(
                    stringResource(Res.string.daily_title),
                    style = if (compact) typography.titleSmallEmphasized else typography.titleMediumEmphasized,
                )
                Text(dailyLine(progress), style = if (compact) typography.bodySmall else typography.bodyMedium)
            }
            Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.mirroredInRtl())
        }
    }
}

@Composable
private fun dailyLine(progress: DailyProgress?): String {
    val next = progress?.next
    return when {
        progress == null -> {
            stringResource(Res.string.practice_daily_begin)
        }

        // A plan whose schedule has run out has nothing for today: say what the plan's sheet says.
        progress.total == 0 -> {
            stringResource(Res.string.daily_empty)
        }

        next == null -> {
            stringResource(Res.string.practice_daily_complete)
        }

        else -> {
            stringResource(
                Res.string.practice_daily_next,
                progress.done.toArabicIndicDigits(),
                progress.total.toArabicIndicDigits(),
                stringResource(next.part.label),
                next.page.toArabicIndicDigits(),
            )
        }
    }
}

@Composable
internal fun SectionTitle(title: StringResource) {
    Text(
        stringResource(title),
        Modifier.padding(start = 4.dp, top = 2.dp).semantics { heading() },
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.titleSmallEmphasized,
    )
}

@Composable
private fun ReviseRow(
    label: StringResource,
    shape: Shape,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Text(
                stringResource(label),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
            )
            trailing()
        }
    }
}

private const val TRACK_ALPHA = 0.28f

/** The rows of «راجع» are joined: round at the ends of the group, nearly square between rows. */
private val FirstRowShape = RoundedCornerShape(18.dp, 18.dp, 6.dp, 6.dp)
private val MiddleRowShape = RoundedCornerShape(6.dp)
private val LastRowShape = RoundedCornerShape(6.dp, 6.dp, 18.dp, 18.dp)

private val MarkedWordsForms =
    CountForms(
        one = Res.string.practice_marked_words_one,
        two = Res.string.practice_marked_words_two,
        few = Res.string.practice_marked_words_few,
        many = Res.string.practice_marked_words_many,
        none = Res.string.practice_marked_words_none,
    )
