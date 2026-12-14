package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.graphicsLayer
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
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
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
import com.haithamassoli.aywabayan.ui.resources.recite_range
import com.haithamassoli.aywabayan.ui.resources.similar_title
import com.haithamassoli.aywabayan.ui.resources.tools_title
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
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
    volumeButtons: Boolean,
    navigate: (Int) -> Unit,
    exits: PracticeExits,
    modifier: Modifier = Modifier,
) {
    val engine = rememberReciter()
    RecitationDialogs(practice.recitation, engine)
    var tool by remember { mutableStateOf<PracticeTool?>(null) }
    var menu by remember { mutableStateOf(false) }
    var marks by remember { mutableStateOf(false) }
    PracticeEffects(practice, paused, menu || marks || tool != null || practice.covered, volumeButtons)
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
            Box(Modifier.fadesIn(BarRise)) { RecitationBar(practice.recitation) }
            return@Row
        }
        PracticeActions(practice, { practice.recitation.recite(engine) }, navigate)
        Box {
            BarIcon(Res.drawable.ic_more_horiz, Res.string.practice_more) { menu = true }
            PracticeMenu(
                menu,
                close = { menu = false },
                listOf(
                    Res.string.practice_index to exits.openIndex,
                    Res.string.tools_title to { tool = PracticeTool.MENU },
                    Res.string.recite_range to { if (practice.words.isNotEmpty()) practice.recitation.choose() },
                    Res.string.similar_title to { practice.compare() },
                    Res.string.practice_marks to { marks = true },
                    Res.string.practice_reset to { practice.setPageVisible(false) },
                    Res.string.practice_settings to exits.openSettings,
                    Res.string.practice_exit to exits.exit,
                ),
            )
        }
    }
    practice.comparison?.let { SimilarSheet(practice) }
    if (marks) MarksSheet(practice, navigate, review = { tool = PracticeTool.REVIEW }) { marks = false }
    tool?.let { PracticeTools(practice, it, { tool = it }, navigate, engine) }
}

@Composable
private fun RowScope.PracticeActions(
    practice: Memorization,
    recite: () -> Unit,
    navigate: (Int) -> Unit,
) {
    // Keep the menu pinned and all targets reachable in narrow windows or at large text sizes.
    Row(
        Modifier.weight(1f).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (practice.playing) {
            Box(Modifier.fadesIn(BarRise)) { Pace(practice) }
            BarIcon(Res.drawable.ic_pause, Res.string.practice_pause) { practice.playing = false }
        } else {
            Box(Modifier.fadesIn(BarRise)) { StepPills(practice) }
            IconButton(
                onClick = recite,
                shapes = IconButtonDefaults.shapes(),
                enabled = practice.words.isNotEmpty(),
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            ) {
                Icon(
                    painterResource(Res.drawable.ic_recite),
                    stringResource(Res.string.recite),
                )
            }
            BarIcon(Res.drawable.ic_study_play, Res.string.practice_auto) { practice.playing = true }
        }
        Row {
            TurnPage(false, practice.page > 1) { navigate(practice.page - 1) }
            TurnPage(true, practice.page < Mushaf.PAGE_COUNT) { navigate(practice.page + 1) }
        }
    }
}

/** The interval of the automatic reveal, slower on the right and faster on the left, as the pills were. */
@Composable
private fun Pace(practice: Memorization) {
    val colors = AyWaBayanThemeTokens.colors
    val seconds = secondsLabel(practice.options.tenths)
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = { practice.pace(slower = true) },
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.TextButtonContentPadding,
        ) {
            Text(stringResource(Res.string.practice_slower), color = colors.tint)
        }
        Text(
            stringResource(Res.string.practice_seconds, seconds),
            Modifier.widthIn(min = 40.dp).semantics { liveRegion = LiveRegionMode.Polite },
            color = colors.text,
            style = MaterialTheme.typography.labelLargeEmphasized,
            textAlign = TextAlign.Center,
        )
        TextButton(
            onClick = { practice.pace(slower = false) },
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.TextButtonContentPadding,
        ) {
            Text(stringResource(Res.string.practice_faster), color = colors.tint)
        }
    }
}

/** Keep both click and hold on one target. Material's icon buttons only accept a single click. */
@Composable
private fun StepButton(
    show: Boolean,
    label: StringResource,
    practice: Memorization,
) {
    val description = stringResource(label)
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, MaterialTheme.motionScheme.fastSpatialSpec())
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp, 40.dp)
            .clip(
                if (show) {
                    ButtonGroupDefaults.connectedLeadingButtonShape
                } else {
                    ButtonGroupDefaults.connectedTrailingButtonShape
                },
            ).background(if (show) colors.primary else colors.primaryContainer)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onLongClick = { practice.setPageVisible(show) },
                onClick = { practice.step(show) },
            ).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(if (show) Res.drawable.ic_add else Res.drawable.ic_remove),
            null,
            modifier =
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            tint = if (show) colors.onPrimary else colors.onPrimaryContainer,
        )
    }
}

@Composable
private fun BarIcon(
    icon: DrawableResource,
    label: StringResource,
    click: () -> Unit,
) {
    IconButton(onClick = click, shapes = IconButtonDefaults.shapes()) {
        Icon(painterResource(icon), stringResource(label), tint = AyWaBayanThemeTokens.colors.tint)
    }
}

/** Show and hide: the next hidden ayah (or word) and the last revealed one; holding them covers the page. */
@Composable
private fun StepPills(practice: Memorization) {
    val byWord = practice.options.byWord
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        StepButton(
            show = true,
            label = if (byWord) Res.string.practice_show_word else Res.string.practice_show,
            practice = practice,
        )
        StepButton(
            show = false,
            label = if (byWord) Res.string.practice_hide_word else Res.string.practice_hide,
            practice = practice,
        )
    }
}

@Composable
private fun PracticeMenu(
    open: Boolean,
    close: () -> Unit,
    items: List<Pair<StringResource, () -> Unit>>,
) {
    DropdownMenuPopup(
        expanded = open,
        onDismissRequest = close,
        popupPositionProvider = MenuDefaults.rememberDropdownMenuPopupPositionProvider(MenuAnchorPosition.Above),
        modifier = Modifier.verticalScroll(rememberScrollState()),
    ) {
        DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
            items.forEachIndexed { index, (label, action) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    shape = MenuDefaults.itemShape(index, items.size).shape,
                    onClick = {
                        close()
                        action()
                    },
                )
            }
        }
    }
}

@Composable
private fun TurnPage(
    next: Boolean,
    enabled: Boolean,
    click: () -> Unit,
) {
    IconButton(onClick = click, enabled = enabled, shapes = IconButtonDefaults.shapes()) {
        Icon(
            painterResource(Res.drawable.ic_study_chevron),
            stringResource(if (next) Res.string.practice_next_page else Res.string.practice_previous_page),
            Modifier.mirroredInRtl().rotate(if (next) 0f else HALF_TURN),
            tint = if (enabled) AyWaBayanThemeTokens.colors.tint else AyWaBayanThemeTokens.colors.tertiaryText,
        )
    }
}

/** How far the controls of the bar travel when they take each other's place. */
private val BarRise = 6.dp
private const val PRESSED_SCALE = 0.78f
private const val MILLIS_PER_TENTH = 100L
private const val HALF_TURN = 180f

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
