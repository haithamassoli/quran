package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.font.FontFamily
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.util.LruMap
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage

/**
 * The pages of the reading zoom as text ([reflowPage]), read from [study] and the last few of them kept at hand, so
 * turning back to a page or spreading on it again shows its text in the first frame.
 *
 * Asked from composition, on the main thread, where [load] also resumes; the kept pages are only touched there.
 */
internal class ReflowPages(
    private val study: StudyRepository,
    private val logger: Logger,
) {
    private val pages = LruMap<Int, ReflowPage>(CAPACITY)

    // The basmala's text (1:1), read once.
    private var basmala: String? = null

    fun cached(number: Int): ReflowPage? = pages[number]

    /** The text of [page]; `null` when its ayahs cannot be read (the error is logged). */
    suspend fun load(page: MushafPage): ReflowPage? {
        pages[page.number]?.let { return it }
        val keys = page.ayahs.map { it.key }
        val texts = ayahTexts(keys)
        val opening = basmala ?: readBasmala()?.also { basmala = it }
        return reflowPage(page, texts, opening)?.also { pages[page.number] = it }
    }

    /** One query for the ayahs of each surah on the page, as the text mushaf reads them. */
    private suspend fun ayahTexts(keys: List<AyahKey>): Map<AyahKey, String> =
        buildMap {
            keys.groupBy { it.surah }.forEach { (surah, ayahs) ->
                val range = ayahs.minOf { it.ayah }..ayahs.maxOf { it.ayah }
                logger
                    .loadOrNull("texts of $surah:$range") { study.ayahTexts(surah, range) }
                    ?.forEach { put(it.key, it.uthmani) }
            }
        }

    private suspend fun readBasmala(): String? =
        logger.loadOrNull("basmala") { study.ayahTexts(1, 1..1) }?.firstOrNull()?.uthmani

    private companion object {
        const val CAPACITY = 8
    }
}

/** The text a page shows in the zoom, and where it comes from. */
internal class PageReflow(
    val zoom: ReadingZoom,
    val scale: Float,
    val pages: ReflowPages,
    val font: FontFamily,
)

/** What the pages show of [zoom] now: `null` while the printed pages show, or until the Hafs font is loaded. */
@Composable
internal fun rememberPageReflow(
    zoom: ReadingZoom?,
    pages: ReflowPages?,
): PageReflow? {
    // Read while composing the pages: the text replaces the printed pages while it shows.
    val scale = zoom?.scale
    // Loaded with the pages that can zoom, so the text comes in the size it will keep: laid out first in another
    // font, it would grow under the fingers once this one arrived.
    val hafs = if (zoom != null) rememberPackFont(PackFont.HAFS) else null
    return if (scale != null && pages != null &&
        hafs != null
    ) {
        zoom?.let { PageReflow(it, scale, pages, hafs) }
    } else {
        null
    }
}

/** A page's text for the zoom, as far as it is read. */
internal sealed interface Reflowed {
    /** The page the state is of; `null` while it is read. */
    val page: ReaderPage?

    data object Reading : Reflowed {
        override val page: ReaderPage? = null
    }

    /** The text could not be read, or an ayah of it is missing: the printed page stays. */
    class Missing(
        override val page: ReaderPage,
    ) : Reflowed

    class Shown(
        override val page: ReaderPage,
        val reflow: ReflowPage,
    ) : Reflowed
}

/** The text of [page] for the zoom: kept from before if it was read lately. */
@Composable
internal fun rememberReflow(
    page: ReaderPage?,
    pages: ReflowPages,
): Reflowed {
    val read by produceState<Reflowed>(Reflowed.Reading, page, pages) {
        if (page != null) value = pages.load(page.page)?.let { Reflowed.Shown(page, it) } ?: Reflowed.Missing(page)
    }
    val cached = page?.let { shown -> pages.cached(shown.page.number)?.let { Reflowed.Shown(shown, it) } }
    // What was read for the page before this one is not this page's.
    return cached ?: read.takeIf { page != null && it.page === page } ?: Reflowed.Reading
}
