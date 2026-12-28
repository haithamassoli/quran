package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.TextZoom
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.scaledLineHeight
import com.haithamassoli.aywabayan.ui.designsystem.textBase
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.similar.SimilarMarks
import com.haithamassoli.aywabayan.ui.similar.boxesOf
import com.haithamassoli.aywabayan.ui.similar.drawSimilarLine
import com.haithamassoli.aywabayan.ui.similar.rangesIn

/**
 * The ayah in the Hafs font, ending with its number as the mushaf's medallion (see
 * [com.haithamassoli.aywabayan.ui.study.AyahCard]), on the page background as in the Ayah app. Without its text,
 * the ayah is named instead. [large] when the ayahs are the whole page (the text mushaf). The sizes are in `sp`,
 * so the text grows with the system's font size, and with the size the reader pinched ([zoom]).
 */
@Composable
internal fun AyahText(
    page: Int,
    key: AyahKey,
    text: String?,
    hafs: FontFamily?,
    selected: Boolean,
    large: Boolean,
    zoom: TextZoom,
    presses: AyahPresses,
    followed: FollowedWord? = null,
) {
    val colors = AyWaBayanThemeTokens.colors
    val scale = zoom.scale * textBase(LocalWindowShape.current)
    val reveal = remember { BringIntoViewRequester() }
    // Without tafsir cards between them, the ayahs need less room to stand apart.
    val above = if (large) 12.dp else 20.dp
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val modifier =
        Modifier
            .fillMaxWidth()
            .ayahPresses(page, key, text, presses, zoom, above) { layout }
            // The selection is a rounded card in line with the tafsir cards, 12 dp from the sides; the text keeps
            // its 24 dp from the edge of the screen.
            .padding(horizontal = SelectionMargin)
            .background(
                if (selected) colors.quranSelection else Color.Transparent,
                MaterialTheme.shapes.large,
            ).padding(horizontal = TextMargin - SelectionMargin, vertical = above)
            .bringIntoViewRequester(reveal)
            .similarLines(key, text, presses.similar) { layout }
    if (text == null) {
        Text(
            text = key.arabicReference(),
            fontSize = 18.sp * scale,
            lineHeight = scaledLineHeight(scale),
            color = colors.secondaryText,
            modifier = modifier,
        )
    } else {
        val range = followed?.wordIn(key)?.let { printedWordRange(key, text, it) }
        val tint = colors.quranTint.copy(alpha = FOLLOWED_WORD_ALPHA)
        val shown =
            remember(text, key, range, tint) {
                buildAnnotatedString {
                    append(text)
                    append(' ')
                    append(key.ayah.toArabicIndicDigits())
                    if (range != null) addStyle(SpanStyle(background = tint), range.first, range.last + 1)
                }
            }
        if (followed != null && range != null) FollowedWordInView(reveal, { layout }, range, followed)
        Text(
            text = shown,
            // Not the interface font of the theme while the pack font loads.
            fontFamily = hafs ?: FontFamily.Default,
            fontSize = ayahFontSize(large) * scale,
            lineHeight = ayahFontSize(large) * 2 * scale,
            color = colors.text,
            modifier = modifier,
            onTextLayout = { layout = it },
        )
    }
}

/** The lines under the words that tell the ayah from those like it, at the foot of their lines of text. */
@Composable
private fun Modifier.similarLines(
    key: AyahKey,
    text: String?,
    similar: SimilarMarks?,
    layout: () -> TextLayoutResult?,
): Modifier {
    val ranges = remember(key, text, similar) { text?.let { similar?.rangesIn(key, it) }.orEmpty() }
    if (ranges.isEmpty()) return this
    val colors = AyWaBayanThemeTokens.colors
    return drawWithCache {
        val boxes = layout()?.boxesOf(ranges).orEmpty()
        onDrawBehind {
            for (box in boxes) drawSimilarLine(box.left, box.right, box.bottom - box.height * LINE_ABOVE_FOOT, colors)
        }
    }
}

private val SelectionMargin = 12.dp
internal val TextMargin = 24.dp

/** Light enough that the letters and their marks stay as legible as around them, in every theme. */
private const val FOLLOWED_WORD_ALPHA = 0.32f

/** A line of text is twice as high as its letters: this near its foot the line is below their lowest marks. */
private const val LINE_ABOVE_FOOT = 0.06f
