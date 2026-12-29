package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.designsystem.TextZoom
import com.haithamassoli.aywabayan.ui.designsystem.textZoomActions
import com.haithamassoli.aywabayan.ui.reader.SurahPresses
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reader_study_words
import com.haithamassoli.aywabayan.ui.resources.reader_toggle_bars
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_ayah_actions
import com.haithamassoli.aywabayan.ui.similar.SimilarMarks
import com.haithamassoli.aywabayan.ui.similar.boxesOf
import com.haithamassoli.aywabayan.ui.similar.rangesIn
import org.jetbrains.compose.resources.stringResource

/**
 * What a press on the text of an ayah does, given its page. The tafsir mode has [actions] alone, on a long press
 * anywhere on the ayah. The text mushaf answers as the drawn page does: a long press on a word studies it ([study]), a
 * tap on the ayah's number opens its actions, one on an underlined word its similar passages ([similar]), and any other
 * tap shows or hides the bars ([tap]). In both, a surah's title opens its card ([surahs]).
 */
@Immutable
internal class AyahPresses(
    val actions: (page: Int, ayah: AyahKey, byTap: Boolean) -> Unit,
    val study: ((page: Int, word: WordRef) -> Unit)? = null,
    val tap: (() -> Unit)? = null,
    val similar: SimilarMarks? = null,
    val surahs: SurahPresses? = null,
)

/**
 * The gestures of an ayah's text ([presses]), and the same as actions for screen readers, which a pinch joins as two
 * actions that size the text a step at a time ([textZoomActions]).
 *
 * @param above the room between the top of this element and the [text] that [layout] measured.
 */
@Composable
internal fun Modifier.ayahPresses(
    page: Int,
    key: AyahKey,
    text: String?,
    presses: AyahPresses,
    zoom: TextZoom,
    above: Dp,
    layout: () -> TextLayoutResult?,
): Modifier {
    val current by rememberUpdatedState(presses)
    val laidOut by rememberUpdatedState(layout)
    val actionsLabel = stringResource(Res.string.study_tafsir_mode_ayah_actions)
    val studyLabel = stringResource(Res.string.reader_study_words)
    val barsLabel = stringResource(Res.string.reader_toggle_bars)
    val zoomActions = textZoomActions(zoom)
    // The first word, as on the drawn page: the study steps from word to word.
    val firstWord = text?.let { WordRef(key, printedWordAt(key, it, 0)) }
    val studyAction =
        presses.study?.let { study ->
            firstWord?.let { word -> CustomAccessibilityAction(studyLabel) { true.also { study(page, word) } } }
        }
    return pointerInput(page, key, text, presses.tap == null) {
        val inset = Offset(TextMargin.toPx(), above.toPx())
        val reach = NumberTouch.toPx()
        detectTapGestures(
            onLongPress = { at ->
                val word = current.study?.let { text?.let { laidOut()?.wordAt(key, text, at - inset) } }
                if (word == null) current.actions(page, key, false) else current.study?.invoke(page, word)
            },
            // Without a tap of its own the tafsir's list hears it: a tap there clears a selection.
            onTap =
                { at: Offset ->
                    val opens = text != null && laidOut()?.opensAt(at - inset, reach, page, key, text, current) == true
                    if (!opens) current.tap?.invoke()
                    Unit
                }.takeIf { presses.tap != null },
        )
    }.semantics {
        presses.tap?.let { tap -> onClick(label = barsLabel) { true.also { tap() } } }
        onLongClick(label = actionsLabel) { true.also { presses.actions(page, key, false) } }
        customActions = listOfNotNull(studyAction) + zoomActions
    }
}

/** The printed word under [at], or `null` on the ayah's number and in the empty room after it. */
private fun TextLayoutResult.wordAt(
    key: AyahKey,
    text: String,
    at: Offset,
): WordRef? {
    val line = getLineForVerticalPosition(at.y)
    // The end of a wrapped line is also the start of the next one's first word.
    val last = (getLineEnd(line, visibleEnd = true) - 1).coerceAtLeast(getLineStart(line))
    val offset = getOffsetForPosition(at).coerceIn(getLineStart(line), last)
    return if (offset > text.length) null else WordRef(key, printedWordAt(key, text, offset))
}

/** Opens what a tap at [at] is for, the ayah's number or an underlined word, and says whether there was any. */
private fun TextLayoutResult.opensAt(
    at: Offset,
    reach: Float,
    page: Int,
    key: AyahKey,
    text: String,
    presses: AyahPresses,
): Boolean {
    val onNumber = numberAt(text, at, reach)
    if (onNumber) presses.actions(page, key, true)
    return onNumber || presses.similar?.let { marks ->
        markedWordAt(key, text, at, marks)?.let { marks.tap(page, it) }
    } == true
}

/** The underlined word under [at]. Unlike [wordAt], the empty room after the last word of a line belongs to none. */
private fun TextLayoutResult.markedWordAt(
    key: AyahKey,
    text: String,
    at: Offset,
    similar: SimilarMarks,
): WordRef? = if (boxesOf(similar.rangesIn(key, text)).any { at in it }) wordAt(key, text, at) else null

/** Whether [at] is on the ayah's number, which follows [text] and a space, or within [reach] around its middle. */
private fun TextLayoutResult.numberAt(
    text: String,
    at: Offset,
    reach: Float,
): Boolean {
    val number =
        (text.length + 1 until layoutInput.text.length)
            .map(::getBoundingBox)
            .reduceOrNull { all, digit -> all.expandToInclude(digit) } ?: return false
    val touch = Rect(number.center, maxOf(number.width, reach) / 2)
    return at.x in touch.left..touch.right && at.y in minOf(touch.top, number.top)..maxOf(touch.bottom, number.bottom)
}

private fun Rect.expandToInclude(other: Rect) =
    Rect(minOf(left, other.left), minOf(top, other.top), maxOf(right, other.right), maxOf(bottom, other.bottom))

/** A tap beside the ayahs (a title, the room after the last one) does what a tap on their text does. */
@Composable
internal fun Modifier.tapsBetweenAyahs(tap: (() -> Unit)?): Modifier {
    val current by rememberUpdatedState(tap)
    return if (tap == null) this else pointerInput(Unit) { detectTapGestures { current?.invoke() } }
}

/** The room a tap on an ayah's number has, as on the drawn page. */
private val NumberTouch = 48.dp
