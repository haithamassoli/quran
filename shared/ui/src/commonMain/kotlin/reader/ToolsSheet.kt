package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkDot
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.daily_empty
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
import com.haithamassoli.aywabayan.ui.resources.practice_daily_complete
import com.haithamassoli.aywabayan.ui.resources.practice_daily_next
import com.haithamassoli.aywabayan.ui.resources.practice_exit
import com.haithamassoli.aywabayan.ui.resources.practice_hide_page
import com.haithamassoli.aywabayan.ui.resources.practice_marked_words_few
import com.haithamassoli.aywabayan.ui.resources.practice_marked_words_many
import com.haithamassoli.aywabayan.ui.resources.practice_marked_words_none
import com.haithamassoli.aywabayan.ui.resources.practice_marked_words_one
import com.haithamassoli.aywabayan.ui.resources.practice_marked_words_two
import com.haithamassoli.aywabayan.ui.resources.practice_marks
import com.haithamassoli.aywabayan.ui.resources.practice_revise
import com.haithamassoli.aywabayan.ui.resources.practice_settings
import com.haithamassoli.aywabayan.ui.resources.practice_show_page
import com.haithamassoli.aywabayan.ui.resources.practice_this_page
import com.haithamassoli.aywabayan.ui.resources.practice_train
import com.haithamassoli.aywabayan.ui.resources.practice_weak_badge
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_few
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_many
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_none
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_one
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_other
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_two
import com.haithamassoli.aywabayan.ui.resources.recite_range
import com.haithamassoli.aywabayan.ui.resources.similar_title
import com.haithamassoli.aywabayan.ui.resources.tools_quiz
import com.haithamassoli.aywabayan.ui.resources.tools_reports
import com.haithamassoli.aywabayan.ui.resources.tools_review
import com.haithamassoli.aywabayan.ui.resources.tools_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * The tools sheet of the memorization mode, «أدوات الحفظ», opened from «الأدوات» ([PracticeTools]).
 */

/**
 * Every tool of the mode in one sheet: today's plan first, then what trains the memory, what reviews it, what acts
 * on this page, and the settings and the exit at the foot.
 *
 * @param besidePanel the panel of two panes already shows today's plan and the training tools ([PracticePanel]);
 *   the sheet keeps the rest.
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
    PracticeSheet(Res.string.tools_title, close) {
        Column(
            Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!besidePanel) {
                DailyCard(options.dailyPlan?.progress(today)) { select(PracticeTool.DAILY) }
                TrainSection(weak, select, then(actions.reciteRange))
            }
            ReviseSection(practice, select, then(actions.marks), then { practice.compare() })
            PageSection(practice, then)
            FootButtons(then(actions.settings), then(actions.exit))
        }
    }
}

/** «تدرّب»: four cards, the weak-spot review first and tinted, with how many ayahs wait for it. */
@Composable
internal fun TrainSection(
    weak: Int,
    select: (PracticeTool) -> Unit,
    reciteRange: () -> Unit,
    enabled: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(Res.string.practice_train)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrainCard(
                Res.drawable.ic_bookmark_outline,
                Res.string.tools_review,
                RoundedCornerShape(22.dp, 22.dp, 22.dp, 8.dp),
                badge = weak,
                enabled = enabled,
            ) { select(PracticeTool.REVIEW) }
            TrainCard(
                Res.drawable.ic_check,
                Res.string.tools_quiz,
                RoundedCornerShape(22.dp, 22.dp, 8.dp, 22.dp),
                enabled = enabled,
            ) { select(PracticeTool.QUIZ) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrainCard(
                Res.drawable.ic_headphones,
                Res.string.listen_title,
                RoundedCornerShape(22.dp, 8.dp, 22.dp, 22.dp),
                enabled = enabled,
            ) { select(PracticeTool.LISTEN) }
            TrainCard(
                Res.drawable.ic_recite,
                Res.string.recite_range,
                RoundedCornerShape(8.dp, 22.dp, 22.dp, 22.dp),
                enabled = enabled,
                onClick = reciteRange,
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

@Composable
private fun PageSection(
    practice: Memorization,
    then: (() -> Unit) -> () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(Res.string.practice_this_page)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PageButton(Res.string.practice_show_page, then { practice.setPageVisible(true) })
            PageButton(Res.string.practice_hide_page, then { practice.setPageVisible(false) })
        }
    }
}

@Composable
private fun FootButtons(
    settings: () -> Unit,
    exit: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.heightIn(min = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = settings,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) { Text(stringResource(Res.string.practice_settings), textAlign = TextAlign.Center) }
            Button(
                onClick = exit,
                shapes = ButtonDefaults.shapes(),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) { Text(stringResource(Res.string.practice_exit), textAlign = TextAlign.Center) }
        }
    }
}

