package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.reader.rendering.ayahNear
import com.haithamassoli.aywabayan.ui.reader.rendering.hitTest
import kotlin.math.abs

/** A tap on an ayah brings the nearer end of the passage to it. While it plays the page only shows. */
internal suspend fun PointerInputScope.listenTaps(
    page: MushafPage,
    geometry: PageGeometry,
    listen: ListenPractice,
) = detectTapGestures { position ->
    val at = position.onImage(geometry)
    val ayah = page.hitTest(geometry, at.x, at.y)?.ayah
    if (ayah != null && listen.stage == ListenPractice.Stage.CHOOSING) listen.reach(ayah)
}

/**
 * A drag that begins on a handle moves that end, ayah by ayah. The finger holds the handle where it took it: the end
 * follows how far the finger went, not the line under it, which is the one below for a knob under the text. Any other
 * drag is left to the page, which slides under the controls ([ListenView]).
 */
internal suspend fun PointerInputScope.listenDrags(
    page: MushafPage,
    geometry: PageGeometry,
    listen: ListenPractice,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    if (listen.stage != ListenPractice.Stage.CHOOSING) return@awaitEachGesture
    val start = down.position.onImage(geometry)
    val end = page.handleAt(geometry, listen.passage, start, this) ?: return@awaitEachGesture
    val row = page.handleRow(geometry, listen.passage, end) ?: return@awaitEachGesture
    // Just inside the ayah: at its very edge the next one is as near.
    val inside = EdgeInset.toPx() * if (end == PassageEnd.FROM) -1 else 1
    val anchor = Offset((if (end == PassageEnd.FROM) row.right else row.left) + inside, row.center.y.toFloat())

    fun follow(position: Offset) {
        val at = anchor + position.onImage(geometry) - start
        val ayah = page.ayahNear(geometry, at.x, at.y) ?: return
        if (listen.passage.moved(end, ayah) != listen.passage) listen.move(end, ayah)
    }
    try {
        val moved =
            awaitTouchSlopOrCancellation(down.id) { change, _ ->
                listen.held = end
                change.consume()
            } ?: return@awaitEachGesture
        follow(moved.position)
        drag(moved.id) { change ->
            change.consume()
            follow(change.position)
        }
    } finally {
        listen.held = null
    }
}

/** The handle whose touch area holds [at]; of two, over a passage of one short ayah, the nearer. */
private fun MushafPage.handleAt(
    geometry: PageGeometry,
    passage: Passage,
    at: Offset,
    density: Density,
): PassageEnd? =
    with(density) {
        PassageEnd.entries
            .mapNotNull { end -> handleRow(geometry, passage, end)?.let { end to it } }
            .filter { (end, row) -> touchArea(row, end, geometry).contains(at) }
            .minByOrNull { (end, row) -> abs(handleX(row, end, geometry) - at.x) }
            ?.first
    }

/**
 * The row an [end] of [passage] stands in, on the page's image: its right edge is where the passage begins, its left
 * edge where it ends. A passage that goes on past this page has its handle at the edge of what is here, and so has an
 * ayah that runs on from the page before. `null` when nothing of the passage is here.
 */
internal fun MushafPage.handleRow(
    geometry: PageGeometry,
    passage: Passage,
    end: PassageEnd,
): IntRect? {
    val here = ayahs.filter { it.key in passage }
    val segments = (if (end == PassageEnd.FROM) here.firstOrNull() else here.lastOrNull())?.segments ?: return null
    val segment =
        if (end == PassageEnd.FROM) {
            segments.minWithOrNull(compareBy({ it.line }, { -it.right }))
        } else {
            segments.maxWithOrNull(compareBy({ it.line }, { -it.left }))
        }
    return segment?.let(geometry::segmentRect)
}

/** Where the bar of the handle stands, on the page's image: kept whole at the two edges. */
internal fun Density.handleX(
    row: IntRect,
    end: PassageEnd,
    geometry: PageGeometry,
): Float {
    val edge = if (end == PassageEnd.FROM) row.right else row.left
    val inset = HandleInset.toPx()
    return edge.toFloat().coerceIn(inset, maxOf(inset, geometry.imageWidth - inset))
}

/** At least 48 dp each way around the bar and its knob, inside the page: the pager cuts off what is beyond it. */
internal fun Density.touchArea(
    row: IntRect,
    end: PassageEnd,
    geometry: PageGeometry,
): Rect {
    val size = HandleTouch.toPx()
    val x = handleX(row, end, geometry)
    val left = (x - size / 2).coerceIn(0f, maxOf(0f, geometry.imageWidth - size))
    val knob = KnobRadius.toPx() + KnobRing.toPx()
    val from = end == PassageEnd.FROM
    val top = row.top - if (from) knob else 0f
    val bottom = row.bottom + if (from) 0f else knob
    val more = (size - (bottom - top)).coerceAtLeast(0f) / 2
    return Rect(left, top - more, left + size, bottom + more)
}

private val HandleTouch = 48.dp

/** From the edge of the page to the middle of the bar: the knob and its ring stay whole. */
private val HandleInset = 12.dp
private val EdgeInset = 2.dp
