package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_auto_reveal
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_reader_index
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.ic_tools
import com.haithamassoli.aywabayan.ui.resources.practice_auto
import com.haithamassoli.aywabayan.ui.resources.practice_auto_short
import com.haithamassoli.aywabayan.ui.resources.practice_exit
import com.haithamassoli.aywabayan.ui.resources.practice_faster
import com.haithamassoli.aywabayan.ui.resources.practice_finish
import com.haithamassoli.aywabayan.ui.resources.practice_hide
import com.haithamassoli.aywabayan.ui.resources.practice_hide_page
import com.haithamassoli.aywabayan.ui.resources.practice_hide_short
import com.haithamassoli.aywabayan.ui.resources.practice_hide_word
import com.haithamassoli.aywabayan.ui.resources.practice_index
import com.haithamassoli.aywabayan.ui.resources.practice_next_ayah
import com.haithamassoli.aywabayan.ui.resources.practice_next_page
import com.haithamassoli.aywabayan.ui.resources.practice_next_word
import com.haithamassoli.aywabayan.ui.resources.practice_pace_caption
import com.haithamassoli.aywabayan.ui.resources.practice_page
import com.haithamassoli.aywabayan.ui.resources.practice_pause
import com.haithamassoli.aywabayan.ui.resources.practice_pause_short
import com.haithamassoli.aywabayan.ui.resources.practice_previous_page
import com.haithamassoli.aywabayan.ui.resources.practice_progress
import com.haithamassoli.aywabayan.ui.resources.practice_recite_short
import com.haithamassoli.aywabayan.ui.resources.practice_seconds
import com.haithamassoli.aywabayan.ui.resources.practice_show
import com.haithamassoli.aywabayan.ui.resources.practice_show_page
import com.haithamassoli.aywabayan.ui.resources.practice_show_word
import com.haithamassoli.aywabayan.ui.resources.practice_slower
import com.haithamassoli.aywabayan.ui.resources.practice_title
import com.haithamassoli.aywabayan.ui.resources.practice_tools
import com.haithamassoli.aywabayan.ui.resources.practice_unit_ayah
import com.haithamassoli.aywabayan.ui.resources.practice_unit_word
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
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
 * The room the memorization controls take above and below the page, which shrinks to stay clear of them. Fixed
 * heights, not measured ones: the page would otherwise be laid out again whenever the recitation card, taller for a
 * moment while it warns, took the controls' place.
 */
@Composable
internal fun practicePadding(): PaddingValues {
    val density = LocalDensity.current
    val top = with(density) { WindowInsets.stableStatusBars.getTop(this).toDp() }
    val bottom = with(density) { WindowInsets.stableNavigationBars.getBottom(this).toDp() }
    return PaddingValues(
        top = top + PracticeTopHeight,
        bottom = bottom + StepRowHeight + PracticeRowGap + ReciteButtonSize + FloatingBarMargin + PracticeRowGap,
    )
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
            .height(PracticeTopHeight)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val exitLabel = stringResource(Res.string.practice_exit)
        FilledTonalButton(
            onClick = exits.exit,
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
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(painterResource(Res.drawable.ic_reader_index), stringResource(Res.string.practice_index))
        }
    }
}

/** «الكهف · الصفحة ٣٠٠» over «ظاهر ٣ من ٨ آيات», which a screen reader says again each time it changes. */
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
            Text(
                pluralStringResource(
                    Res.plurals.practice_progress,
                    total,
                    practice.revealedAyahs.size.toArabicIndicDigits(),
                    total.toArabicIndicDigits(),
                ),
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
 * While the microphone listens, a card with the take's status takes their place.
 */
@Composable
internal fun PracticeBar(
    practice: Memorization,
    paused: Boolean,
    volumeButtons: Boolean,
    navigate: (Int) -> Unit,
    exits: PracticeExits,
    modifier: Modifier = Modifier,
) {
    val engine = rememberReciter()
    RecitationDialogs(practice.recitation, engine)
    var tool by remember { mutableStateOf<PracticeTool?>(null) }
    var marks by remember { mutableStateOf(false) }
    PracticeEffects(practice, paused, marks || tool != null || practice.covered, volumeButtons)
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
                PracticeToolbar(practice, { tool = PracticeTool.MENU }, navigate, Modifier.weight(1f))
                ReciteButton(practice.words.isNotEmpty()) { practice.recitation.recite(engine) }
            }
        }
    }
    practice.comparison?.let { SimilarSheet(practice) }
    if (marks) MarksSheet(practice, navigate, review = { tool = PracticeTool.REVIEW }) { marks = false }
    tool?.let { current ->
        val actions =
            ToolActions(
                marks = { marks = true },
                reciteRange = { if (practice.words.isNotEmpty()) practice.recitation.choose() },
                settings = exits.openSettings,
                exit = exits.exit,
            )
        PracticeTools(practice, current, { tool = it }, navigate, engine, actions)
    }
}

/** How far the controls travel when they take each other's place. */
private val BarRise = 6.dp
private val PracticeTopHeight = 56.dp
internal val StepRowHeight = 56.dp
private val PracticeRowGap = 8.dp
internal val ReciteButtonSize = 72.dp
private val MaxPracticeWidth = 640.dp
private const val MILLIS_PER_TENTH = 100L

@Composable
private fun PracticeEffects(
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
