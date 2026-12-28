package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.edged
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.HifzStep
import com.haithamassoli.aywabayan.ui.hifz.HifzToolCard
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.practice_hide_short
import com.haithamassoli.aywabayan.ui.resources.practice_next_short
import com.haithamassoli.aywabayan.ui.resources.practice_step_label
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.seconds

/**
 * The memorization's controls for the shape of the window ([practiceLayout]), in place of the reader's bars:
 *
 * - [PracticeLayout.Rows]: one slim bar under a page as wide as the window, as on a phone, and the other controls
 *   over the page when they are asked for ([PracticeOverPage]).
 * - [PracticeLayout.Panes]: the page in the right half, and in the left half a panel that holds what the rows and
 *   the tools sheet hold on a phone, laid out at once and large: the top row, «حفظي» with today's portion and the
 *   training cards («تدرّب»), then the step choice and the bar with «سمّع» at its foot. ＋ and − stand in a rail at
 *   the right edge beside the page, under the right thumb ([StepRail]); the sheets open over the panel's half.
 * - [PracticeLayout.Tabletop]: the page above the fold, the top row and the bar below it, centred in the lower half
 *   where the screen rests on the table.
 *
 * What the controls open and what runs behind them (the reciter, the volume buttons, the sheets) live here, above the three layouts, so folding, unfolding or turning the device moves the controls without
 * closing a sheet or stopping a take. On Android the activity is not recreated when the window changes shape
 * (`configChanges` in the app's manifest), so the take goes on there too; which sheet is open is saved besides, for
 * the changes that still recreate it.
 */
@Composable
internal fun BoxScope.PracticeChrome(
    practice: Memorization,
    exits: PracticeExits,
    swapped: Boolean,
    controls: PracticeControls,
    paused: Boolean,
    volumeButtons: Boolean,
    navigate: (Int) -> Unit,
    sheetRequest: PracticeSheetRequest?,
    sheetRequestDone: () -> Unit,
    portion: HifzStep?,
) {
    val engine = rememberReciter()
    RecitationDialogs(practice.recitation, engine)
    val sheets = rememberPracticeSheets()
    if (sheetRequest != null) SheetRequestEffect(sheetRequest, practice, sheets, sheetRequestDone)
    val listen = practice.listen
    PracticeEffects(practice, paused, sheets.open || practice.covered || listen.open, volumeButtons)
    val layout = practiceLayout(LocalWindowShape.current)
    val enter = if (swapped) Modifier.fadesIn() else Modifier
    val rise = if (swapped) Modifier.fadesIn(BarHeight / 2) else Modifier
    val openTools = { sheets.tool = PracticeTool.MENU }
    if (listen.open) {
        ListenChrome(practice, layout, navigate) { heard ->
            val lesson = portion?.passage
            if (lesson == null) {
                listen.leave()
            } else {
                // Heard for the lesson of today, wherever it led: back to it, now hidden, to recite it.
                portion.learned()
                listen.close(practice)
            }
            practice.recitation.recite(engine, lesson ?: heard, follow = true)
        }
        return
    }
    when (layout) {
        PracticeLayout.Rows -> {
            if (portion == null) {
                PracticeOverPage(practice, exits, engine, controls, openTools, navigate, rise)
            } else {
                PortionOverPage(practice, portion, portionActions(portion, practice, engine, sheets), rise)
            }
        }

        is PracticeLayout.Panes -> {
            PracticePanel(
                practice,
                layout.panel(railEdges().left),
                exits,
                engine,
                sheets,
                navigate,
                withTools = !layout.compact,
                portion = portion,
                modifier = enter,
            )
            StepRail(practice, rise)
        }

        is PracticeLayout.Tabletop -> {
            PracticeBelowFold(layout, rise) {
                if (portion == null) {
                    PracticeTopRow(practice, exits, Modifier.widthIn(max = MaxPracticeWidth))
                    PracticeBar(practice, engine, openTools, navigate)
                } else {
                    PortionColumn(
                        practice,
                        portion,
                        portionActions(portion, practice, engine, sheets),
                        Modifier.widthIn(max = MaxPracticeWidth).padding(horizontal = FloatingBarMargin),
                    )
                }
            }
        }
    }
    // The sheets themselves keep to the panel's half ([practiceSheetPlace]); the compact panel of a phone on its side
    // leaves the tools to their sheet, which then shows all of them.
    val besidePanel = layout is PracticeLayout.Panes && !layout.compact
    PracticeSheets(practice, sheets, engine, navigate, exits, besidePanel, lesson = portion?.passage)
}

@Composable
private fun SheetRequestEffect(
    request: PracticeSheetRequest,
    practice: Memorization,
    sheets: PracticeSheetState,
    done: () -> Unit,
) {
    // What an icon shortcut asked for, in place of whatever sheet or dialog was open: one would cover where it leads.
    // A take in progress is not thrown away; leaving the app for the home screen stops it, or the reader wants it to go on.
    val shown by rememberUpdatedState(practice)
    val requestDone by rememberUpdatedState(done)
    LaunchedEffect(request) {
        sheets.marks = false
        sheets.tool = request.tool
        practice.comparison = null
        practice.choosingColor = null
        practice.listen.leave()
        if (!practice.recitation.active) practice.recitation.close()
        // The page of the ayah may still be on its way, and each page is an exercise of its own.
        request.compare?.let { ayah ->
            withTimeoutOrNull(PageWait) { snapshotFlow { shown }.first { page -> page.words.any { it.ayah == ayah } } }
                ?.compare(ayah)
        }
        requestDone()
    }
}

