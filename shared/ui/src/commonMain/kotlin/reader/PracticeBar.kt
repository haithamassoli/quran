package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_index
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.practice_exit
import com.haithamassoli.aywabayan.ui.resources.practice_finish
import com.haithamassoli.aywabayan.ui.resources.practice_index
import com.haithamassoli.aywabayan.ui.resources.practice_page
import com.haithamassoli.aywabayan.ui.resources.practice_progress_all_few
import com.haithamassoli.aywabayan.ui.resources.practice_progress_all_many
import com.haithamassoli.aywabayan.ui.resources.practice_progress_all_one
import com.haithamassoli.aywabayan.ui.resources.practice_progress_all_two
import com.haithamassoli.aywabayan.ui.resources.practice_progress_few
import com.haithamassoli.aywabayan.ui.resources.practice_progress_many
import com.haithamassoli.aywabayan.ui.resources.practice_progress_none_few
import com.haithamassoli.aywabayan.ui.resources.practice_progress_none_many
import com.haithamassoli.aywabayan.ui.resources.practice_progress_none_one
import com.haithamassoli.aywabayan.ui.resources.practice_progress_none_two
import com.haithamassoli.aywabayan.ui.resources.practice_progress_one
import com.haithamassoli.aywabayan.ui.resources.practice_progress_two
import com.haithamassoli.aywabayan.ui.resources.practice_title
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Never wait for page metadata to enter the mode: even the loading state hides all the words. */
@Composable
internal fun rememberPractice(
    viewModel: ReaderViewModel,
    position: ReaderPosition,
): Memorization {
    val number = position.settledPage + 1
    var page by remember(viewModel, number) { mutableStateOf(viewModel.pages.cached(number)) }
    LaunchedEffect(viewModel, number) {
        if (page == null) page = viewModel.pages.load(number)
    }
    val practice =
        remember(number, page) {
            val words =
                page
                    ?.page
                    ?.lines
                    .orEmpty()
                    .flatMap { line -> line.words.map { it.word } }
            viewModel.practiceSessions.of(number, words)
        }
    val take = practice.recitation
    val ayah = take.destination
    LaunchedEffect(take, ayah, position) {
        if (ayah == null || practice.words.any { it.ayah == ayah }) return@LaunchedEffect
        val target = viewModel.pages.pageOf(ayah) ?: return@LaunchedEffect
        if (take.destination == ayah && target != position.settledPage + 1) {
            viewModel.onJump(target)
            position.jump(target - 1)
        }
    }
    // The settings screen can change the default colour, the pace or the stepping while a page is open.
    LaunchedEffect(practice) { viewModel.practiceChanges.collect(practice::adopt) }
    return practice
}

/** What the memorization controls can open from the reader, which owns the drawer, the settings and the mode. */
internal class PracticeExits(
    val openIndex: () -> Unit,
    val openSettings: () -> Unit,
    val exit: () -> Unit,
)

/**
 * The room the memorization controls take around the page, which shrinks to stay clear of them. Computed, not
 * measured: the page would otherwise be laid out again whenever the recitation card grew for a moment to warn.
 * During a take the bottom keeps room for the card with its warning, so the page changes size only when the take
 * starts and ends; the top grows with the text size, as its two lines do.
 *
 * On two panes the page keeps to the right one, between the fold and the step rail; in the tabletop pose to the
 * upper half, above the fold ([practiceLayout]).
 */
@Composable
internal fun practicePadding(practice: Memorization): PaddingValues {
    val density = LocalDensity.current
    val top = with(density) { WindowInsets.stableStatusBars.getTop(this).toDp() }
    val bottom = with(density) { WindowInsets.stableNavigationBars.getBottom(this).toDp() }
    val shape = LocalWindowShape.current
    return when (val layout = practiceLayout(shape)) {
        is PracticeLayout.Panes -> {
            val page = layout.page(shape.size.width, railEdges().right)
            PaddingValues.Absolute(
                left = page.start,
                top = top + FloatingBarMargin,
                right = shape.size.width - page.endInclusive,
                bottom = bottom + FloatingBarMargin,
            )
        }

        is PracticeLayout.Tabletop -> {
            PaddingValues(top = top, bottom = shape.size.height - layout.pageEnd)
        }

        PracticeLayout.Rows -> {
            rowsPadding(practice, top, bottom)
        }
    }
}

/** Above the page the top row, below it the step row and the toolbar, or the card of a take. */
@Composable
private fun rowsPadding(
    practice: Memorization,
    top: Dp,
    bottom: Dp,
): PaddingValues {
    val controls = StepRowHeight + PracticeRowGap + ReciteButtonSize
    val reciting = practice.recitation.active
    return PaddingValues(
        top = top + practiceTopHeight(),
        bottom =
            bottom + (if (reciting) maxOf(controls, recitationCardHeight()) else controls) +
                FloatingBarMargin + PracticeRowGap,
    )
}

/** The top row's height: 56dp, or its caption's two lines when the text size makes them taller. */
@Composable
private fun practiceTopHeight(): Dp {
    val typography = MaterialTheme.typography
    val lines =
        with(LocalDensity.current) {
            (typography.titleSmallEmphasized.lineHeight.toDp() + typography.bodySmall.lineHeight.toDp())
        }
    return maxOf(PracticeTopHeight, lines + PracticeTopPadding * 2)
}

/**
 * The slim row over the page while memorizing, in place of the reader's top bar: «إنهاء» on the right leaves the
 * mode, the surah and page in the middle with how many ayahs are showing, and the index on the left.
 */
