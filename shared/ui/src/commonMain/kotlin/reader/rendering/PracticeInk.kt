package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.designsystem.FadingColors
import com.haithamassoli.aywabayan.ui.designsystem.components.markHighlight
import com.haithamassoli.aywabayan.ui.designsystem.rememberFadingColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.Memorization
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * What the page of an exercise shows at this moment. Only visible and fading words need animation state, and their
 * opacity changes invalidate the drawing alone.
 */
internal class PracticeInk(
    val practice: Memorization,
    visible: Map<WordRef, Boolean>,
) {
    val words = mutableStateMapOf<WordRef, WordInk>()

    /** The reader left the exercise and every word is back: the reading page can be drawn again. */
    var gone by mutableStateOf(false)

    init {
        visible.forEach { (word, peeked) -> words[word] = WordInk(opacity = 1f, tint = if (peeked) 1f else 0f) }
    }
}

/**
 * With «إخفاء أرقام الآيات», how much of the marker of each ayah of [page] shows: as much as the faintest of the ayah's
 * words, so the marker comes with the last of them and leaves with the first. `null` while the markers simply stay.
 */
internal fun PracticeInk.markerOpacity(page: MushafPage): Map<AyahKey, Float>? {
    if (!practice.options.hideNumbers) return null
    return buildMap {
        for (box in page.lines.flatMap { it.words }) {
            val opacity = words[box.word]?.opacity?.value ?: 0f
            put(box.word.ayah, minOf(this[box.word.ayah] ?: 1f, opacity.coerceIn(0f, 1f)))
        }
    }
}

/**
 * The ayahs of [page] whose length the exercise keeps from the reader: those not wholly visible, when the lines or the
 * numbers that tell it are hidden. Their saved highlight, which runs from one end of the ayah to the other, waits too.
 * [page] may be the one beside the exercise, which waits with every word hidden.
 */
internal fun Memorization.secretAyahs(page: MushafPage): Set<AyahKey> =
    if (options.hideGuides || options.hideNumbers) {
        page.wordRefs().filterNot(::visible).mapTo(mutableSetOf()) { it.ayah }
    } else {
        emptySet()
    }

/** [tint] goes from the page's own ink (0) to the colour of a hint (1). */
internal class WordInk(
    opacity: Float,
    tint: Float,
) {
    val opacity = Animatable(opacity)
    val tint = Animatable(tint)
}

/**
 * The highlights of the marked words, and the lines under the words that were recited wrong. [strengths] is how much of
 * the ink of each ayah shows ([listenStrengths]).
 */
internal class PracticeColors(
    val marks: FadingColors<WordRef>,
    val flags: FadingColors<WordRef>,
    val strengths: AyahStrengths,
)

/** The exercise the page was last drawn with, or that it was being read. */
private class InkTrail {
    var last: PracticeInk? = null
    var reading = false
}

/**
 * The ink of [practice] on this [page]; null while the page is only read.
 *
 * Words come and go one after the other, in the order they are recited, so an ayah seems to be written and a whole
 * page opens like a breath. Entering the mode hides the words of the page the reader was looking at the same way,
 * and leaving it brings them back before the reading page takes over again. A page turned to while memorizing starts
 * hidden in its very first frame, and so do the neighbour pages until they are active, but for those the reader turns
 * to for the passage of «استمع وردّد», which hides nothing yet.
 */
@Composable
internal fun rememberPracticeInk(
    practice: Memorization?,
    page: MushafPage?,
): PracticeInk? {
    val trail = remember(page) { InkTrail() }
    val active = practice != null && practice.page == page?.number
    val browsed = !active && practice?.listen?.browsing == true
    val ink =
        remember(trail, practice, browsed) {
            when {
                practice == null -> trail.last
                browsed -> PracticeInk(practice, page.wordRefs().associateWith { false })
                !active -> PracticeInk(practice, emptyMap())
                trail.reading -> PracticeInk(practice, page.wordRefs().associateWith { false })
                else -> PracticeInk(practice, Snapshot.withoutReadObservation { practice.visibleWords() })
            }
        }
    SideEffect {
        trail.last = ink
        trail.reading = practice == null
    }
    LaunchedEffect(ink, practice) {
        when {
            ink == null || page == null -> {}

            practice == null -> {
                ink.leave(page.wordRefs())
            }

            active -> {
                ink.follow(page.wordRefs())
            }
        }
    }
    return ink?.takeUnless { practice == null && it.gone }
}

