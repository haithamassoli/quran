package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.hifz.HifzHeard
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/** How a word of an answer stands on its card. */
internal enum class WordLook {
    SHOWN,

    /** Not said yet, under a bar. */
    HIDDEN,

    /** Heard in an exam: the bar takes the colour of the voice, and the word stays under it. */
    SAID,
    FAULT,
    UNHEARD,
    ;

    val covered get() = this == HIDDEN || this == SAID
}

/** The looks of an answer with the marks of what the microphone [heard]; all its words show. */
internal fun lookOf(
    place: Int,
    heard: HifzHeard?,
): WordLook =
    when {
        heard == null -> WordLook.SHOWN
        place in heard.faults -> WordLook.FAULT
        place in heard.unheard -> WordLook.UNHEARD
        else -> WordLook.SHOWN
    }

/** The text of an answer and where each of its words stands in it, the number of its ayah included. */
internal class AnswerLine(
    words: AnswerWords,
    until: Int,
) {
    private val ranges: List<IntRange>
    private val said: List<String> = List(until, words::text)
    val text: String

    init {
        val line = StringBuilder()
        ranges =
            said.mapIndexed { place, word ->
                if (place > 0) line.append(' ')
                val start = line.length
                line.append(word)
                // The font of the mushaf draws the digits as the ornament that ends an ayah.
                words.endOf(place)?.let { line.append('\u00A0').append(it.toArabicIndicDigits()) }
                start until line.length
            }
        text = line.toString()
    }

    val places: IntRange get() = ranges.indices

    fun range(place: Int): IntRange = ranges[place]

    /** What a screen reader is given: a covered word would tell what the reader is asked for. */
    fun spoken(look: (Int) -> WordLook): String = places.filterNot { look(it).covered }.joinToString(" ") { said[it] }

    /** The words that stand under one bar: a bar for each word would tell how long each of them is. */
    fun bars(look: (Int) -> WordLook): List<Pair<IntRange, WordLook>> =
        buildList {
            for (place in places) {
                val kind = look(place).takeIf { it.covered } ?: continue
                val before = lastOrNull()
                if (before != null && before.second == kind && look(place - 1) == kind) {
                    this[lastIndex] = before.first.first..ranges[place].last to kind
                } else {
                    add(ranges[place] to kind)
                }
            }
        }
}

/**
 * The words of an answer, each as its [look] says. A covered word takes the room it will need: nothing on the card moves
 * as the words come out, and what was said a moment ago is found where it was. The word at [at] is the one heard last.
 */
@Composable
internal fun AnswerText(
    line: AnswerLine,
    look: (Int) -> WordLook,
    at: Int?,
    follow: AnswerFollow,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    val scheme = MaterialTheme.colorScheme
    val weak = HifzStrength.WEAK.look()
    val quiet = AyWaBayanThemeTokens.colors.secondaryText.copy(alpha = UNHEARD_ALPHA)
    val looks = line.places.map(look)
    val text =
        remember(line, looks, weak, quiet) {
            val spans =
                looks.mapIndexedNotNull { place, look ->
                    val style =
                        when (look) {
                            WordLook.SHOWN -> null
                            WordLook.HIDDEN, WordLook.SAID -> SpanStyle(Color.Transparent)
                            WordLook.FAULT -> faultStyle(weak)
                            WordLook.UNHEARD -> SpanStyle(quiet)
                        }
                    style?.let { AnnotatedString.Range(it, line.range(place).first, line.range(place).last + 1) }
                }
            AnnotatedString(line.text, spans)
        }
    val spoken = remember(line, looks) { AnnotatedString(line.spoken(looks::get)) }
    val bars = remember(line, looks) { line.bars(looks::get) }
    val hidden = scheme.surfaceVariant
    val said = scheme.primary.copy(alpha = SAID_ALPHA)
    val current = scheme.primaryContainer
    Text(
        text,
        modifier
            .fillMaxWidth()
            .bringIntoViewRequester(follow.requester)
            .onGloballyPositioned(follow::placed)
            .drawBehind {
                val layout =
                    follow.layout?.takeIf { it.layoutInput.text.length == line.text.length } ?: return@drawBehind
                val drawn = layout.getLineEnd(layout.lineCount - 1, visibleEnd = true)
                for ((range, kind) in bars) {
                    val color = if (kind == WordLook.SAID) said else hidden
                    ground(layout, range, drawn, BAR_SHARE) { rect -> bar(rect, color, rect.height / 2) }
                }
                if (at != null && at in looks.indices && !looks[at].covered) {
                    ground(layout, line.range(at), drawn, CURRENT_SHARE) { rect ->
                        bar(rect.inflate(CurrentRoom.toPx()), current, CurrentCorner.toPx())
                    }
                }
            }.clearAndSetSemantics { this.text = spoken },
        fontFamily = rememberQuranFont(),
        fontSize = AnswerSize,
        lineHeight = AnswerSize * 2,
        textAlign = TextAlign.Center,
        maxLines = maxLines,
        overflow = TextOverflow.Clip,
        onTextLayout = { follow.layout = it },
    )
}

