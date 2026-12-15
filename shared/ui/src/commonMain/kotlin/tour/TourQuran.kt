package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import org.koin.compose.koinInject

/**
 * The ayahs of Al-Fatiha the lessons practise on, read from the pack like every other Quran text of the app. Empty
 * while loading and without a pack; the lessons then draw abstract lines, as the earlier tour did.
 */
@Composable
internal fun rememberFatiha(): Map<Int, String> {
    val study = koinInject<StudyRepository>()
    val logger = koinInject<Logger>()
    val verses by produceState(emptyMap<Int, String>(), study) {
        val loaded = mutableMapOf<Int, String>()
        for (ayah in 1..FATIHA_AYAHS) {
            val key = AyahKey.of(1, ayah) ?: continue
            val text = logger.loadOrNull("tour ayah") { study.ayah(key)?.textUthmani?.withoutQuranMarks() }
            if (text != null) loaded[ayah] = text
        }
        value = loaded
    }
    return verses
}

/** The style of Quran text in the lessons: the pack's Hafs font, or the default one while it loads. */
@Composable
internal fun quranStyle(size: TextUnit = 19.sp): TextStyle {
    val hafs: FontFamily? = rememberPackFont(PackFont.HAFS)
    return MaterialTheme.typography.bodyLarge.copy(
        fontFamily = hafs,
        fontSize = size,
        lineHeight = 2.em,
        textAlign = TextAlign.Center,
        color = AyWaBayanThemeTokens.colors.quranText,
    )
}

/** Ayahs [from] to [to] with their numbers, or abstract lines when the text is not there. */
@Composable
internal fun QuranLines(
    verses: Map<Int, String>,
    from: Int,
    to: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = quranStyle(),
    lineHeight: Dp = 34.dp,
) {
    val numbers = from..to
    if (numbers.all { it in verses }) {
        Text(
            numbers.joinToString(" ") { withAyahNumber(verses.getValue(it), it) },
            modifier.fillMaxWidth(),
            style = style,
        )
    } else {
        SampleLines(numbers.count(), modifier.fillMaxWidth().heightIn(min = lineHeight * numbers.count()))
    }
}

/**
 * The ayah followed by its number, as the rest of the app writes it: the Hafs font draws a run of Arabic-Indic
 * digits as the mushaf's medallion, so brackets around it would only add stray marks. The no-break space keeps the
 * number from wrapping onto a line alone.
 */
internal fun withAyahNumber(
    text: String,
    ayah: Int,
): String = "$text\u00A0${ayah.toArabicIndicDigits()}"

/**
 * The ayah number of a 48dp button. The Hafs font draws the digits as the mushaf's medallion with the digits small
 * inside it, so the medallion is set large enough to read them; the button grows with it at large font sizes.
 */
@Composable
internal fun AyahMedallion(
    ayah: Int,
    color: Color,
) {
    Text(
        ayah.toArabicIndicDigits(),
        Modifier.padding(4.dp),
        style = quranStyle(MEDALLION_SIZE).copy(lineHeight = MEDALLION_LINE),
        color = color,
    )
}

/** Abstract word groups stand in for the text when the pack cannot give it. */
@Composable
internal fun SampleLines(
    lines: Int,
    modifier: Modifier = Modifier,
    color: Color = AyWaBayanThemeTokens.colors.quranText,
) {
    val ink = color.copy(alpha = SAMPLE_ALPHA)
    Canvas(modifier.clearAndSetSemantics {}) {
        val space = size.height / (lines + 1)
        val unit = size.width / SAMPLE_UNITS
        repeat(lines) { line ->
            val y = space * (line + 1)
            var x = size.width
            var word = line
            while (x > unit) {
                val width = minOf(x, unit * (3 + word % SAMPLE_WIDTHS))
                drawLine(ink, Offset(x, y), Offset(x - width, y), 5.dp.toPx(), StrokeCap.Round)
                x -= width + unit
                word += 2
            }
        }
    }
}

private const val FATIHA_AYAHS = 7
private val MEDALLION_SIZE = 30.sp
private val MEDALLION_LINE = 1.2.em
private const val SAMPLE_ALPHA = 0.38f
private const val SAMPLE_UNITS = 32
private const val SAMPLE_WIDTHS = 5
