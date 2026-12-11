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
 * its ornate brackets are not, as the font has no glyphs for them. Until the pack font is loaded ([hafs] `null`),
 * quotations use the default font.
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
)

@Composable
internal fun rememberStudyTextStyles(hafs: FontFamily? = rememberPackFont(PackFont.HAFS)): StudyTextStyles {
    val colors = AyWaBayanThemeTokens.colors
    return remember(colors, hafs) {
        StudyTextStyles(
            quran = SpanStyle(color = colors.tafsirReference),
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
                    withStyle(styles.quran) {
                        append(QURAN_OPEN)
                        withStyle(styles.quranWords) {
                            append(span.text.removeSurrounding("$QURAN_OPEN", "$QURAN_CLOSE"))
                        }
                        append(QURAN_CLOSE)
                    }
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
private fun footnoteMarker(number: Int): String = "(${number.toArabicIndicDigits()})"

/**
 * Long study text in the reading size, followed by its footnotes (if any) in a smaller size under a hairline,
 * each starting with the marker it belongs to. Laid out whole: in a lazy list, show [StudyDocument.cardParts] as
 * items with [StudyCardPartText] instead.
 */
@Composable
internal fun StudyTextBlock(
    raw: String,
    modifier: Modifier = Modifier,
) {
    val styles = rememberStudyTextStyles()
    val parts = remember(raw) { studyDocument(raw, chunked = false).cardParts() }
    Column(modifier) {
        parts.forEach { StudyCardPartText(it, styles) }
    }
}

/**
 * One [part] of a study text's card: a chunk of the running text in the reading size, or a footnote in a smaller
 * size, 12 dp under what comes before it, and the first one under a hairline. Stacked, the parts of a text look as
 * one text with its notes.
 */
@Composable
internal fun StudyCardPartText(
    part: StudyCardPart,
    styles: StudyTextStyles,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    when (part) {
        is StudyCardPart.Text -> {
            Text(
                text = remember(part.chunk, styles) { part.chunk.styled(styles) },
                fontSize = StudyBodyFontSize,
                lineHeight = StudyBodyLineHeight,
                color = colors.text,
                modifier = modifier,
            )
        }

        is StudyCardPart.Footnote -> {
            Column(modifier.padding(top = FootnoteGap)) {
                if (part.number == 1) {
                    CardDivider()
                    Spacer(Modifier.height(FootnoteGap))
                }
                Text(
                    text = remember(part, styles) { footnoteLine(part.number, part.note.styled(styles), styles) },
                    fontSize = 14.sp,
                    lineHeight = 24.sp,
                    color = colors.secondaryText,
                )
            }
        }
    }
}

private val FootnoteGap = 12.dp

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
