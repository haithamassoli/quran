package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_more_horiz
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_tools
import com.haithamassoli.aywabayan.ui.resources.practice_more
import com.haithamassoli.aywabayan.ui.resources.practice_next_ayah
import com.haithamassoli.aywabayan.ui.resources.practice_next_page
import com.haithamassoli.aywabayan.ui.resources.practice_next_word
import com.haithamassoli.aywabayan.ui.resources.practice_page
import com.haithamassoli.aywabayan.ui.resources.practice_tools
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The memorization on a phone held upright ([PracticeLayout.Rows]), where the page is as large as in reading.
 *
 * What recalling needs stays in one slim bar under the page: «سمّع», ＋, − and «⋯». Unlike the reader's toolbar it
 * never hides, since a tap on the page is a hint here and could not bring it back. The rest floats over the page and
 * leaves it its size, as the reader's bars do: ✕, the eye and the index at the top, «الأدوات» and the page arrows over
 * the bar. «⋯» or a tap off the text brings it; going on with the page sends it away.
 *
 * While a take listens nothing is left but its own bar ([RecitationBar]), as high as the slim one.
 */
@Composable
internal fun BoxScope.PracticeOverPage(
    practice: Memorization,
    exits: PracticeExits,
    engine: Reciter,
    controls: PracticeControls,
    openTools: () -> Unit,
    navigate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reciting = practice.recitation.active
    val shown = controls.shown && !reciting
    HideWhileRecalling(practice, reciting, controls.hide)
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = shown,
        modifier = Modifier.align(Alignment.TopCenter),
        enter = slideInVertically(motion.defaultSpatialSpec()) { -it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.defaultSpatialSpec()) { -it } + fadeOut(motion.defaultEffectsSpec()),
    ) {
        PracticeTopRow(practice, exits, Modifier.background(AyWaBayanThemeTokens.colors.quranBars))
    }
    Column(
        modifier
            .align(Alignment.BottomCenter)
            .widthIn(max = MaxPracticeWidth)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.stableNavigationBars)
            .padding(start = FloatingBarMargin, end = FloatingBarMargin, bottom = FloatingBarMargin),
        verticalArrangement = Arrangement.spacedBy(PracticeRowGap),
    ) {
        AnimatedVisibility(
            visible = shown,
            enter = slideInVertically(motion.defaultSpatialSpec()) { it / 2 } + fadeIn(motion.defaultEffectsSpec()),
            exit = slideOutVertically(motion.defaultSpatialSpec()) { it / 2 } + fadeOut(motion.fastEffectsSpec()),
        ) {
            PageRow(practice, openTools, navigate)
        }
        if (reciting) {
            RecitationBar(practice.recitation, Modifier.fadesIn(BarRise))
        } else {
            RecallBar(practice, engine, controls, navigate, Modifier.fadesIn(BarRise))
        }
    }
}

/** The controls over the page leave as soon as the reader goes on recalling, or recites. */
@Composable
private fun HideWhileRecalling(
    practice: Memorization,
    reciting: Boolean,
    hide: () -> Unit,
) {
    val hideNow by rememberUpdatedState(hide)
    LaunchedEffect(practice) { snapshotFlow { practice.recalls }.drop(1).collect { hideNow() } }
    LaunchedEffect(reciting) { if (reciting) hideNow() }
}

/** The look the bar, a take's bar and the row over them share. */
@Composable
internal fun Modifier.practiceBar(height: Dp): Modifier =
    fillMaxWidth()
        .height(height)
        .shadow(ToolbarElevation, ToolbarShape)
        .background(AyWaBayanThemeTokens.colors.quranBars, ToolbarShape)
        .consumeTaps()
        .padding(horizontal = PracticeBarPadding)

/**
 * The height of the slim bar and of a take's bar: 56 dp, or the two lines of a take's status when the text size makes
 * them taller. The page keeps this much room under it ([practicePadding]).
 */
@Composable
internal fun practiceBarHeight(): Dp {
    val line =
        with(LocalDensity.current) {
            MaterialTheme.typography.titleSmallEmphasized.lineHeight
                .toDp()
        }
    return maxOf(BarHeight, line * 2 + PracticeBarPadding * 2)
}