@Composable
internal fun PracticeTopRow(
    practice: Memorization,
    exits: PracticeExits,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .consumeTaps()
            .windowInsetsPadding(WindowInsets.stableStatusBars)
            .height(practiceTopHeight())
            .padding(horizontal = 12.dp, vertical = PracticeTopPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val exitLabel = stringResource(Res.string.practice_exit)
        // A take owns the microphone and the page until the card under the page cancels or finishes it: leaving
        // the mode or opening the index here would throw the take away without a word.
        val free = !practice.recitation.active
        FilledTonalButton(
            onClick = exits.exit,
            enabled = free,
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(start = 12.dp, end = 14.dp),
            // The visible «إنهاء» is the start of what a screen reader says, «إنهاء وضع الحفظ».
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = exitLabel },
        ) {
            Icon(painterResource(Res.drawable.ic_study_close), null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                stringResource(Res.string.practice_finish),
                Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
        }
        PageCaption(practice, Modifier.weight(1f))
        FilledTonalIconButton(
            onClick = exits.openIndex,
            enabled = free,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(painterResource(Res.drawable.ic_index), stringResource(Res.string.practice_index))
        }
    }
}

/**
 * «الكهف · الصفحة ٣٠٠» over «ظاهر ٣ من ٨ آيات», «٨ آيات مخفية» before any is shown or «ظهرت الآيات كلها», which a
 * screen reader says again each time it changes.
 */
@Composable
private fun PageCaption(
    practice: Memorization,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val page = practice.page.toArabicIndicDigits()
    val surah =
        practice.words
            .firstOrNull()
            ?.ayah
            ?.surahInfo
            ?.nameArabic
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (surah == null) {
                stringResource(Res.string.practice_page, page)
            } else {
                stringResource(Res.string.practice_title, surah, page)
            },
            color = colors.tint,
            style = MaterialTheme.typography.titleSmallEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val total = practice.ayahCount
        if (total > 0) {
            val count = total.toArabicIndicDigits()
            Text(
                when (practice.revealProgress) {
                    RevealProgress.NONE -> {
                        countString(total, ProgressNoneForms, count)
                    }

                    RevealProgress.ALL -> {
                        countString(total, ProgressAllForms)
                    }

                    RevealProgress.SOME -> {
                        countString(total, ProgressForms, practice.revealedAyahs.size.toArabicIndicDigits(), count)
                    }
                },
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = colors.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The controls under the page, always shown: they are the tool, not chrome around the page. Two rows: showing and
 * hiding (or, while the words reveal themselves, their pace), then a floating toolbar beside the «سمّع» button.
 * While the microphone listens, a card with the take's status takes their place. What they open and what runs
 * behind them belong to [PracticeChrome], which keeps them while the window changes shape.
 */
@Composable
internal fun PracticeBar(
    practice: Memorization,
    engine: Reciter,
    openTools: () -> Unit,
    navigate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .widthIn(max = MaxPracticeWidth)
            .fillMaxWidth()
            .consumeTaps()
            .windowInsetsPadding(WindowInsets.stableNavigationBars)
            .padding(start = FloatingBarMargin, end = FloatingBarMargin, bottom = FloatingBarMargin),
        verticalArrangement = Arrangement.spacedBy(PracticeRowGap),
    ) {
        if (practice.recitation.active) {
            Box(Modifier.fadesIn(BarRise)) { RecitationCard(practice.recitation) }
        } else {
            Box(Modifier.fadesIn(BarRise)) {
                if (practice.playing) PaceRow(practice) else StepRow(practice)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PracticeToolbar(practice, openTools, navigate, Modifier.weight(1f))
                ReciteButton(practice.words.isNotEmpty()) { practice.recitation.recite(engine) }
            }
        }
    }
}

/** How far the controls travel when they take each other's place. */
internal val BarRise = 6.dp
private val PracticeTopHeight = 56.dp
private val PracticeTopPadding = 4.dp
internal val StepRowHeight = 56.dp
internal val PracticeRowGap = 8.dp
internal val ReciteButtonSize = 72.dp
internal val MaxPracticeWidth = 640.dp
private const val MILLIS_PER_TENTH = 100L

/** The automatic reveal and the volume buttons, which wait while something covers the page or a take listens. */
@Composable
internal fun PracticeEffects(
    practice: Memorization,
    paused: Boolean,
    covered: Boolean,
    volumeButtons: Boolean,
) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle == Lifecycle.State.RESUMED
    val manual = !paused && !covered && practice.recitation.phase == Recitation.Phase.IDLE
    if (volumeButtons && manual) {
        VolumeButtonEffect(practice::step)
    }
    LaunchedEffect(practice, practice.playing, resumed, paused, covered) {
        if (resumed && !paused && !covered) {
            while (practice.playing) {
                delay(practice.options.tenths * MILLIS_PER_TENTH)
                practice.advance()
            }
        }
    }
}

private val ProgressForms =
    CountForms(
        one = Res.string.practice_progress_one,
        two = Res.string.practice_progress_two,
        few = Res.string.practice_progress_few,
        many = Res.string.practice_progress_many,
    )

private val ProgressNoneForms =
    CountForms(
        one = Res.string.practice_progress_none_one,
        two = Res.string.practice_progress_none_two,
        few = Res.string.practice_progress_none_few,
        many = Res.string.practice_progress_none_many,
    )

private val ProgressAllForms =
    CountForms(
        one = Res.string.practice_progress_all_one,
        two = Res.string.practice_progress_all_two,
        few = Res.string.practice_progress_all_few,
        many = Res.string.practice_progress_all_many,
    )
