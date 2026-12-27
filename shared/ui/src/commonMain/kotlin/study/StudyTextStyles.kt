package com.haithamassoli.aywabayan.ui.study

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont

// Study text (tafsir, i'rab, word notes) on screen: the styles applied to a parsed text (StudyChunks.kt), and the
// texts and footnotes drawn with them.

/**
 * The span styles of study text in the current theme: Quran quotations in the tafsir reference colour, key terms and
 * heading lines in semi-bold tint, footnotes as small numbered markers. The words of a quotation are set in [hafs];
 * its ornate brackets are not, as the font has no glyphs for them: they take the system's font, and so does the whole
 * quotation until the pack font is loaded ([hafs] `null`).
 *
 * A list remembers these once and hands them to its items, rather than every item asking for the font and colours.
 */
@Immutable
internal class StudyTextStyles(
    val quran: SpanStyle,
    val quranWords: SpanStyle,
    val emphasis: SpanStyle,
    val footnoteMarker: SpanStyle,
    val noteNumber: SpanStyle,
) {
    /** Whether quotations are set in the Hafs font, and so spelled for it ([forHafs]): it moves display offsets. */
    val hafs: Boolean get() = quranWords.fontFamily != null
}

@Composable
internal fun rememberStudyTextStyles(hafs: FontFamily? = rememberPackFont(PackFont.HAFS)): StudyTextStyles {
    val colors = AyWaBayanThemeTokens.colors
    return remember(colors, hafs) {
        StudyTextStyles(
            // What Hafs does not write is in the system's font, not the interface font of the text around it.
            quran = SpanStyle(color = colors.tafsirReference, fontFamily = FontFamily.Default),
            quranWords = SpanStyle(fontFamily = hafs),
            emphasis = SpanStyle(color = colors.tint, fontWeight = FontWeight.SemiBold),
            footnoteMarker =
                SpanStyle(
                    color = colors.tint,
                    fontSize = 0.7.em,
                    baselineShift = BaselineShift.Superscript,
                ),
            noteNumber = SpanStyle(color = colors.tint),
        )
    }
}

/**
 * [chunk] with [styles] applied, its footnote markers numbered after the [StudyChunk.firstFootnote] before it. Cheap
 * next to parsing, so it runs in composition: a theme or font change restyles without parsing again.
 */
internal fun StudyChunk.styled(styles: StudyTextStyles): AnnotatedString =
    buildAnnotatedString {
        var footnote = firstFootnote
        spans.forEach { span ->
            when (span.kind) {
                StudySpanKind.PLAIN -> {
                    append(span.text)
                }

                StudySpanKind.QURAN -> {
                    withStyle(styles.quran) { appendBracketed(span.text, styles.quranWords) }
                }

                StudySpanKind.EMPHASIS, StudySpanKind.HEADING -> {
                    withStyle(styles.emphasis) { append(span.text) }
                }

                StudySpanKind.FOOTNOTE -> {
                    footnote++
                    withStyle(styles.footnoteMarker) { append(footnoteMarker(footnote)) }
                }
            }
        }
    }

internal fun AnnotatedString.Builder.appendBracketed(
    quotation: String,
    words: SpanStyle,
) {
    append(QURAN_OPEN)
    appendQuotation(quotation.removeSurrounding("$QURAN_OPEN", "$QURAN_CLOSE"), words)
    append(QURAN_CLOSE)
}

/**
 * Hafs_18 maps some characters (including Persian yeh in المأثور and الجلالين) to a dotted placeholder.
 * Use the pack's spellings only for display with this font. Leave punctuation and words with rare unsupported
 * marks in the quotation's own font, the system's, so a combining mark stays with its base.
 */
private fun AnnotatedString.Builder.appendQuotation(
    words: String,
    hafs: SpanStyle,
) {
    if (hafs.fontFamily == null) {
        append(words)
        return
    }
    val text = words.forHafs()
    var start = 0
    for (match in FALLBACK_TEXT.findAll(text)) {
        if (start < match.range.first) withStyle(hafs) { append(text.substring(start, match.range.first)) }
        append(match.value)
        start = match.range.last + 1
    }
    if (start < text.length) withStyle(hafs) { append(text.substring(start)) }
}

private val FALLBACK_TEXT = Regex("""[،؛؟]|(?<![^\s،؛؟])[^\s،؛؟]*[\u065C\u06D2\u06E3\u08F3][^\s،؛؟]*""")

