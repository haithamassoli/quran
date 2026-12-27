package com.haithamassoli.aywabayan.ui.study.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.CardSlice
import com.haithamassoli.aywabayan.ui.designsystem.components.cardSliceShape
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.study.FootnoteGap
import com.haithamassoli.aywabayan.ui.study.LONG_PARAGRAPH
import com.haithamassoli.aywabayan.ui.study.StudyCardPart
import com.haithamassoli.aywabayan.ui.study.StudyCardPartText
import com.haithamassoli.aywabayan.ui.study.cardParts
import com.haithamassoli.aywabayan.ui.study.chunkStudySpans
import com.haithamassoli.aywabayan.ui.study.rememberStudyTextStyles
import com.haithamassoli.aywabayan.ui.study.studyDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The body of a segment that is one card with a long text: a tafsir of the ayah, which runs to 170k characters, or
 * what a book says of the surah, which runs to 130k. [ScrollingBody] would lay all of it out in one frame. Here it is
 * parsed off the main thread and its card is cut into the items of a lazy list, as on the tafsir screen.
 *
 * @param longParagraph a paragraph longer than this is cut between sentences too (see [chunkStudySpans]).
 * @param head what the card opens with, over the text.
 * @param above the items over the card. They bring the 16 dp under them, as the slices of the card need the list
 *   without gaps.
 */
@Composable
internal fun LongTextBody(
    text: String,
    longParagraph: Int = LONG_PARAGRAPH,
    head: (@Composable ColumnScope.() -> Unit)? = null,
    above: LazyListScope.() -> Unit = {},
) {
    val parts = rememberCardParts(text, longParagraph)
    val styles = rememberStudyTextStyles()
    // The list goes to the saved place once the text is there: the few items shown before would clamp it to the top,
    // and a reader back from «خيارات الآية» would have to find their line again. The place is taken up at once all the
    // same: left in the saved state by a reader who picks another tab first, it would open this text half-way down the
    // next time.
    val place = rememberLazyListState()
    val listState = if (parts == null) remember { LazyListState() } else place
    LazyColumn(Modifier.fillMaxWidth(), state = listState, contentPadding = PaddingValues(vertical = 16.dp)) {
        above()
        if (head != null) {
            item(key = "head", contentType = "head") { TextSlice(first = true, last = false, content = head) }
        }
        if (parts == null) {
            item(key = "parsing", contentType = "parsing") {
                TextSlice(first = head == null, last = true) {
                    LoadingIndicator(
                        color = AyWaBayanThemeTokens.colors.tint,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        } else {
            itemsIndexed(
                parts,
                key = { _, part -> part.key },
                contentType = { _, part -> part::class },
            ) { index, part ->
                TextSlice(first = head == null && index == 0, last = index == parts.lastIndex) {
                    StudyCardPartText(part, styles, gapAbove = false)
                    // In this slice, not in the footnote's: the dots under the last line of a small text reach out of
                    // its box, where the background of the next slice would hide them.
                    if (parts.getOrNull(index + 1) is StudyCardPart.Footnote) Spacer(Modifier.height(FootnoteGap))
                }
            }
        }
    }
}

/** The pieces of the card of [text]: at once for a short one, else `null` until they are parsed off the main thread. */
@Composable
private fun rememberCardParts(
    text: String,
    longParagraph: Int,
): List<StudyCardPart>? {
    fun parse() = studyDocument(text, longParagraph = longParagraph).cardParts()
    var parts by remember(text, longParagraph) { mutableStateOf(if (text.length <= SHORT_TEXT) parse() else null) }
    LaunchedEffect(text, longParagraph) {
        if (parts == null) parts = withContext(Dispatchers.Default) { parse() }
    }
    return parts
}

/**
 * A slice of the card that looks as a [CardSlice] does, but does not clip what it holds: the marks stacked on a word in
 * the first line of a chunk can reach above that line, over the slice before it, and would lose their tops.
 */
@Composable
private fun TextSlice(
    first: Boolean,
    last: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .background(AyWaBayanThemeTokens.colors.secondaryGroupedBackground, cardSliceShape(first, last))
                .padding(horizontal = 16.dp)
                .padding(top = if (first) 16.dp else 0.dp, bottom = if (last) 16.dp else 0.dp),
        content = content,
    )
}

/**
 * A text up to this long is parsed as it is composed: that is a small part of a frame, and a spinner would only flash
 * before it. Most of what the books say of a surah is shorter. The value is a judgement, not a measurement on a phone.
 */
private const val SHORT_TEXT = 6_000
