package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_more_horiz
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.practice_auto
import com.haithamassoli.aywabayan.ui.resources.practice_exit
import com.haithamassoli.aywabayan.ui.resources.practice_faster
import com.haithamassoli.aywabayan.ui.resources.practice_hide
import com.haithamassoli.aywabayan.ui.resources.practice_hide_word
import com.haithamassoli.aywabayan.ui.resources.practice_index
import com.haithamassoli.aywabayan.ui.resources.practice_marks
import com.haithamassoli.aywabayan.ui.resources.practice_more
import com.haithamassoli.aywabayan.ui.resources.practice_next_page
import com.haithamassoli.aywabayan.ui.resources.practice_pause
import com.haithamassoli.aywabayan.ui.resources.practice_previous_page
import com.haithamassoli.aywabayan.ui.resources.practice_reset
import com.haithamassoli.aywabayan.ui.resources.practice_seconds
import com.haithamassoli.aywabayan.ui.resources.practice_settings
import com.haithamassoli.aywabayan.ui.resources.practice_show
import com.haithamassoli.aywabayan.ui.resources.practice_show_word
import com.haithamassoli.aywabayan.ui.resources.practice_slower
import com.haithamassoli.aywabayan.ui.resources.recite
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Never wait for page metadata to enter the mode: even the loading state hides all the words. */
@Composable
internal fun rememberPractice(
    viewModel: ReaderViewModel,
    number: Int,
): Memorization {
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
    // The settings screen can change the default colour, the pace or the stepping while a page is open.
    LaunchedEffect(practice) { viewModel.practiceChanges.collect(practice::adopt) }
    return practice
}

/** What the memorization menu can open from the reader, which owns the drawer, the settings and the mode. */
internal class PracticeExits(
    val openIndex: () -> Unit,
    val openSettings: () -> Unit,
    val exit: () -> Unit,
)

/**
 * The bottom bar of the memorization mode, always shown: it is the tool, not chrome around the page.
 *
 * Laid out from the right: show and hide (the main actions, as filled pills), the microphone, automatic reveal, page
 * arrows and the menu. While the words reveal themselves, the show and hide pills give way to the pace, which the
 * reader can change without stopping.
 */
@Composable
internal fun PracticeBar(
    practice: Memorization,
    paused: Boolean,
    navigate: (Int) -> Unit,
    exits: PracticeExits,
    modifier: Modifier = Modifier,
) {
    RecitationDialogs(practice.recitation)
    var menu by remember { mutableStateOf(false) }
    var marks by remember { mutableStateOf(false) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle == Lifecycle.State.RESUMED
    val covered = menu || marks || practice.choosingColor != null
    LaunchedEffect(practice, practice.playing, resumed, paused, covered) {
        if (resumed && !paused && !covered) {
            while (practice.playing) {
                delay(practice.options.tenths * MILLIS_PER_TENTH)
                practice.advance()
            }
        }
    }
    val colors = AyWaBayanThemeTokens.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.quranSecondaryBackground)
            .consumeTaps()
            .windowInsetsPadding(WindowInsets.stableNavigationBars)
            .height(BarHeight)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (practice.recitation.active) {
            RecitationBar(practice.recitation)
            return@Row
        }
        PracticeActions(practice)
        Row {
            TurnPage(false, practice.page > 1) { navigate(practice.page - 1) }
            TurnPage(true, practice.page < Mushaf.PAGE_COUNT) { navigate(practice.page + 1) }
        }
        Box {
            BarIcon(Res.drawable.ic_more_horiz, Res.string.practice_more) { menu = true }
            PracticeMenu(
                menu,
                close = { menu = false },
                listOf(
                    Res.string.practice_index to exits.openIndex,
                    Res.string.practice_marks to { marks = true },
                    Res.string.practice_reset to { practice.setPageVisible(false) },
                    Res.string.practice_settings to exits.openSettings,
                    Res.string.practice_exit to exits.exit,
                ),
            )
        }
    }
    if (marks) MarksSheet(practice, navigate) { marks = false }
}

