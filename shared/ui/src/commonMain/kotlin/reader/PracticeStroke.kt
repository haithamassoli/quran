package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import kotlinx.coroutines.CoroutineScope
import kotlin.math.max
import kotlin.math.min

/** Share the initial press with the tap detector. Only movement beyond touch slop claims the gesture. */
internal suspend fun PointerInputScope.practiceStrokes(
    page: MushafPage,
    geometry: PageGeometry,
    practice: Memorization,
    scope: CoroutineScope,
) {
    val origin = Offset(geometry.imageLeft.toFloat(), geometry.imageTop.toFloat())
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start =
            awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                ?: return@awaitEachGesture
        val hint = practice.Hint()
        var previous = down.position - origin

        fun reveal(position: Offset) {
            val current = position - origin
            page.crossedWords(geometry, previous, current) {
                practice.playing = false
                hint.show(it)
            }
            previous = current
        }
        try {
            reveal(start.position)
            drag(start.id) { change ->
                change.consume()
                reveal(change.position)
            }
        } finally {
            hint.release(scope)
        }
    }
}

/**
 * Clip the segment between touch samples to each crossed row, then reveal all boxes along that interval.
 * This catches short words even on a fast swipe and avoids revealing unrelated words on diagonal strokes.
 */
internal inline fun MushafPage.crossedWords(
    geometry: PageGeometry,
    from: Offset,
    to: Offset,
    reveal: (WordRef) -> Unit,
) {
    val dy = to.y - from.y
    val dx = to.x - from.x
    for (line in lines) {
        val top = geometry.rowTop(line.number).toFloat()
        val bottom = top + geometry.rowPitch
        if (max(from.y, to.y) < top || min(from.y, to.y) >= bottom) continue
        val x1 = if (dy == 0f) from.x else from.x + dx * ((top - from.y) / dy).coerceIn(0f, 1f)
        val x2 = if (dy == 0f) to.x else from.x + dx * ((bottom - from.y) / dy).coerceIn(0f, 1f)
        val left = min(x1, x2) / geometry.imageWidth
        val right = max(x1, x2) / geometry.imageWidth
        for (box in line.words) {
            if (box.right >= left && box.left <= right) reveal(box.word)
        }
    }
}
