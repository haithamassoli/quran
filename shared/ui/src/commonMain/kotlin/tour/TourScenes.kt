package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_search
import com.haithamassoli.aywabayan.ui.resources.ic_touch
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.reader_reading
import com.haithamassoli.aywabayan.ui.resources.tour_listen_alafasy
import com.haithamassoli.aywabayan.ui.resources.tour_listen_husary
import com.haithamassoli.aywabayan.ui.resources.tour_listen_minshawi
import com.haithamassoli.aywabayan.ui.resources.tour_listen_position
import com.haithamassoli.aywabayan.ui.resources.tour_listen_privacy
import com.haithamassoli.aywabayan.ui.resources.tour_listen_recite
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_next
import com.haithamassoli.aywabayan.ui.resources.tour_read_place
import com.haithamassoli.aywabayan.ui.resources.tour_read_surah
import com.haithamassoli.aywabayan.ui.resources.tour_study_tafsir
import com.haithamassoli.aywabayan.ui.resources.tour_study_word
import com.haithamassoli.aywabayan.ui.resources.tour_study_word_body
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * The pictures of the feature pages: small, still copies of the reader's own surfaces in the current theme. They
 * draw Al-Fatiha from the pack, or abstract lines without it. They are decorative; the page's title and lines say
 * what each shows, so the tour clears their semantics.
 */

/** The reading page: a clean mushaf page, its bar, and the result of a search by page number. */
@Composable
internal fun ReadScene(verses: Map<Int, String>) {
    val colors = AyWaBayanThemeTokens.colors
    Box(Modifier.widthIn(max = SCENE_WIDTH).fillMaxWidth()) {
        PracticeCard(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 30.dp)) {
            Column {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(colors.quranBars)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(Res.string.reader_reading),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.tint,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(painterResource(Res.drawable.ic_search), null, Modifier.size(22.dp), tint = colors.tint)
                        Icon(painterResource(Res.drawable.ic_bookmark), null, Modifier.size(22.dp), tint = colors.tint)
                    }
                }
                Text(
                    stringResource(Res.string.tour_read_surah),
                    Modifier
                        .padding(start = 18.dp, end = 18.dp, top = 16.dp)
                        .fillMaxWidth()
                        .border(1.5.dp, colors.quranHeaderText, RoundedCornerShape(10.dp))
                        .padding(vertical = 4.dp),
                    style = quranStyle(17.sp).copy(lineHeight = 1.6.em),
                    color = colors.quranHeaderText,
                )
                // Three ayahs leave the page's lower corner free for the search result that floats over it.
                QuranLines(
                    verses,
                    from = 1,
                    to = 3,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 40.dp),
                    style = quranStyle(18.sp),
                )
            }
        }
        // In the RTL layout End is the left edge: the result floats over the page's lower left corner.
        FloatingNote(
            Res.drawable.ic_search,
            stringResource(Res.string.reader_page_number, EXAMPLE_PAGE.toArabicIndicDigits()),
            stringResource(Res.string.tour_read_place),
            Modifier.align(Alignment.BottomEnd),
        )
    }
}

/** The study page: an ayah with the bookmark colours, its tafsir, and the long press that studies a word. */
@Composable
internal fun StudyScene(verses: Map<Int, String>) {
    Column(
        Modifier.widthIn(max = SCENE_WIDTH).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BookmarkedAyah(verses)
        TafsirCard()
        FloatingNote(
            Res.drawable.ic_touch,
            stringResource(Res.string.tour_study_word),
            stringResource(Res.string.tour_study_word_body),
        )
    }
}

/** An ayah with the bookmark colours under it. */
@Composable
private fun BookmarkedAyah(verses: Map<Int, String>) {
    val tokens = AyWaBayanThemeTokens.colors
    PracticeCard {
        Column(
            Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            QuranLines(verses, from = 2, to = 2, style = quranStyle(20.sp))
            val swatches = listOf(tokens.bookmarkRed, tokens.bookmarkYellow, tokens.bookmarkGreen, tokens.bookmarkBlue)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                swatches.forEachIndexed { index, swatch ->
                    // The chosen colour has a ring, so the choice does not rest on hue alone.
                    val ring =
                        if (index == CHOSEN_SWATCH) {
                            Modifier.border(2.dp, swatch.icon, CircleShape).padding(4.dp)
                        } else {
                            Modifier
                        }
                    Box(ring.size(18.dp).background(swatch.icon, CircleShape))
                }
            }
        }
    }
}

