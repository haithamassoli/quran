package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.LessonTwin
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.DockIcon
import com.haithamassoli.aywabayan.ui.reader.Memorization
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.reader.toggleWholePage
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_finished_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_finished_title
import com.haithamassoli.aywabayan.ui.resources.hifz_graded
import com.haithamassoli.aywabayan.ui.resources.hifz_graded_edit
import com.haithamassoli.aywabayan.ui.resources.hifz_lesson_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_lesson_stays
import com.haithamassoli.aywabayan.ui.resources.hifz_ring
import com.haithamassoli.aywabayan.ui.resources.hifz_session_back
import com.haithamassoli.aywabayan.ui.resources.hifz_session_count
import com.haithamassoli.aywabayan.ui.resources.hifz_session_hide
import com.haithamassoli.aywabayan.ui.resources.hifz_session_how
import com.haithamassoli.aywabayan.ui.resources.hifz_session_leave
import com.haithamassoli.aywabayan.ui.resources.hifz_session_lesson
import com.haithamassoli.aywabayan.ui.resources.hifz_session_listen
import com.haithamassoli.aywabayan.ui.resources.hifz_session_ready
import com.haithamassoli.aywabayan.ui.resources.hifz_session_recite
import com.haithamassoli.aywabayan.ui.resources.hifz_session_show
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.ic_visibility
import com.haithamassoli.aywabayan.ui.resources.ic_visibility_off
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** ✕, where the reader is and why, and how far the portion has come. */
@Composable
internal fun SessionTop(
    step: HifzStep,
    practice: Memorization,
    modifier: Modifier = Modifier,
) {
    val item = step.item
    val colors = AyWaBayanThemeTokens.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DockIcon(
                Res.drawable.ic_study_close,
                stringResource(Res.string.hifz_session_leave),
                step.leave,
                colors.secondaryText,
                enabled = !practice.recitation.active,
            )
            Column(
                Modifier.weight(1f).heightIn(min = 52.dp).semantics(mergeDescendants = true) { heading() },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    item?.let { placeOf(it).string() } ?: stringResource(Res.string.hifz_title),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    textAlign = TextAlign.Center,
                )
                if (item != null) {
                    val reason = reasonText(item.reason, item.count)
                    Text(
                        if (step.quiet) {
                            reason
                        } else {
                            stringResource(
                                Res.string.hifz_session_count,
                                step.number.toArabicIndicDigits(),
                                step.items.size.toArabicIndicDigits(),
                                reason,
                            )
                        },
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            // As wide as ✕, so the name stands in the middle of the row.
            Spacer(Modifier.size(48.dp))
        }
        val share by animateFloatAsState(
            if (step.items.isEmpty()) 1f else step.done.toFloat() / step.items.size,
            MaterialTheme.motionScheme.defaultSpatialSpec(),
        )
        LinearProgressIndicator(
            progress = { share.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clearAndSetSemantics {},
            drawStopIndicator = {},
        )
    }
}

/** How the recitation went, or the lesson to learn first, or that the portion is done. */
@Composable
internal fun SessionPanel(
    step: HifzStep,
    practice: Memorization,
    actions: SessionActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            step.item == null -> Finished(step)
            step.learning -> Lesson(step, actions)
            else -> Grading(step, practice, actions)
        }
    }
}

@Composable
private fun ColumnScope.Grading(
    step: HifzStep,
    practice: Memorization,
    actions: SessionActions,
) {
    val ready = practice.words.isNotEmpty()
    PanelTitle(stringResource(Res.string.hifz_session_how), step.session)
    StrengthChoices(Grades, { it.gradeLabel }, step.grade)
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelButton(Res.string.hifz_session_recite, Res.drawable.ic_recite, primary = true, ready, actions.recite)
        PanelButton(
            if (practice.wholePageShown) Res.string.hifz_session_hide else Res.string.hifz_session_show,
            if (practice.wholePageShown) Res.drawable.ic_visibility_off else Res.drawable.ic_visibility,
            primary = false,
            ready,
            practice::toggleWholePage,
        )
    }
}

@Composable
private fun ColumnScope.Lesson(
    step: HifzStep,
    actions: SessionActions,
) {
    val stays = step.session.last?.item == step.item?.key
    PanelTitle(
        stringResource(if (stays) Res.string.hifz_lesson_stays else Res.string.hifz_session_lesson),
        step.session,
    )
    if (step.twins.isNotEmpty()) LessonTwins(step.twins, actions.compare)
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelButton(
            Res.string.hifz_session_ready,
            Res.drawable.ic_visibility_off,
            primary = true,
            onClick = step::learned,
        )
        PanelButton(
            Res.string.hifz_session_listen,
            Res.drawable.ic_headphones,
            primary = false,
            onClick = actions.listen,
        )
    }
}

/** Told before the lesson is learned: two passages are easier to keep apart from the start than to part later. */
@Composable
private fun LessonTwins(
    twins: List<LessonTwin>,
    compare: (AyahKey) -> Unit,
) {
    val others = twins.flatMap { it.others }.distinct()
    val names = others.take(SHOWN_TWINS).map { recitationPlace(it) }.joinToString("، ")
    RoundRow(
        stringResource(Res.string.hifz_lesson_similar),
        if (others.size > SHOWN_TWINS) "$names…" else names,
        onClick = { compare(twins.first().ayah) },
        shape = RoundedCornerShape(20.dp),
        color = AyWaBayanThemeTokens.colors.groupedBackground,
    )
}

@Composable
private fun ColumnScope.Finished(step: HifzStep) {
    PanelTitle(stringResource(Res.string.hifz_finished_title), step.session)
    if (!step.quiet && step.items.isNotEmpty()) {
        Quiet(
            stringResource(
                Res.string.hifz_ring,
                step.done.toArabicIndicDigits(),
                step.items.size.toArabicIndicDigits(),
            ),
        )
    }
    Quiet(stringResource(Res.string.hifz_finished_hint))
    PrimaryButton(stringResource(Res.string.hifz_session_back), step.leave)
}

/** What is asked now, and the answer given before it: over the page a notice would cover the grades. */
@Composable
private fun PanelTitle(
    text: String,
    session: HifzSession,
) {
    val edit = stringResource(Res.string.hifz_graded_edit)
    FlowRow(
        // As high without the button as with it: the page over the panel must not change its size at the first grade.
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
            color = AyWaBayanThemeTokens.colors.text,
            style = MaterialTheme.typography.titleSmallEmphasized,
        )
        session.last?.let { last ->
            TextButton(
                onClick = { session.correct(last) },
                modifier =
                    Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        onClick(edit, action = null)
                    },
            ) { Text(stringResource(Res.string.hifz_graded, stringResource(last.grade.gradeLabel))) }
        }
    }
}

@Composable
private fun RowScope.PanelButton(
    label: StringResource,
    icon: DrawableResource,
    primary: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        colors =
            if (primary) {
                ButtonDefaults.buttonColors()
            } else {
                ButtonDefaults.buttonColors(scheme.primaryContainer, scheme.onPrimaryContainer)
            },
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(label), textAlign = TextAlign.Center)
    }
}

private const val SHOWN_TWINS = 3

/** The room the top row takes over the page, with the progress under it. */
internal val SessionTopHeight = 64.dp
