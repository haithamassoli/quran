package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.components.AppSwitch
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkDot
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetColumns
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.hifz.HifzToolCard
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_history
import com.haithamassoli.aywabayan.ui.resources.ic_similar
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
import com.haithamassoli.aywabayan.ui.resources.recite_teacher_brief
import com.haithamassoli.aywabayan.ui.resources.similar_title
import com.haithamassoli.aywabayan.ui.resources.tools_reports
import com.haithamassoli.aywabayan.ui.resources.tools_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * The tools sheet of the memorization mode, «أدوات الحفظ», opened from «الأدوات» ([PracticeTool.MENU]).
 */

/**
 * Every tool of the mode in one sheet, short rows rather than large cards: «حفظي» first, then what trains the
 * memory, what reviews it, the step of ＋ and −, and the settings and the exit at the foot. Covering or showing the
 * whole page is the eye of the top row.
 *
 * @param besidePanel the panel of two panes already shows «حفظي», the training tools and the step
 *   ([PracticePanel]); the sheet keeps the rest.
 */
@Composable
internal fun ToolsSheet(
    practice: Memorization,
    sheets: PracticeSheetState,
    exits: PracticeExits,
    besidePanel: Boolean,
) {
    val close = { sheets.tool = null }
    val select: (PracticeTool) -> Unit = { sheets.tool = it }
    // Each entry leaves the sheet for what it opens, as the menu it replaces did.
    val then: (() -> Unit) -> () -> Unit = { action ->
        {
            close()
            action()
        }
    }
    val options = practice.options
    val weak = remember(options) { practice.weakSpots().size }
    // The settings and the exit lie below the fold on most phones: at the window's edge they show under the page's
    // buttons, where a margin would make the sheet look complete without them.
    PracticeSheet(Res.string.tools_title, close, toBottomEdge = true) {
        val foot = practiceSheetFoot()
        val review: @Composable ColumnScope.() -> Unit = {
            ReviseSection(practice, select, then { sheets.marks = true }, then { practice.compare() })
            if (!besidePanel) StepSection(practice)
            TeacherSection(practice)
            FootButtons(then(exits.openSettings), then(exits.exit))
        }
        if (besidePanel) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(foot),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = review,
            )
        } else {
            // On a phone on its side, «حفظي» and «تدرّب» on the right, «راجع», the step and the foot on the left.
            SheetColumns(
                gap = 10.dp,
                columnGap = 16.dp,
                columnPadding = foot,
                first = {
                    HifzToolCard(compact = true, open = then { exits.openHifz(false) })
                    TrainSection(
                        weak,
                        select,
                        then(practice::reciteRange),
                        test = then { exits.openHifz(true) },
                        compact = true,
                    )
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
                Res.string.practice_marks,
                FirstRowShape,
                marks,
                { MarkDot(options.defaultColor) },
                countString(options.marks.size, MarkedWordsForms, options.marks.size.toArabicIndicDigits()),
            )
            ReviseRow(Res.string.similar_title, MiddleRowShape, compare, { ReviseIcon(Res.drawable.ic_similar) })
            ReviseRow(
                Res.string.tools_reports,
                LastRowShape,
                { select(PracticeTool.REPORTS) },
                { ReviseIcon(Res.drawable.ic_history) },
            )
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

/**
 * «وضع المعلّم», also in the settings: chosen for one recitation and not for the next, so it is close to «سمّع». Its
 * name alone does not say what it does, so a line under it does; the settings have the whole of it.
 */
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
            Modifier.padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.recite_teacher), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(Res.string.recite_teacher_brief),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AppSwitch(options.teacher)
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

@Composable
internal fun SectionTitle(title: StringResource) {
    Text(
        stringResource(title),
        Modifier.padding(start = 4.dp, top = 2.dp).semantics { heading() },
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.titleSmallEmphasized.asHeading(),
    )
}

@Composable
private fun ReviseIcon(icon: DrawableResource) {
    Icon(painterResource(icon), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
}

/** A row of «راجع»: its icon, its name and, at the end, what it holds now ([value]). */
@Composable
private fun ReviseRow(
    label: StringResource,
    shape: Shape,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    value: String? = null,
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
            if (value != null) {
                Text(
                    value,
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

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