/** The tafsir of the ayah, its text drawn as lines. */
@Composable
private fun TafsirCard() {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                painterResource(Res.drawable.ic_reader_tafsir),
                null,
                Modifier.size(20.dp).mirroredInRtl(),
                tint = colors.primary,
            )
            Text(
                stringResource(Res.string.tour_study_tafsir),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
        }
        TAFSIR_LINES.forEach { share ->
            Box(Modifier.fillMaxWidth(share).height(8.dp).background(colors.outlineVariant, CircleShape))
        }
    }
}

/** The memorization page: one ayah shown, the next ones hidden, one word peeked and one marked for review. */
@Composable
internal fun MemorizeScene(verses: Map<Int, String>) {
    val tokens = AyWaBayanThemeTokens.colors
    Box(Modifier.widthIn(max = SCENE_WIDTH).fillMaxWidth()) {
        PracticeCard(Modifier.padding(bottom = 24.dp)) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                QuranLines(verses, from = 2, to = 2, style = quranStyle(20.sp))
                HiddenRow {
                    HiddenWord(74.dp)
                    PeekedWord(verses[PEEKED_AYAH]?.split(' ')?.lastOrNull())
                }
                HiddenRow {
                    HiddenWord(58.dp)
                    HiddenWord(50.dp, marked = tokens.bookmarkOrange.icon)
                    HiddenWord(70.dp)
                }
                HiddenRow {
                    HiddenWord(44.dp)
                    HiddenWord(66.dp)
                    HiddenWord(40.dp)
                }
            }
        }
        Row(
            Modifier
                .align(Alignment.BottomEnd)
                .height(44.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painterResource(Res.drawable.ic_add),
                null,
                Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
            Text(
                stringResource(Res.string.tour_memorize_next),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
private fun HiddenRow(content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

/** A hidden word, as memorization draws it; a marked one has a coloured line under it. */
@Composable
private fun HiddenWord(
    width: Dp,
    marked: Color? = null,
) {
    val line =
        if (marked == null) {
            Modifier
        } else {
            Modifier.drawBehind {
                val y = size.height - 2.dp.toPx()
                drawLine(
                    marked,
                    Offset(6.dp.toPx(), y),
                    Offset(size.width - 6.dp.toPx(), y),
                    3.dp.toPx(),
                    StrokeCap.Round,
                )
            }
        }
    Box(
        Modifier
            .width(width)
            .height(26.dp)
            .background(AyWaBayanThemeTokens.colors.quranSelection, RoundedCornerShape(13.dp))
            .then(line),
    )
}

/** The word a reader peeked at, or a highlighted gap while the pack cannot give it. */
@Composable
private fun PeekedWord(word: String?) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(13.dp)
    if (word == null) {
        Box(Modifier.width(64.dp).height(26.dp).background(colors.primaryContainer, shape))
    } else {
        Text(
            word,
            Modifier.background(colors.primaryContainer, shape).padding(horizontal = 10.dp),
            style = quranStyle(20.sp).copy(lineHeight = 1.5.em),
            color = colors.onPrimaryContainer,
        )
    }
}

/** A small raised card with an icon and two lines, the way the reader's popups look. */
@Composable
private fun FloatingNote(
    icon: DrawableResource,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .shadow(8.dp, shape)
            .background(colors.surfaceContainerHigh, shape)
            .border(1.dp, colors.outlineVariant, shape)
            .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(36.dp).background(colors.primaryContainer, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = colors.primary)
        }
        Column {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

/** The widest a feature picture grows, as in the design. */
internal val SCENE_WIDTH = 320.dp
private val TAFSIR_LINES = listOf(1f, 0.92f, 0.64f)
private const val CHOSEN_SWATCH = 2
private const val EXAMPLE_PAGE = 50
private const val PEEKED_AYAH = 3