/** «سمّع», ＋, − and «⋯». */
@Composable
private fun RecallBar(
    practice: Memorization,
    engine: Reciter,
    controls: PracticeControls,
    navigate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val compact = LocalDensity.current.fontScale > COMPACT_FONT_SCALE
    Row(
        modifier.practiceBar(practiceBarHeight()).semantics { isTraversalGroup = true },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReciteButton(practice.words.isNotEmpty(), compact) { practice.recitation.recite(engine) }
        ForwardButton(practice, navigate, Modifier.weight(1f).height(RecallButtonHeight))
        StepButton(
            practice,
            show = false,
            label = null,
            shape = CircleShape,
            Modifier.size(RecallButtonHeight),
            container = scheme.surfaceContainerHigh,
            ink = scheme.onSurfaceVariant,
        )
        MoreButton(controls)
    }
}

/**
 * ＋ «الآية التالية», until the whole page shows and it has nothing left to show: then «الصفحة التالية», so the reader
 * goes on without the controls. The change waits a moment, or quick taps through the last words would turn the page.
 */
@Composable
private fun ForwardButton(
    practice: Memorization,
    navigate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val done = practice.wholePageShown && practice.page < Mushaf.PAGE_COUNT
    var turns by remember(practice) { mutableStateOf(false) }
    LaunchedEffect(practice, done) {
        if (done) delay(TURN_DELAY_MILLIS)
        turns = done
    }
    if (turns) {
        Row(
            modifier
                .clip(CircleShape)
                .background(scheme.primaryContainer)
                .clickable(role = Role.Button) { navigate(practice.page + 1) }
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val name = stringResource(Res.string.practice_next_page)
            FittedLabel(name, scheme.onPrimaryContainer, Modifier.weight(1f, fill = false))
            Icon(
                painterResource(Res.drawable.ic_study_chevron),
                name,
                Modifier.size(18.dp).mirroredInRtl(),
                tint = scheme.onPrimaryContainer,
            )
        }
    } else {
        StepButton(
            practice,
            show = true,
            label = if (practice.options.byWord) Res.string.practice_next_word else Res.string.practice_next_ayah,
            shape = CircleShape,
            modifier,
            container = scheme.primaryContainer,
            ink = scheme.onPrimaryContainer,
        )
    }
}

/** «⋯» brings the controls over the page and, tinted, sends them away. No ✕: the one at the top leaves the mode. */
@Composable
private fun MoreButton(controls: PracticeControls) {
    val name = stringResource(Res.string.practice_more)
    val scheme = MaterialTheme.colorScheme
    LabelledOnLongPress(name) {
        FilledTonalIconToggleButton(
            checked = controls.shown,
            onCheckedChange = { controls.toggle() },
            shapes = IconButtonDefaults.toggleableShapes(),
            colors =
                IconButtonDefaults.filledTonalIconToggleButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = AyWaBayanThemeTokens.colors.text,
                    checkedContainerColor = scheme.primaryContainer,
                    checkedContentColor = scheme.onPrimaryContainer,
                ),
            modifier = Modifier.size(RecallButtonHeight).semantics { contentDescription = name },
        ) {
            Icon(painterResource(Res.drawable.ic_more_horiz), null)
        }
    }
}

/** «الأدوات», and the page between its arrows: the row covers the number the page prints. */
@Composable
private fun PageRow(
    practice: Memorization,
    openTools: () -> Unit,
    navigate: (Int) -> Unit,
) {
    Row(
        Modifier.practiceBar(practiceBarHeight()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(onClick = openTools, shapes = ButtonDefaults.shapes()) {
            Icon(painterResource(Res.drawable.ic_tools), null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.practice_tools), maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        TurnPage(next = false, enabled = practice.page > 1) { navigate(practice.page - 1) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Text(
                stringResource(Res.string.practice_page, practice.page.toArabicIndicDigits()),
                color = AyWaBayanThemeTokens.colors.text,
                style = MaterialTheme.typography.labelLargeEmphasized,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        TurnPage(next = true, enabled = practice.page < Mushaf.PAGE_COUNT) { navigate(practice.page + 1) }
    }
}

private val PracticeBarPadding = 4.dp
private val RecallButtonHeight = 48.dp

/** Longer than between two taps in a row, short enough to be there when the reader looks for it. */
private const val TURN_DELAY_MILLIS = 600L
