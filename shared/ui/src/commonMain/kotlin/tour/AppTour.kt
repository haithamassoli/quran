package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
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
import com.haithamassoli.aywabayan.ui.resources.tour_previous
import com.haithamassoli.aywabayan.ui.resources.tour_progress
import com.haithamassoli.aywabayan.ui.resources.tour_progress_named
import com.haithamassoli.aywabayan.ui.resources.tour_setup
import com.haithamassoli.aywabayan.ui.resources.tour_skip
import com.haithamassoli.aywabayan.ui.resources.tour_start
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The first-run tour: a welcome, five pages that picture what the app does, and the display setup. The pages swipe
 * like the mushaf, the next one coming in from the left. «تخطَّ» jumps to the setup, so a reader who knows the app
 * still chooses the theme before the first page; the first visit ends only with the last button. A replay is a
 * regular destination with Settings underneath it, and Back or the back button on its first page returns there.
 *
 * @param onSignIn leads to the account from the welcome, for a reader whose data is there already; `null` where there is
 *   none to sign in to, or the reader has.
 */
@Composable
internal fun AppTour(
    onClose: () -> Unit,
    replay: Boolean = false,
    onSignIn: (() -> Unit)? = null,
) {
    if (!replay) ReportFullyDrawnWhen(true)
    val steps = TourStep.entries
    val pager = rememberPagerState { steps.size }
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()
    var welcomeWords by remember { mutableIntStateOf(0) }
    // The page the pager rests on. Leaving, going back and finishing wait for it, so a second tap on «التالي» while
    // the setup is still sliding in cannot close the tour before the reader has seen the settings.
    val page = pager.settledPage
    val isFirst = page == 0
    val isLast = page == steps.lastIndex
    val go = { to: Int -> scope.goTo(pager, to, reduced) }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        // On the first launch Back on the welcome is taken and ignored, so it cannot leave the app half set up.
        // A replay lets it through to Settings.
        isBackEnabled = !isFirst || !replay,
        onBackCompleted = { if (!isFirst) go(page - 1) },
    )
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            // Behind the pager and not in it, which would cut the pattern at its margins and under the status bar.
            WelcomePattern(
                scroll = { pager.currentPage + pager.currentPageOffsetFraction },
                wordsHeight = { welcomeWords },
                reduced = reduced,
                modifier = Modifier.matchParentSize(),
            )
            Column(Modifier.tourColumn(WindowInsetsSides.Top).fillMaxHeight()) {
                TourTop(
                    page = page,
                    replay = replay,
                    onBack = { if (isFirst) onClose() else go(page - 1) },
                    onSkip = { go(TourStep.SETUP.ordinal) },
                )
                TourPager(
                    pager = pager,
                    reduced = reduced,
                    onWelcomeWords = { welcomeWords = it },
                    onSignIn = onSignIn,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
        Column(Modifier.tourColumn(WindowInsetsSides.Bottom)) {
            PageDots(page, steps)
            TourButton(
                label = buttonLabel(page, steps.lastIndex, replay),
                opensMushaf = isLast && !replay,
                onClick = {
                    when {
                        pager.isScrollInProgress -> Unit
                        isLast -> onClose()
                        else -> go(page + 1)
                    }
                },
            )
        }
    }
}

/** The pages of the tour. The welcome's picture lies behind the pager: [onWelcomeWords] tells it their height. */
@Composable
private fun TourPager(
    pager: PagerState,
    reduced: Boolean,
    onWelcomeWords: (Int) -> Unit,
    onSignIn: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val steps = TourStep.entries
    val verses = rememberFatiha()
    HorizontalPager(
        state = pager,
        modifier = modifier,
        beyondViewportPageCount = rememberPagesAhead(steps.lastIndex),
        pageSpacing = 20.dp,
    ) { index ->
        when (val step = steps[index]) {
            TourStep.WELCOME -> {
                // The keyboard's focus stays off the link while another page shows, as it does off the setup's controls.
                StepColumn(arrangement = Arrangement.Bottom, focusable = pager.settledPage == 0) {
                    Column(
                        Modifier.fillMaxWidth().onSizeChanged { onWelcomeWords(it.height) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        StepWords(step)
                        if (onSignIn != null) AccountLink(onSignIn)
                    }
                }
            }

            TourStep.SETUP -> {
                SetupStep(verses, shown = pager.settledPage == steps.lastIndex)
            }

            else -> {
                FeaturePage(step, verses, reduced)
            }
        }
    }
}

/** The column the tour is set in, clear of the system bars at the sides and at its own [edge] of the screen. */
@Composable
private fun Modifier.tourColumn(edge: WindowInsetsSides): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + edge))
        .widthIn(max = 520.dp)
        .fillMaxWidth()
        .padding(horizontal = 20.dp)

