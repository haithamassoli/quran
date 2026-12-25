package com.haithamassoli.aywabayan.ui.similar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.MemorizedAyahs
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.study.tafsir.printedWordRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The line under the words that tell an ayah from those like it («المتشابهات» of the display settings), on the
 * mushaf page and in the text mushaf, and what a tap on such a word opens.
 *
 * It exists only where the reader has the words before them: under a word being recalled it would give it away.
 */
@Immutable
internal class SimilarMarks(
    private val marked: Map<AyahKey, Set<Int>>,
    private val open: (page: Int, word: WordRef) -> Unit,
) {
    /** The marked words of [ayah], numbered as the mushaf prints them. */
    fun of(ayah: AyahKey): Set<Int> = marked[ayah].orEmpty()

    /** Opens the similar passages of [word] when it is marked, and says whether it is. */
    fun tap(
        page: Int,
        word: WordRef,
    ): Boolean = (word.word in of(word.ayah)).also { if (it) open(page, word) }
}

/**
 * The marks while [enabled], once the table is read: between the ayahs the reader memorized, or in the whole Quran when
 * they memorized none or want it [everywhere].
 */
@Composable
internal fun rememberSimilarMarks(
    enabled: Boolean,
    everywhere: Boolean,
    open: (page: Int, word: WordRef) -> Unit,
): SimilarMarks? {
    val table = rememberSimilarTable(enabled)
    val memorized = rememberMemorized(enabled)
    val marked by produceState<Map<AyahKey, Set<Int>>?>(null, table, memorized, everywhere) {
        value =
            if (table == null || memorized == null) {
                null
            } else {
                withContext(Dispatchers.Default) { table.marksIn(memorized, everywhere) }
            }
    }
    val current by rememberUpdatedState(open)
    return remember(marked) { marked?.let { SimilarMarks(it) { page, word -> current(page, word) } } }
}

internal fun SimilarTable.marksIn(
    memorized: MemorizedAyahs,
    everywhere: Boolean,
): Map<AyahKey, Set<Int>> = if (everywhere || memorized.isEmpty) marked { true } else marked(memorized::contains)

/** One line under neighbouring marked words of a row of the page, as fractions of the page's width. */
internal data class MarkedRun(
    val line: Int,
    val left: Float,
    val right: Float,
)

/** Neighbouring words of an ayah share one line, so that a phrase reads as one. */
internal fun MushafPage.markedRuns(marks: SimilarMarks): List<MarkedRun> =
    lines.flatMap { line ->
        val runs = mutableListOf<MarkedRun>()
        var previous: WordRef? = null
        for (box in line.words) {
            if (box.word.word !in marks.of(box.word.ayah)) continue
            if (previous != null && box.word == previous.copy(word = previous.word + 1)) {
                val run = runs.last()
                runs[runs.lastIndex] = run.copy(left = minOf(run.left, box.left), right = maxOf(run.right, box.right))
            } else {
                runs += MarkedRun(line.number, box.left, box.right)
            }
            previous = box.word
        }
        runs
    }

@Composable
internal fun rememberMarkedRuns(
    page: MushafPage?,
    marks: SimilarMarks?,
): List<MarkedRun> = remember(page, marks) { marks?.let { page?.markedRuns(it) }.orEmpty() }

/** Where the marked words stand in the [text] of [ayah], neighbouring ones as one range. */
internal fun SimilarMarks.rangesIn(
    ayah: AyahKey,
    text: String,
): List<IntRange> {
    val ranges = mutableListOf<IntRange>()
    var previous = 0
    for (word in of(ayah).sorted()) {
        val range = printedWordRange(ayah, text, word) ?: continue
        if (ranges.isNotEmpty() && word == previous + 1) {
            ranges[ranges.lastIndex] = ranges.last().first..range.last
        } else {
            ranges += range
        }
        previous = word
    }
    return ranges
}

/** The room of each range on each line it runs over, as high as the line. */
internal fun TextLayoutResult.boxesOf(ranges: List<IntRange>): List<Rect> =
    ranges.filter { it.last < layoutInput.text.length }.flatMap { range ->
        (getLineForOffset(range.first)..getLineForOffset(range.last)).map { line ->
            val from = maxOf(range.first, getLineStart(line))
            val to = minOf(range.last + 1, getLineEnd(line, visibleEnd = true))
            val inked = getPathForRange(from, maxOf(from, to)).getBounds()
            Rect(inked.left, getLineTop(line), inked.right, getLineBottom(line))
        }
    }

/** Beside the letters, never on them: their colours mean something of their own in the tajweed mushaf. */
internal fun DrawScope.drawSimilarLine(
    left: Float,
    right: Float,
    y: Float,
    colors: AyahColors,
) {
    val width = LineWidth.toPx()
    // Clear of the word beside it, and as long as its own word with the round ends.
    val inset = 1.dp.toPx() + width
    drawLine(
        colors.similarLine,
        Offset(left + inset, y),
        Offset(maxOf(left + inset, right - inset), y),
        width,
        StrokeCap.Round,
    )
}

/** At least 3:1 on the page in every theme, and far quieter than the letters. */
private val AyahColors.similarLine: Color get() = quranTint.copy(alpha = LINE_ALPHA)

private val LineWidth = 1.5.dp
private const val LINE_ALPHA = 0.85f