/** The part of each line that [range] takes, as high as [share] of the line; the text is laid out up to [drawn]. */
private fun ground(
    layout: TextLayoutResult,
    range: IntRange,
    drawn: Int,
    share: Float,
    draw: (Rect) -> Unit,
) {
    if (range.first >= drawn) return
    val last = minOf(range.last, drawn - 1)
    for (row in layout.getLineForOffset(range.first)..layout.getLineForOffset(last)) {
        val start = maxOf(range.first, layout.getLineStart(row))
        val end = minOf(last + 1, layout.getLineEnd(row, visibleEnd = true))
        if (start >= end) continue
        val bounds = layout.getPathForRange(start, end).getBounds()
        val top = layout.getLineTop(row)
        val height = layout.getLineBottom(row) - top
        val room = height * (1 - share) / 2
        draw(Rect(bounds.left, top + room, bounds.right, top + height - room))
    }
}

/** A word that went wrong, marked by more than a colour. */
private fun faultStyle(look: StrengthLook) =
    SpanStyle(look.ink, background = look.fill, textDecoration = TextDecoration.Underline)

private fun DrawScope.bar(
    rect: Rect,
    color: Color,
    corner: Float,
) = drawRoundRect(color, Offset(rect.left, rect.top), Size(rect.width, rect.height), CornerRadius(corner))

/**
 * Keeps the line of the voice in sight. A reader who scrolls away is left where they went ([astray]) until they ask to
 * come back or the line is before them again: the take goes on meanwhile.
 */
@Stable
internal class AnswerFollow(
    val scroll: ScrollState,
) {
    val requester = BringIntoViewRequester()
    var layout by mutableStateOf<TextLayoutResult?>(null)

    /** The part of the text on the screen, from its own top. */
    private var seen by mutableStateOf(0f..0f)
    private var place by mutableStateOf<IntRange?>(null)

    /** The page is in the reader's hand, or was left by it where the line is not. */
    private var held by mutableStateOf(false)
    private val row: Int?
        get() {
            val offset = place?.first ?: return null
            return layout?.takeIf { offset < it.layoutInput.text.length }?.getLineForOffset(offset)
        }
    private val inSight: Boolean
        get() {
            val at = row ?: return true
            val layout = layout ?: return true
            return (layout.getLineTop(at) + layout.getLineBottom(at)) / 2 in seen
        }
    val astray by derivedStateOf { held && !inSight }

    fun placed(coordinates: LayoutCoordinates) {
        val top = coordinates.positionInRoot().y
        val bounds = coordinates.boundsInRoot()
        seen = (bounds.top - top)..(bounds.bottom - top)
    }

    /** The reader took the page in hand. */
    suspend fun watch() {
        scroll.interactionSource.interactions.collect { if (it is DragInteraction.Start) held = true }
    }

    /** They let go of it with the line before them. */
    suspend fun settle() {
        snapshotFlow { held && !scroll.isScrollInProgress && inSight }.collect { if (it) held = false }
    }

    /** Another part of the question begins: the page is the app's again. */
    fun release() {
        held = false
        place = null
    }

    /** The word at [range] of the text was heard. */
    suspend fun go(range: IntRange) {
        place = range
        if (!held) reveal()
    }

    suspend fun comeBack() {
        held = false
        reveal()
    }

    /** The line with what was said before it and what comes after it. */
    private suspend fun reveal() {
        val layout = snapshotFlow { layout }.filterNotNull().first()
        val row = row ?: return
        val height = layout.getLineBottom(row) - layout.getLineTop(row)
        requester.bringIntoView(
            Rect(
                0f,
                layout.getLineTop(row) - height * LINES_BEFORE,
                layout.size.width.toFloat(),
                layout.getLineBottom(row) + height * LINES_AFTER,
            ),
        )
    }
}

/** Follows the word at [range]: the one heard last, and once the take is not [running] the first that went wrong. */
@Composable
internal fun FollowAnswer(
    follow: AnswerFollow,
    running: Boolean,
    range: IntRange?,
) {
    LaunchedEffect(follow) { follow.watch() }
    LaunchedEffect(follow) { follow.settle() }
    LaunchedEffect(follow, running) { follow.release() }
    // Again as the take begins and ends: the place was let go of just above.
    LaunchedEffect(follow, running, range) { if (range != null) follow.go(range) }
}

/** Larger than the text of the pages: it is read from as far as a phone is laid down to recite. */
internal val AnswerSize = 26.sp
private const val UNHEARD_ALPHA = 0.75f
private const val SAID_ALPHA = 0.45f
private const val BAR_SHARE = 0.48f
private const val CURRENT_SHARE = 0.86f
private val CurrentRoom = 3.dp
private val CurrentCorner = 10.dp
private const val LINES_BEFORE = 1
private const val LINES_AFTER = 2
