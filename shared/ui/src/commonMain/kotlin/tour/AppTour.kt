package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.ReportFullyDrawnWhen
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.action_back
import com.haithamassoli.aywabayan.ui.resources.ic_arrow_back
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.tour_begin
import com.haithamassoli.aywabayan.ui.resources.tour_done
import com.haithamassoli.aywabayan.ui.resources.tour_next
import com.haithamassoli.aywabayan.ui.resources.tour_preview_note
import com.haithamassoli.aywabayan.ui.resources.tour_previous
import com.haithamassoli.aywabayan.ui.resources.tour_progress
import com.haithamassoli.aywabayan.ui.resources.tour_progress_named
import com.haithamassoli.aywabayan.ui.resources.tour_start
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The first-run tour: a welcome, a goal choice that orders the lessons, four practice lessons and the display
 * setup. The pack gate owns the first visit, which ends only with the last button: there is no skip, so every new
 * reader sees where each feature lives. A replay is a regular destination with Settings underneath it, and Back or
 * the back button on its first step returns there.
 */
@Composable
internal fun AppTour(
    onClose: () -> Unit,
    replay: Boolean = false,
) {
    if (!replay) ReportFullyDrawnWhen(true)
    val state = rememberSaveable(saver = TourState.Saver) { TourState() }
    val reduced = rememberReducedMotion()
    val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        // On the first launch Back on the welcome is taken and ignored, so it cannot leave the app half set up.
        // A replay lets it through to Settings.
        isBackEnabled = !state.isFirst || !replay,
        onBackCompleted = { state.back() },
    )
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxSize().padding(horizontal = 20.dp)) {
            TourTop(state, onLeave = if (replay && state.isFirst) onClose else null)
            AnimatedContent(
                targetState = state.index,
                modifier = Modifier.weight(1f),
                transitionSpec = { stepTransition(state.forward, reduced, slide) },
            ) { index ->
                state.steps.getOrNull(index)?.let { StepContent(it, state, reduced) }
            }
            TourButton(
                label =
                    when {
                        state.isFirst -> Res.string.tour_begin
                        !state.isLast -> Res.string.tour_next
                        replay -> Res.string.tour_done
                        else -> Res.string.tour_start
                    },
                opensMushaf = state.isLast && !replay,
                onClick = { if (!state.next()) onClose() },
            )
            if (state.isFirst) {
                Text(
                    stringResource(Res.string.tour_preview_note),
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The next step comes in from the left, the way an RTL reader moves on; a step back comes from the right. */
private fun AnimatedContentTransitionScope<Int>.stepTransition(
    forward: Boolean,
    reduced: Boolean,
    slide: FiniteAnimationSpec<IntOffset>,
): ContentTransform {
    if (reduced) return fadeIn() togetherWith fadeOut()
    val sign = if (forward) -1 else 1
    val travel = { width: Int -> width / TRAVEL_DIVISOR }
    return (slideInHorizontally(slide) { sign * travel(it) } + fadeIn()) togetherWith
        (slideOutHorizontally(slide) { -sign * travel(it) } + fadeOut())
}

@Composable
private fun StepContent(
    step: TourStep,
    state: TourState,
    reduced: Boolean,
) {
    when (step) {
        TourStep.WELCOME -> WelcomeStep(reduced)
        TourStep.GOALS -> GoalsStep(state.goals, state::toggle)
        TourStep.READ -> ReadLesson(state.done, state::complete)
        TourStep.MARKS -> MarksLesson(state.done, state::complete)
        TourStep.MEMORIZE -> MemorizeLesson(state.done, state::complete)
        TourStep.LISTEN -> ListenLesson(state.done, state::complete, reduced)
        TourStep.SETUP -> SetupStep()
    }
}

/**
 * The back button from the second step on (or, in a replay, a way back to Settings on the first), then the
 * segmented progress and its caption.
 */
@Composable
private fun TourTop(
    state: TourState,
    onLeave: (() -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val backVisible = !state.isFirst || onLeave != null
        if (backVisible) {
            FilledTonalIconButton(
                onClick = { if (!state.back()) onLeave?.invoke() },
                modifier = Modifier.size(48.dp),
                shapes = IconButtonDefaults.shapes(),
                colors =
                    IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
            ) {
                Icon(
                    painterResource(Res.drawable.ic_arrow_back),
                    stringResource(if (state.isFirst) Res.string.action_back else Res.string.tour_previous),
                    Modifier.mirroredInRtl(),
                )
            }
        }
        TourProgress(
            index = state.index,
            count = state.steps.size,
            name = state.step.caption?.let { stringResource(it) },
            centered = !backVisible,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * One segment per step; the current one is three times as wide, so the place shows without relying on colour.
 * Screen readers get the position as a progress value, and the caption announces each new step.
 */
@Composable
private fun TourProgress(
    index: Int,
    count: Int,
    name: String?,
    centered: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val position = (index + 1).toArabicIndicDigits()
    val total = count.toArabicIndicDigits()
    val plain = stringResource(Res.string.tour_progress, position, total)
    val caption = if (name == null) plain else stringResource(Res.string.tour_progress_named, position, total, name)
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Row(
            Modifier.fillMaxWidth().height(6.dp).clearAndSetSemantics {
                progressBarRangeInfo = ProgressBarRangeInfo((index + 1).toFloat(), 1f..count.toFloat(), count - 2)
                stateDescription = plain
            },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(count) { segment ->
                val weight by animateFloatAsState(
                    if (segment == index) CURRENT_WEIGHT else 1f,
                    motion.defaultSpatialSpec(),
                )
                val color by animateColorAsState(
                    if (segment <= index) colors.primary else colors.surfaceDim,
                    motion.defaultEffectsSpec(),
                )
                Spacer(Modifier.weight(weight.coerceAtLeast(MIN_WEIGHT)).height(6.dp).background(color, CircleShape))
            }
        }
        Text(
            caption,
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun TourButton(
    label: StringResource,
    opensMushaf: Boolean,
    onClick: () -> Unit,
) {
    val height = ButtonDefaults.MediumContainerHeight
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp).heightIn(min = height),
        shapes = ButtonDefaults.shapesFor(height),
        contentPadding = ButtonDefaults.contentPaddingFor(height),
    ) {
        if (opensMushaf) {
            Icon(painterResource(Res.drawable.ic_menu_book), null, Modifier.size(ButtonDefaults.iconSizeFor(height)))
            Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(height)))
        }
        Text(stringResource(label), fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

private const val CURRENT_WEIGHT = 3f
private const val MIN_WEIGHT = 0.1f
private const val TRAVEL_DIVISOR = 4
