package com.haithamassoli.aywabayan.ui.study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

/** A passage as an annotation keeps it, for display ([passageText]). */
@Composable
internal fun rememberPassage(text: String): AnnotatedString {
    val styles = rememberStudyTextStyles()
    return remember(text, styles) { passageText(text, styles) }
}

/**
 * [text] without markup, a passage as an annotation keeps it, with the Quran quotations in it (`﴿…﴾`, which a passage
 * never cuts) in the Quran's font. They keep the colour of the text: the passage lies on its highlight's.
 */
internal fun passageText(
    text: String,
    styles: StudyTextStyles,
): AnnotatedString =
    buildAnnotatedString {
        var start = 0
        for (match in QUOTATION.findAll(text)) {
            append(text.substring(start, match.range.first))
            withStyle(SpanStyle(fontFamily = styles.quran.fontFamily)) {
                appendBracketed(match.value, styles.quranWords)
            }
            start = match.range.last + 1
        }
        append(text.substring(start))
    }

private val QUOTATION = Regex("$QURAN_OPEN[^$QURAN_OPEN$QURAN_CLOSE]*$QURAN_CLOSE")