/** Which of the mode's sheets is open: the tools sheet or one it opened, and the marked words. */
@Stable
internal class PracticeSheetState(
    private val toolName: MutableState<String?>,
    marks: MutableState<Boolean>,
) {
    var tool: PracticeTool?
        get() = toolName.value?.let { name -> PracticeTool.entries.firstOrNull { it.name == name } }
        set(value) {
            toolName.value = value?.name
        }

    var marks by marks

    val open: Boolean get() = marks || tool != null
}

/** Saved by name, which a bundle keeps on every platform, and which survives a tool renamed in a later version. */
@Composable
private fun rememberPracticeSheets(): PracticeSheetState {
    val tool = rememberSaveable { mutableStateOf<String?>(null) }
    val marks = rememberSaveable { mutableStateOf(false) }
    return remember { PracticeSheetState(tool, marks) }
}

@Composable
private fun PracticeSheets(
    practice: Memorization,
    sheets: PracticeSheetState,
    engine: Reciter,
    navigate: (Int) -> Unit,
    exits: PracticeExits,
    besidePanel: Boolean,
    lesson: Passage?,
) {
    practice.comparison?.let { PracticeSimilarSheet(practice, it) }
    if (sheets.marks) {
        MarksSheet(practice, navigate, review = { sheets.tool = PracticeTool.REVIEW }) { sheets.marks = false }
    }
    val close = { sheets.tool = null }
    val recite: (Passage) -> Unit = { practice.recitation.recite(engine, it, follow = true) }
    when (sheets.tool) {
        null -> {}

        PracticeTool.MENU -> {
            ToolsSheet(practice, sheets, exits, besidePanel)
        }

        PracticeTool.REVIEW -> {
            Drill(practice, close, recite)
        }

        PracticeTool.REPORTS -> {
            SavedReports(practice, close)
        }

        PracticeTool.LISTEN -> {
            // Not a sheet: it takes the page itself and the place of all the controls ([ListenChrome]). A page that is
            // still loading has no passage to begin with.
            LaunchedEffect(practice) {
                if (practice.words.isEmpty()) return@LaunchedEffect
                close()
                practice.listen.begin(practice, lesson)
            }
        }
    }
}

/** «تسميع مقطع»: the passage picker of a take, once the page's words are there. */
internal fun Memorization.reciteRange() {
    if (words.isNotEmpty()) recitation.choose()
}

/**
 * The left half of two panes. Its top row and its foot stay in place; between them today's plan and the training
 * cards scroll when a large text size makes them taller than the room left. While a take listens, its card takes
 * the place of the step choice and the bar, as it does under the page of a phone.
 *
 * @param span the panel's left and right sides, from the window's left edge.
 * @param withTools today's plan and the training cards between the top row and the foot. A phone on its side has
 *   no room for them there, about a hundred dp; «الأدوات» in the bar opens them in their sheet, and the foot
 *   keeps to the bottom, under the thumb.
 */