// Hafs already encloses Arabic-Indic digits in a medallion. Keep a standalone end-of-ayah sign.
private val NUMBERED_END = Regex("۝(?=[٠-٩])")

// Match the small round zero and the three open tanwin marks to the encoding of text_uthmani.
internal fun String.forHafs(): String =
    buildString(length) {
        for (char in this@forHafs) {
            append(
                when (char) {
                    'ی' -> 'ي'
                    in '۰'..'۹' -> '٠' + (char - '۰')
                    '\u06DF' -> '\u0652'
                    '\u08F0' -> '\u0657'
                    '\u08F1' -> '\u065E'
                    '\u08F2' -> '\u0656'
                    else -> char
                },
            )
        }
    }.replace(NUMBERED_END, "")

/**
 * [raw] study text styled for display (see [parseStudyText] and [StudyTextStyles]), its footnotes left as numbered
 * markers without their notes, which [StudyTextBlock] lists.
 */
@Composable
internal fun rememberStudyText(raw: String): AnnotatedString {
    val styles = rememberStudyTextStyles()
    val chunk = remember(raw) { StudyChunk(parseStudyText(raw)) }
    return remember(chunk, styles) { chunk.styled(styles) }
}

/** «(٣)»: footnote markers cite Arabic notes, so they always use Arabic-Indic digits. */
internal fun footnoteMarker(number: Int): String = "(${number.toArabicIndicDigits()})"

/**
 * Long study text in the reading size, followed by its footnotes (if any) in a smaller size under a hairline,
 * each starting with the marker it belongs to. Laid out whole: in a lazy list, show [StudyDocument.cardParts] as
 * items with [StudyCardPartText] instead.
 *
 * @param styles from the list, when the text is one of its many short ones (see [StudyTextStyles]).
 */
@Composable
internal fun StudyTextBlock(
    raw: String,
    modifier: Modifier = Modifier,
    styles: StudyTextStyles = rememberStudyTextStyles(),
) {
    val parts = remember(raw) { studyDocument(raw, chunked = false).cardParts() }
    Column(modifier) {
        parts.forEach { StudyCardPartText(it, styles) }
    }
}

/**
 * One [part] of a study text's card: a chunk of the running text in the reading size, or a footnote in a smaller
 * size, 12 dp under what comes before it, and the first one under a hairline. Stacked, the parts of a text look as
 * one text with its notes. [scale] multiplies the sizes, as the reader pinched them in the tafsir mode; the spans
 * of [styles] are relative ([em]) or size-free, so they follow.
 *
 * @param gapAbove whether a footnote brings those 12 dp ([FootnoteGap]) itself, or the list puts them under the part
 *   before it.
 */
@Composable
internal fun StudyCardPartText(
    part: StudyCardPart,
    styles: StudyTextStyles,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    gapAbove: Boolean = true,
) {
    val colors = AyWaBayanThemeTokens.colors
    when (part) {
        is StudyCardPart.Text -> {
            Text(
                text = remember(part.chunk, styles) { part.chunk.styled(styles) },
                fontSize = StudyBodyFontSize * scale,
                lineHeight = StudyBodyLineHeight * scale,
                color = colors.text,
                modifier = modifier,
            )
        }

        is StudyCardPart.Footnote -> {
            Column(if (gapAbove) modifier.padding(top = FootnoteGap) else modifier) {
                if (part.number == 1) {
                    CardDivider()
                    Spacer(Modifier.height(FootnoteGap))
                }
                Text(
                    text = remember(part, styles) { footnoteLine(part.number, part.note.styled(styles), styles) },
                    fontSize = 14.sp * scale,
                    lineHeight = 24.sp * scale,
                    color = colors.secondaryText,
                )
            }
        }
    }
}

/** Between a footnote and what comes before it. */
internal val FootnoteGap = 12.dp

private fun footnoteLine(
    number: Int,
    note: AnnotatedString,
    styles: StudyTextStyles,
): AnnotatedString =
    buildAnnotatedString {
        withStyle(styles.noteNumber) { append(footnoteMarker(number)) }
        append(' ')
        append(note)
    }

/** Comfortable reading size for long Arabic text: tall line height for the stacked diacritics. */
internal val StudyBodyFontSize = 18.sp
internal val StudyBodyLineHeight = 34.sp