/**
 * How many pages to keep composed on each side of the one shown: none in the first frame, then one more with each
 * frame up to [all]. A page composed when it is first needed is composed in the middle of its own slide, which an
 * iPhone 11 cannot do within a frame. The welcome is on screen meanwhile, with only its pattern arriving to hold up.
 */
@Composable
private fun rememberPagesAhead(all: Int): Int {
    var ahead by remember { mutableIntStateOf(0) }
    LaunchedEffect(all) {
        while (ahead < all) {
            withFrameNanos {}
            ahead++
        }
    }
    return ahead
}

/** A reader who asked for less motion gets the next page at once instead of a slide. */
private fun CoroutineScope.goTo(
    pager: PagerState,
    page: Int,
    reduced: Boolean,
) {
    launch { if (reduced) pager.scrollToPage(page) else pager.animateScrollToPage(page) }
}

/** The picture of one feature, its title and two lines under it. Only the words reach screen readers. */
@Composable
private fun FeaturePage(
    step: TourStep,
    verses: Map<Int, String>,
    reduced: Boolean,
) {
    StepColumn(
        arrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            when (step) {
                TourStep.READ -> ReadScene(verses)
                TourStep.STUDY -> StudyScene(verses)
                TourStep.WIRD -> WirdScene()
                TourStep.MEMORIZE -> MemorizeScene(verses)
                TourStep.LISTEN -> ListenScene(verses, reduced)
                TourStep.WELCOME, TourStep.SETUP -> Unit
            }
        }
        StepWords(step)
    }
}

/** The title of a step and the two lines under it. */
@Composable
private fun StepWords(step: TourStep) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        step.title?.let {
            Text(
                stringResource(it),
                Modifier.semantics { heading() },
                style =
                    if (step == TourStep.WELCOME) {
                        MaterialTheme.typography.headlineLargeEmphasized
                    } else {
                        MaterialTheme.typography.headlineMediumEmphasized
                    },
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
        }
        step.body?.let {
            Text(
                stringResource(it),
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.7.em),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun buttonLabel(
    page: Int,
    last: Int,
    replay: Boolean,
): StringResource =
    when {
        page == 0 -> Res.string.tour_begin
        page != last -> Res.string.tour_next
        replay -> Res.string.tour_done
        else -> Res.string.tour_start
    }

/**
 * The back button on the right, from the second page on (and on the first of a replay, back to Settings), and
 * «تخطَّ» on the left until the setup page.
 */
@Composable
private fun TourTop(
    page: Int,
    replay: Boolean,
    onBack: () -> Unit,
    onSkip: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (page > 0 || replay) {
            FilledTonalIconButton(
                onClick = onBack,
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
                    stringResource(if (page == 0) Res.string.action_back else Res.string.tour_previous),
                    Modifier.mirroredInRtl(),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        if (page < TourStep.SETUP.ordinal) {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.heightIn(min = 48.dp),
                // The welcome's pattern runs under it.
                colors =
                    ButtonDefaults.textButtonColors(
                        containerColor = if (page == 0) MaterialTheme.colorScheme.background else Color.Transparent,
                    ),
            ) {
                Text(
                    stringResource(Res.string.tour_skip),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * One dot per page; the current one is three times as wide, so the place shows without relying on colour. Screen
 * readers get the position as a progress value, and hear the new page's name and place when a page settles: the
 * focus stays on «التالي», which does not change.
 */
@Composable
private fun PageDots(
    index: Int,
    steps: List<TourStep>,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val count = steps.size
    val title = (steps[index].title ?: Res.string.tour_setup).let { stringResource(it) }
    val position =
        stringResource(Res.string.tour_progress, (index + 1).toArabicIndicDigits(), count.toArabicIndicDigits())
    val announcement = stringResource(Res.string.tour_progress_named, position, title)
    Row(
        Modifier.fillMaxWidth().padding(top = 20.dp).clearAndSetSemantics {
            progressBarRangeInfo = ProgressBarRangeInfo((index + 1).toFloat(), 1f..count.toFloat(), count - 2)
            stateDescription = announcement
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        repeat(count) { dot ->
            val width by animateDpAsState(if (dot == index) 24.dp else 8.dp, motion.defaultSpatialSpec())
            val color by animateColorAsState(
                if (dot == index) colors.primary else colors.surfaceDim,
                motion.defaultEffectsSpec(),
            )
            Spacer(Modifier.width(width).height(8.dp).background(color, CircleShape))
        }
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
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp).heightIn(min = height),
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