@Composable
private fun BoxScope.PracticePanel(
    practice: Memorization,
    span: ClosedRange<Dp>,
    exits: PracticeExits,
    engine: Reciter,
    sheets: PracticeSheetState,
    navigate: (Int) -> Unit,
    withTools: Boolean,
    portion: HifzStep?,
    modifier: Modifier = Modifier,
) {
    PanelBesidePage(span, modifier) {
        if (portion != null) {
            val actions = portionActions(portion, practice, engine, sheets)
            PortionColumn(practice, portion, actions, Modifier.weight(1f).verticalScroll(rememberScrollState()))
            return@PanelBesidePage
        }
        PracticeTopRow(practice, exits)
        if (withTools) PanelTools(practice, sheets, exits, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
        if (practice.recitation.active) {
            Box(Modifier.fadesIn(BarRise)) { RecitationCard(practice.recitation) }
        } else {
            Box(Modifier.fadesIn(BarRise)) { StepChoice(practice) }
            PracticeDock(
                practice,
                { practice.recitation.recite(engine) },
                { sheets.tool = PracticeTool.MENU },
                navigate,
            )
        }
    }
}

/** The panel itself, over the left half of two panes, for the controls of the exercise or of «استمع وردّد». */
@Composable
internal fun BoxScope.PanelBesidePage(
    span: ClosedRange<Dp>,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val edges = railEdges()
    val colors = AyWaBayanThemeTokens.colors
    // On the white background the bars are as white as the cards the panel holds.
    val ground = if (colors.edgeStroke == null) colors.quranBars else colors.groupedBackground
    Column(
        modifier
            .align(AbsoluteAlignment.TopLeft)
            .absolutePadding(left = span.start, top = edges.top + PanelMargin, bottom = edges.bottom + PanelMargin)
            .width(span.endInclusive - span.start)
            .fillMaxHeight()
            .background(ground, PanelShape)
            .edged(PanelShape)
            .consumeTaps()
            // The panel keeps clear of the system bars itself; the rows it shares with a phone pad for them there.
            .consumeWindowInsets(WindowInsets.stableStatusBars.union(WindowInsets.stableNavigationBars))
            .padding(PanelPadding),
        verticalArrangement = Arrangement.spacedBy(PanelGap),
        content = content,
    )
}

/** What the tools sheet opens with on a phone, «حفظي» and «تدرّب», in the panel itself. */
@Composable
private fun PanelTools(
    practice: Memorization,
    sheets: PracticeSheetState,
    exits: PracticeExits,
    modifier: Modifier = Modifier,
) {
    val options = practice.options
    val weak = remember(options) { practice.weakSpots().size }
    // A take owns the microphone and the page until its card cancels or finishes it, as under the page of a phone,
    // where the bar that opens these gives way to the card: «تسميع مقطع» would replace the take with its picker.
    val free = !practice.recitation.active
    Column(
        modifier.verticalScroll(rememberScrollState()).alpha(if (free) 1f else BUSY_TOOLS_ALPHA),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HifzToolCard(enabled = free, open = { exits.openHifz(false) })
        TrainSection(
            weak,
            { sheets.tool = it },
            practice::reciteRange,
            test = { exits.openHifz(true) },
            enabled = free,
        )
    }
}

/** «خطوة الإظهار» beside the آية/كلمة choice: ＋ and − are in the rail, so the choice needs its own name here. */
@Composable
private fun StepChoice(practice: Memorization) {
    Row(
        Modifier.fillMaxWidth().height(StepRowHeight).padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.practice_step_label),
            Modifier.weight(1f),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
        )
        StepUnit(practice)
    }
}

/**
 * ＋ over −, in a rail at the right edge beside the page of two panes, where the right thumb rests ([railBand]): the
 * buttons used most while memorizing, at the hand that holds that half. ＋ is the taller, as the wider in the step
 * row of a phone. While a take listens, the rail slides away, as the step row gives way to the take's card.
 */
@Composable
private fun BoxScope.StepRail(
    practice: Memorization,
    modifier: Modifier = Modifier,
) {
    val edges = railEdges()
    val height = LocalWindowShape.current.size.height
    val band =
        railBand(height, edges.top + FloatingBarMargin, height - edges.bottom - FloatingBarMargin, StepRailHeight)
    RailVisibility(
        visible = !practice.recitation.active,
        fromLeft = false,
        modifier
            .align(AbsoluteAlignment.TopRight)
            .absolutePadding(top = band.top, right = edges.right + StepRailMargin)
            .height(band.height)
            .wrapContentHeight(if (band.anchored) Alignment.Bottom else Alignment.CenterVertically),
    ) {
        Column(
            Modifier
                .width(RailWidth)
                .floatingBar()
                .padding(StepRailPadding)
                .semantics { isTraversalGroup = true },
            verticalArrangement = Arrangement.spacedBy(StepRailPadding),
        ) {
            StepButton(
                practice,
                show = true,
                label = Res.string.practice_next_short,
                shape = RoundedCornerShape(22.dp, 22.dp, 8.dp, 8.dp),
                Modifier.fillMaxWidth().height(ShowButtonHeight),
                vertical = true,
            )
            StepButton(
                practice,
                show = false,
                label = Res.string.practice_hide_short,
                shape = RoundedCornerShape(8.dp, 8.dp, 22.dp, 22.dp),
                Modifier.fillMaxWidth().height(HideButtonHeight),
                vertical = true,
            )
        }
    }
}

/**
 * The tabletop pose: the rows of a phone together below the fold, centred in the lower half. The top row does not
 * pad for the status bar there: the page above the fold does.
 */
@Composable
internal fun BoxScope.PracticeBelowFold(
    layout: PracticeLayout.Tabletop,
    modifier: Modifier = Modifier,
    controls: @Composable ColumnScope.() -> Unit,
) {
    val height = LocalWindowShape.current.size.height
    Box(
        modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height((height - layout.controlsStart).coerceAtLeast(0.dp))
            .consumeWindowInsets(WindowInsets.stableStatusBars),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = controls)
    }
}

/** Longer than a page takes to load, short enough that a sheet never opens over something else. */
private val PageWait = 5.seconds
private val PanelShape = RoundedCornerShape(32.dp)
private val PanelPadding = 12.dp
private val PanelGap = 12.dp
private val StepRailPadding = 6.dp
private val ShowButtonHeight = 84.dp
private val HideButtonHeight = 64.dp

/** The rail's two buttons, its padding and the gap between them, for [railBand]. */
private val StepRailHeight = ShowButtonHeight + HideButtonHeight + StepRailPadding * 3

/** Today's plan and the training cards while a take runs: there, but not to be touched, as a disabled button is. */
private const val BUSY_TOOLS_ALPHA = 0.38f