/** The step pills yield space to the microphone on narrow screens. */
@Composable
private fun RowScope.PracticeActions(practice: Memorization) {
    if (practice.playing) {
        Pace(practice)
        BarIcon(Res.drawable.ic_pause, Res.string.practice_pause) { practice.playing = false }
    } else {
        StepPills(practice)
        IconButton(onClick = practice.recitation::choose, enabled = practice.words.isNotEmpty()) {
            Icon(
                painterResource(Res.drawable.ic_recite),
                stringResource(Res.string.recite),
                tint = AyWaBayanThemeTokens.colors.tint,
            )
        }
        BarIcon(Res.drawable.ic_study_play, Res.string.practice_auto) { practice.playing = true }
    }
}

/** The interval of the automatic reveal, slower on the right and faster on the left, as the pills were. */
@Composable
private fun Pace(practice: Memorization) {
    val colors = AyWaBayanThemeTokens.colors
    val seconds = secondsLabel(practice.options.tenths)
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { practice.pace(slower = true) }) {
            Text(stringResource(Res.string.practice_slower), color = colors.tint)
        }
        Text(
            stringResource(Res.string.practice_seconds, seconds),
            Modifier.width(PACE_WIDTH).semantics { liveRegion = LiveRegionMode.Polite },
            color = colors.secondaryText,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = { practice.pace(slower = false) }) {
            Text(stringResource(Res.string.practice_faster), color = colors.tint)
        }
    }
}

/** A filled 64 × 40 dp button; holding it applies its action to the whole page. */
@Composable
private fun RowScope.Pill(
    icon: DrawableResource,
    label: StringResource,
    container: Color,
    hold: () -> Unit,
    click: () -> Unit,
) {
    val description = stringResource(label)
    Box(
        Modifier
            .weight(1f, fill = false)
            .size(PillWidth, PillHeight)
            .clip(CircleShape)
            .background(container)
            .combinedClickable(role = Role.Button, onLongClick = hold, onClick = click)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, tint = AyWaBayanThemeTokens.colors.tint)
    }
}

@Composable
private fun BarIcon(
    icon: DrawableResource,
    label: StringResource,
    click: () -> Unit,
) {
    IconButton(onClick = click) {
        Icon(painterResource(icon), stringResource(label), tint = AyWaBayanThemeTokens.colors.tint)
    }
}

/** Show and hide: the next hidden ayah (or word) and the last revealed one; holding them covers the page. */
@Composable
private fun RowScope.StepPills(practice: Memorization) {
    val colors = AyWaBayanThemeTokens.colors
    val byWord = practice.options.byWord
    Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill(
            Res.drawable.ic_add,
            if (byWord) Res.string.practice_show_word else Res.string.practice_show,
            colors.tintHighlight,
            hold = { practice.setPageVisible(true) },
        ) { practice.step(true) }
        Pill(
            Res.drawable.ic_remove,
            if (byWord) Res.string.practice_hide_word else Res.string.practice_hide,
            colors.controlFill,
            hold = { practice.setPageVisible(false) },
        ) { practice.step(false) }
    }
}

@Composable
private fun PracticeMenu(
    open: Boolean,
    close: () -> Unit,
    items: List<Pair<StringResource, () -> Unit>>,
) {
    DropdownMenu(expanded = open, onDismissRequest = close) {
        items.forEach { (label, action) ->
            DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = {
                close()
                action()
            })
        }
    }
}

@Composable
private fun TurnPage(
    next: Boolean,
    enabled: Boolean,
    click: () -> Unit,
) {
    IconButton(onClick = click, enabled = enabled) {
        Icon(
            painterResource(Res.drawable.ic_study_chevron),
            stringResource(if (next) Res.string.practice_next_page else Res.string.practice_previous_page),
            Modifier.mirroredInRtl().rotate(if (next) 0f else HALF_TURN),
            tint = if (enabled) AyWaBayanThemeTokens.colors.tint else AyWaBayanThemeTokens.colors.tertiaryText,
        )
    }
}

private val PillWidth = 64.dp
private val PillHeight = 40.dp
private val PACE_WIDTH = 72.dp
private const val MILLIS_PER_TENTH = 100L
private const val HALF_TURN = 180f