/** Today's plan: a ring of the pages done and the next one, or an invitation to start a plan. */
@Composable
internal fun DailyCard(
    progress: DailyProgress?,
    enabled: Boolean = true,
    open: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = open,
        enabled = enabled,
        shape = RoundedCornerShape(24.dp),
        color = scheme.primary,
        contentColor = scheme.onPrimary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                if (progress != null && progress.total > 0) {
                    CircularProgressIndicator(
                        progress = { progress.done.toFloat() / progress.total },
                        modifier = Modifier.fillMaxSize(),
                        color = scheme.onPrimary,
                        trackColor = scheme.onPrimary.copy(alpha = TRACK_ALPHA),
                        strokeWidth = 7.dp,
                        gapSize = 0.dp,
                    )
                    // The line beside the ring says the same in words.
                    Text(
                        "${progress.done.toArabicIndicDigits()}/${progress.total.toArabicIndicDigits()}",
                        Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                } else {
                    Icon(painterResource(Res.drawable.ic_menu_book), null, Modifier.size(30.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.daily_title), style = MaterialTheme.typography.titleMediumEmphasized)
                Text(dailyLine(progress), style = MaterialTheme.typography.bodyMedium)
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
                stringResource(
                    when (next.part) {
                        DailyPart.FRESH -> Res.string.daily_fresh
                        DailyPart.NEAR -> Res.string.daily_near
                        DailyPart.FAR -> Res.string.daily_far
                    },
                ),
                next.page.toArabicIndicDigits(),
            )
        }
    }
}

@Composable
private fun SectionTitle(title: StringResource) {
    Text(
        stringResource(title),
        Modifier.padding(start = 4.dp, top = 2.dp).semantics { heading() },
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.titleSmallEmphasized,
    )
}

/**
 * A training tool, as a card with its icon over its name. The weak-spot review is tinted and carries how many
 * ayahs wait, «١٠ للمراجعة», so the count is not taken for the marked words of «راجع»; a screen reader says it
 * after the name.
 */
@Composable
private fun RowScope.TrainCard(
    icon: DrawableResource,
    label: StringResource,
    shape: Shape,
    badge: Int? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val tinted = badge != null
    val count = badge?.let { countString(it, WeakSpotsForms, it.toArabicIndicDigits()) }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = if (tinted) scheme.tertiaryContainer else scheme.surfaceContainerLowest,
        contentColor = if (tinted) scheme.onTertiaryContainer else scheme.onSurface,
        modifier =
            Modifier.weight(1f).heightIn(min = 92.dp).semantics {
                count?.let { stateDescription = it }
            },
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The badge shares the icon's row, so a longer label or a larger text size never lays it over the icon.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(icon),
                    null,
                    Modifier.size(24.dp),
                    tint = if (tinted) scheme.tertiary else scheme.primary,
                )
                Spacer(Modifier.weight(1f))
                if (badge != null && badge > 0) {
                    Text(
                        stringResource(Res.string.practice_weak_badge, badge.toArabicIndicDigits()),
                        Modifier
                            .clearAndSetSemantics {}
                            .background(scheme.tertiary, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        color = scheme.onTertiary,
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Text(stringResource(label), style = MaterialTheme.typography.titleSmallEmphasized)
        }
    }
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
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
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

@Composable
private fun RowScope.PageButton(
    label: StringResource,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        Text(stringResource(label), textAlign = TextAlign.Center)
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

private val WeakSpotsForms =
    CountForms(
        one = Res.string.practice_weak_spots_one,
        two = Res.string.practice_weak_spots_two,
        few = Res.string.practice_weak_spots_few,
        many = Res.string.practice_weak_spots_many,
        other = Res.string.practice_weak_spots_other,
        none = Res.string.practice_weak_spots_none,
    )