@Composable
internal fun rememberPracticeColors(
    practice: Memorization?,
    page: MushafPage?,
): PracticeColors {
    val colors = AyWaBayanThemeTokens.colors
    val exercise = practice?.takeIf { it.page == page?.number }
    val marks =
        rememberFadingColors(page) {
            buildMap {
                exercise?.words?.forEach { word ->
                    exercise.marks.color(word)?.let { put(word, colors.markHighlight(it)) }
                }
            }
        }
    val flags =
        rememberFadingColors(page) {
            exercise
                ?.recitation
                ?.flagged
                .orEmpty()
                .associateWith { colors.redText }
        }
    // One instance: the page's draw modifier captures it, and a new one would draw the page again.
    val strengths = rememberAyahStrengths(page) { exercise?.listen?.listenStrengths(page).orEmpty() }
    return remember(marks, flags, strengths) { PracticeColors(marks, flags, strengths) }
}

/** Every word the page prints, in reading order; none while it loads. */
internal fun MushafPage?.wordRefs(): List<WordRef> =
    this
        ?.lines
        .orEmpty()
        .flatMap { line -> line.words.map { it.word } }

/** The words to draw, and whether each is only a hint. */
private fun Memorization.visibleWords(): Map<WordRef, Boolean> {
    // The exercise waits under the listening: what it reveals and hides is not touched, only not drawn.
    if (listen.open) return listen.shown(words).associateWith { false }
    val current = recitation.current
    return words.filter { it == current || visible(it) }.associateWith { it == current || peeking(it) }
}

/**
 * Keep the last tint through a fade out. If the reader peeks again mid-fade, Animatable goes on from the current
 * opacity and cancels the pending removal.
 */
private suspend fun PracticeInk.follow(order: List<WordRef>) =
    coroutineScope {
        var previous: Set<WordRef> = words.keys.toSet()
        snapshotFlow { practice.visibleWords() }.collect { visible ->
            val arriving = order.filter { it in visible && it !in previous }
            for ((word, hinted) in visible) {
                val tint = if (hinted) 1f else 0f
                val paint = words.getOrPut(word) { WordInk(0f, tint) }
                if (paint.tint.targetValue != tint) launch { paint.tint.animateTo(tint, tween(RETINT_MILLIS)) }
            }
            show(this@coroutineScope, arriving)
            // The last word leaves first: hiding an ayah takes back the steps that showed it.
            val leaving = order.filter { it in previous && it !in visible }.asReversed()
            leaving.forEachIndexed { index, word ->
                val paint = words[word] ?: return@forEachIndexed
                launch(start = CoroutineStart.UNDISPATCHED) {
                    val wait = staggerMillis(index, leaving.size)
                    paint.opacity.animateTo(0f, tween(HIDE_MILLIS, wait, FastOutSlowInEasing))
                    words.remove(word)
                }
            }
            previous = visible.keys
        }
    }

private fun PracticeInk.show(
    scope: CoroutineScope,
    arriving: List<WordRef>,
) = arriving.forEachIndexed { index, word ->
    val paint = words.getOrPut(word) { WordInk(0f, 0f) }
    scope.launch(start = CoroutineStart.UNDISPATCHED) {
        val wait = staggerMillis(index, arriving.size)
        paint.opacity.animateTo(1f, tween(SHOW_MILLIS, wait, LinearOutSlowInEasing))
    }
}

private suspend fun PracticeInk.leave(order: List<WordRef>) {
    coroutineScope {
        words.values.forEach { launch { it.tint.animateTo(0f, tween(RETINT_MILLIS)) } }
        // Words caught in a fade out go back too.
        show(this, order.filter { words[it]?.opacity?.value != 1f })
    }
    gone = true
}

/** How long word [index] of [count] waits for its turn. A whole page takes no longer than a long ayah. */
internal fun staggerMillis(
    index: Int,
    count: Int,
): Int = if (count < 2) 0 else minOf(WORD_MILLIS * index, SWEEP_MILLIS * index / (count - 1))

private const val SHOW_MILLIS = 360
private const val HIDE_MILLIS = 260
private const val RETINT_MILLIS = 300
private const val WORD_MILLIS = 45
private const val SWEEP_MILLIS = 480
