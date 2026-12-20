package com.haithamassoli.aywabayan.ui.reader

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.util.LruMap
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage

/**
 * The pages the pager draws, read from [mushaf] with their header text, and the last few of them kept at hand.
 *
 * The pager asks from composition, on the main thread, where [load] also resumes; the kept pages are only touched
 * there and need no lock.
 */
internal class ReaderPages(
    private val mushaf: MushafRepository,
    private val logger: Logger,
) {
    // The pager composes three pages; the rest are the last few it turned away from.
    private val pages = LruMap<Int, ReaderPage>(CAPACITY)

    // The header names of the 114 surahs, built once rather than for every page read.
    private var surahNames: Map<Int, String>? = null

    /**
     * Page [number] if it was loaded lately, without waiting; `null` otherwise. A page that comes back into
     * composition (the mushaf after the tafsir mode, the reader after another screen) starts from it and draws its
     * text in its first frame, rather than a frame or two later after a round trip to the database thread.
     */
    fun cached(number: Int): ReaderPage? = pages[number]

    suspend fun pageOf(ayah: AyahKey): Int? = logger.loadOrNull("page of $ayah") { mushaf.pageOf(ayah) }

    /**
     * The page that prints [word]. An ayah is filed under the page it starts on, and many run on to the next one:
     * a word missing from the first page is looked for on the next. One printed on neither (a numbering Tilawa and
     * the page do not share) stays with the ayah's first page rather than turning away from it.
     */
    suspend fun pageOf(word: WordRef): Int? {
        val first = pageOf(word.ayah) ?: return null
        val onNext = prints(first, word) == false && first < Mushaf.PAGE_COUNT && prints(first + 1, word) == true
        return if (onNext) first + 1 else first
    }

    /** Whether page [number] prints [word]; `null` when the page cannot be read. */
    private suspend fun prints(
        number: Int,
        word: WordRef,
    ): Boolean? = load(number)?.page?.lines?.any { line -> line.words.any { it.word == word } }

    /** Loads page [number] with its header text; `null` when it cannot be read (the error is logged). */
    suspend fun load(number: Int): ReaderPage? =
        pages[number] ?: logger
            .loadOrNull("page $number") {
                val page = mushaf.page(number)
                val names =
                    surahNames ?: mushaf.surahs().associate { it.number to it.nameArabic }.also { surahNames = it }
                ReaderPage(page, page.headerSurahs.mapNotNull(names::get).joinToString(" "))
            }?.also { pages[number] = it }

    private companion object {
        const val CAPACITY = 8
    }
}
