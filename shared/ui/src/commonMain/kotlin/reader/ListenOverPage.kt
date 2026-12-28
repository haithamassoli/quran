package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listen_end
import com.haithamassoli.aywabayan.ui.resources.listen_handle_at
import com.haithamassoli.aywabayan.ui.resources.listen_start_of
import com.haithamassoli.aywabayan.ui.resources.listening_next_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_previous_ayah
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/**
 * What «استمع وردّد» lays over the page: the two handles of the passage while it is chosen. The page itself takes their
 * touches ([listenDrags]), so that a tap beside a handle still reaches the ayah under it; the handles are drawn, and
 * named for a screen reader, which moves them by an ayah at a time.
 *
 * Tells [ListenView] too where the lines are and what has to be in sight, which only the page knows.
 */
@Composable
internal fun ListenOverPage(
    page: MushafPage?,
    geometry: PageGeometry,
    practice: Memorization?,
    modifier: Modifier = Modifier,
) {
    val listen = practice?.listen?.takeIf { it.open && page?.number == practice.page }
    if (page == null || listen == null) return
    val room = with(LocalDensity.current) { HandleRoom.toPx() }
    val text = geometry.linesOf(1..Mushaf.LINES_PER_PAGE, room)
    val focus = page.focusLines(listen)?.let { geometry.linesOf(it, room) }
    SideEffect {
        listen.view.text = text
        listen.view.focus = focus
    }
    if (listen.stage == ListenPractice.Stage.PLAYING) HeardAyah(page, geometry, listen, modifier)
    if (listen.stage != ListenPractice.Stage.CHOOSING) return
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(listen, haptics) {
        snapshotFlow { listen.passage }
            .drop(1)
            .collect { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    }
    Box(modifier, contentAlignment = AbsoluteAlignment.TopLeft) {
        PassageEnd.entries.forEach { end ->
            val here = page.ayahs.any { it.key == listen.passage.at(end) }
            page.handleRow(geometry, listen.passage, end)?.let { Handle(listen, end, it, geometry, here) }
        }
    }
}

/**
 * The lines the heard ayah takes on this page, or the one the passage begins with. Of its last ayah, and of any while a
 * handle is held, only the line of the handle: the page must not run from under the finger.
 */
private fun MushafPage.focusLines(listen: ListenPractice): IntRange? {
    val lines = ayahs.firstOrNull { it.key == listen.destination }?.segments?.map { it.line }
    // A page the reader turned to begins at its top.
    if (lines == null) return (1..1).takeIf { listen.browsing }
    val first = lines.min()
    val last = lines.max()
    return when {
        listen.stage == ListenPractice.Stage.PLAYING -> first..last
        listen.lastEnd == PassageEnd.TO -> last..last
        else -> first..(if (listen.held == null) last else first)
    }
}

/** The rows of [lines] on the page, from its top, with [room] above and below them. */
private fun PageGeometry.linesOf(
    lines: IntRange,
    room: Float,
) = Stretch(imageTop + rowTop(lines.first) - room, imageTop + rowTop(lines.last) + rowPitch + room)

/**
 * The words that show of the heard ayah, for a screen reader, which finds them where the page draws them. Whose they
 * are the status of the player says ([ListenPlayer]).
 */
@Composable
private fun HeardAyah(
    page: MushafPage,
    geometry: PageGeometry,
    listen: ListenPractice,
    modifier: Modifier = Modifier,
) {
    val ayah = listen.heard
    val lines =
        page.ayahs
            .firstOrNull { it.key == ayah }
            ?.segments
            ?.map { it.line }
    if (ayah == null || lines == null) return
    val study = koinInject<StudyRepository>()
    val logger = koinInject<Logger>()
    val text by produceState<String?>(null, ayah) {
        value = null
        value =
            logger
                .loadOrNull("the text of $ayah") { study.ayahTexts(ayah.surah, ayah.ayah..ayah.ayah) }
                ?.firstOrNull()
                ?.uthmani
    }
    val prompt = text?.let(listen::prompt)
    // The last time none of its words show.
    if (prompt.isNullOrEmpty()) return
    val place = geometry.linesOf(lines.min()..lines.max(), room = 0f)
    val size = with(LocalDensity.current) { DpSize(geometry.imageWidth.toDp(), (place.bottom - place.top).toDp()) }
    Box(modifier, contentAlignment = AbsoluteAlignment.TopLeft) {
        Box(
            Modifier
                .absoluteOffset { IntOffset(geometry.imageLeft, place.top.roundToInt()) }
                .size(size)
                .semantics { contentDescription = prompt },
        )
    }
}

/**
 * A bar as high as the line and a knob at its outer end: over the beginning, under the end. The knob is hollow where
 * the passage goes on past the page: the end is not [here].
 */
@Composable
private fun Handle(
    listen: ListenPractice,
    end: PassageEnd,
    row: IntRect,
    geometry: PageGeometry,
    here: Boolean,
) {
    val density = LocalDensity.current
    val color = AyWaBayanThemeTokens.colors.tint
    val ground = AyWaBayanThemeTokens.colors.quranBackground
    val grown by animateFloatAsState(
        if (listen.held == end) HELD_SCALE else 1f,
        MaterialTheme.motionScheme.fastSpatialSpec(),
    )
    val touch = with(density) { touchArea(row, end, geometry) }
    val barX = with(density) { handleX(row, end, geometry) } - touch.left
    Box(
        Modifier
            .absoluteOffset {
                IntOffset(geometry.imageLeft + touch.left.roundToInt(), geometry.imageTop + touch.top.roundToInt())
            }.size(with(density) { touch.width.toDp() }, with(density) { touch.height.toDp() })
            .withoutBackGesture()
            .handleSemantics(listen, end)
            .drawBehind {
                val bar = Size(BarWidth.toPx(), row.height.toFloat())
                val top = row.top - touch.top
                drawRoundRect(color, Offset(barX - bar.width / 2, top), bar, CornerRadius(bar.width / 2))
                val knob = Offset(barX, if (end == PassageEnd.FROM) top else top + bar.height)
                val radius = KnobRadius.toPx() * grown
                // A ring of the page around it, so that it stands out from the letters it covers.
                drawCircle(ground, radius + KnobRing.toPx(), knob)
                drawCircle(color, radius, knob)
                if (!here) drawCircle(ground, radius - KnobRing.toPx(), knob)
            },
    )
}

@Composable
private fun Modifier.handleSemantics(
    listen: ListenPractice,
    end: PassageEnd,
): Modifier {
    val name = stringResource(if (end == PassageEnd.FROM) Res.string.listen_start_of else Res.string.listen_end)
    val place =
        stringResource(
            Res.string.listen_handle_at,
            listen.passage
                .at(end)
                .ayah
                .toArabicIndicDigits(),
        )
    val next = stringResource(Res.string.listening_next_ayah)
    val previous = stringResource(Res.string.listening_previous_ayah)
    return semantics {
        contentDescription = name
        stateDescription = place
        // The beginning first: the end of a passage of one line stands to its left on the same line.
        traversalIndex = end.ordinal.toFloat()
        customActions =
            listOf(next to 1, previous to -1).map { (label, by) ->
                CustomAccessibilityAction(label) { listen.nudge(end, by) }
            }
    }
}

/** Moves [end] by an ayah; false where the passage or the surah ends. */
internal fun ListenPractice.nudge(
    end: PassageEnd,
    by: Int,
): Boolean {
    val from = passage.at(end)
    val to = AyahKey.of(from.surah, from.ayah + by) ?: return false
    move(end, to)
    return passage.at(end) != from
}

private val BarWidth = 3.dp
internal val KnobRadius = 9.dp
internal val KnobRing = 3.dp

/** What the knobs need over the first line and under the last one. */
private val HandleRoom = 14.dp

/** The knob under the finger, seen around it. */
private const val HELD_SCALE = 1.35f
