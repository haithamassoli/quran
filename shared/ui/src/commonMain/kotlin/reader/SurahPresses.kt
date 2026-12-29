package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.reader.rendering.PlacedText
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage
import com.haithamassoli.aywabayan.ui.reader.rendering.SurahPlace
import com.haithamassoli.aywabayan.ui.reader.rendering.surahAt
import com.haithamassoli.aywabayan.ui.reader.rendering.surahPlaces

/**
 * What a press on a surah's name does, on the drawn page and over the text of its ayahs: both open its card
 * ([com.haithamassoli.aywabayan.ui.study.SurahInfoSheet]).
 *
 * @param tap `null` where a tap on the page is for the bars wherever it lands: while the page moves by itself, whose
 *   controls a reader reaches for without aiming, and on the drawn page beside its text.
 */
@Immutable
internal class SurahPresses(
    val longPress: (page: Int, surah: Int) -> Unit,
    val tap: ((page: Int, surah: Int) -> Unit)?,
)

/** The surahs a drawn page names, and where: its presses and a screen reader look for them here. */
@Immutable
internal class SurahNames(
    private val page: ReaderPage,
    private val geometry: PageGeometry,
    val places: List<SurahPlace>,
    private val touchSize: Int,
) {
    val pageNumber: Int get() = page.page.number

    /** Opens the surah a press at [at] is for with [open], and says whether there was one. */
    fun press(
        at: Offset,
        open: ((page: Int, surah: Int) -> Unit)?,
    ): Boolean {
        val surah = open?.let { page.surahAt(places, geometry, at.x, at.y, touchSize) }
        if (surah != null) open(pageNumber, surah)
        return surah != null
    }
}

/** @param names the header of the page as measured for this [geometry]; `null` until it is. */
@Composable
internal fun rememberSurahNames(
    page: ReaderPage?,
    geometry: PageGeometry,
    names: PlacedText?,
): SurahNames? {
    val touchSize = with(LocalDensity.current) { SurahTouchSize.roundToPx() }
    return remember(page, geometry, names, touchSize) {
        page?.let { SurahNames(it, geometry, it.surahPlaces(geometry, names), touchSize) }
    }
}

/**
 * @param onTaps whether a tap opens the card too ([SurahPresses.tap]).
 * @param buzz for the long press of a page that is drawn; the text's own long press buzzes by itself.
 */
@Composable
internal fun rememberSurahPresses(
    open: (page: Int, surah: Int) -> Unit,
    onTaps: Boolean,
    buzz: HapticFeedback? = null,
): SurahPresses =
    remember(open, onTaps, buzz) {
        val longPress = { page: Int, surah: Int ->
            buzz?.performHapticFeedback(HapticFeedbackType.LongPress)
            open(page, surah)
        }
        SurahPresses(longPress, open.takeIf { onTaps })
    }

/** How far around its centre a surah's name takes a press, where no text stands in the way: a finger's width. */
private val SurahTouchSize = 48.dp
