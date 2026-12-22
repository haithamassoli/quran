package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_index
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.ic_visibility
import com.haithamassoli.aywabayan.ui.resources.ic_visibility_off
import com.haithamassoli.aywabayan.ui.resources.practice_exit
import com.haithamassoli.aywabayan.ui.resources.practice_index
import com.haithamassoli.aywabayan.ui.resources.practice_page
import com.haithamassoli.aywabayan.ui.resources.practice_show_page
import com.haithamassoli.aywabayan.ui.resources.practice_title
import org.jetbrains.compose.resources.DrawableResource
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
    // The settings screen can change the default colour or the stepping while a page is open.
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
 * starts and ends; the top grows with the text size, as its title does.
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

/** Above the page the top row, below it the step row and the bar, or the card of a take. */
@Composable
private fun rowsPadding(
    practice: Memorization,
    top: Dp,
    bottom: Dp,
): PaddingValues {
    val controls = StepRowHeight + PracticeRowGap + DockHeight
    val reciting = practice.recitation.active
    return PaddingValues(
        top = top + practiceTopHeight(),
        bottom =
            bottom + (if (reciting) maxOf(controls, recitationCardHeight()) else controls) +
                FloatingBarMargin + PracticeRowGap,
    )
}

/** The top row's height: 56dp, or its title and padding when the text size makes them taller. */
@Composable
private fun practiceTopHeight(): Dp {
    val line =
        with(LocalDensity.current) {
            MaterialTheme.typography.titleSmallEmphasized.lineHeight
                .toDp()
        }
    return maxOf(PracticeTopHeight, line + PracticeTopPadding * 2)
}

/**
 * The slim row over the page while memorizing, in place of the reader's top bar: ✕ on the right leaves the mode, the
 * surah and page in the middle, then the eye that shows or covers the whole page and the index on the left. How
 * much of the page shows needs no caption: the page shows it.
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
            .padding(horizontal = 4.dp, vertical = PracticeTopPadding),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A take owns the microphone and the page until the card under the page cancels or finishes it: leaving
        // the mode, opening the index or covering the page here would throw the take away without a word.
        val free = !practice.recitation.active
        TopIcon(Res.drawable.ic_study_close, stringResource(Res.string.practice_exit), free, exits.exit)
        PageTitle(practice, Modifier.weight(1f))
        WholePageToggle(practice, free)
        TopIcon(Res.drawable.ic_index, stringResource(Res.string.practice_index), free, exits.openIndex)
    }
}

@Composable
private fun TopIcon(
    icon: DrawableResource,
    name: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    LabelledOnLongPress(name) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(painterResource(icon), name, tint = if (enabled) colors.secondaryText else colors.tertiaryText)
        }
    }
}

/**
 * The eye: on, tinted and open, while every word of the page shows. A tap covers the whole page, or shows it all
 * from any other state ([Memorization.toggleWholePage]); it takes the place of «أظهر الصفحة كاملة» and «أخفِ الصفحة
 * كاملة» in the tools. A screen reader says its one name with on or off.
 */
@Composable
private fun WholePageToggle(
    practice: Memorization,
    enabled: Boolean,
) {
    val name = stringResource(Res.string.practice_show_page)
    val shown = practice.wholePageShown
    val scheme = MaterialTheme.colorScheme
    LabelledOnLongPress(name) {
        FilledTonalIconToggleButton(
            checked = shown,
            onCheckedChange = { practice.toggleWholePage() },
            enabled = enabled && practice.words.isNotEmpty(),
            shapes = IconButtonDefaults.toggleableShapes(),
            colors =
                IconButtonDefaults.filledTonalIconToggleButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = AyWaBayanThemeTokens.colors.secondaryText,
                    checkedContainerColor = scheme.primaryContainer,
                    checkedContentColor = scheme.onPrimaryContainer,
                ),
            // The name sits on the toggle, not on its icon: on iOS a named icon is a second element after the switch.
            modifier = Modifier.size(48.dp).semantics { contentDescription = name },
        ) {
            Icon(painterResource(if (shown) Res.drawable.ic_visibility else Res.drawable.ic_visibility_off), null)
        }
    }
}

/** «الكهف · الصفحة ٣٠٠», on one line. */
@Composable
private fun PageTitle(
    practice: Memorization,
    modifier: Modifier = Modifier,
) {
    val page = practice.page.toArabicIndicDigits()
    val surah =
        practice.words
            .firstOrNull()
            ?.ayah
            ?.surahInfo
            ?.nameArabic
    Text(
        if (surah == null) {
            stringResource(Res.string.practice_page, page)
        } else {
            stringResource(Res.string.practice_title, surah, page)
        },
        modifier.semantics { heading() },
        color = AyWaBayanThemeTokens.colors.text,
        style = MaterialTheme.typography.titleSmallEmphasized,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * The controls under the page, always shown: they are the tool, not chrome around the page. Two short rows: showing
 * and hiding, then one bar with «سمّع», the page arrows and the tools ([PracticeDock]).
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
            Box(Modifier.fadesIn(BarRise)) { StepRow(practice) }
            PracticeDock(practice, { practice.recitation.recite(engine) }, openTools, navigate)
        }
    }
}

/** How far the controls travel when they take each other's place. */
internal val BarRise = 6.dp
private val PracticeTopHeight = 56.dp
private val PracticeTopPadding = 4.dp
internal val StepRowHeight = 48.dp
internal val PracticeRowGap = 6.dp
internal val MaxPracticeWidth = 640.dp

/** The volume buttons, which step the page while nothing covers it and no take listens. */
@Composable
internal fun PracticeEffects(
    practice: Memorization,
    paused: Boolean,
    covered: Boolean,
    volumeButtons: Boolean,
) {
    val manual = !paused && !covered && practice.recitation.phase == Recitation.Phase.IDLE
    if (volumeButtons && manual) {
        VolumeButtonEffect(practice::step)
    }
}
