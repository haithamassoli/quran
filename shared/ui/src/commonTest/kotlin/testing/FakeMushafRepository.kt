package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.mushaf.LineType
import com.haithamassoli.aywabayan.core.mushaf.MushafLine
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.PageAyah
import com.haithamassoli.aywabayan.core.mushaf.QuarterEntry
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry
import com.haithamassoli.aywabayan.core.mushaf.WordBox
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository

/**
 * An in-memory mushaf. [pages] lists the ayahs of each page that tests open; other pages have none.
 * With [failing] set every call throws, like a broken pack.
 */
internal class FakeMushafRepository(
    private val surahs: List<SurahEntry> = TestIndex.surahs,
    private val juzs: List<JuzEntry> = TestIndex.juzs,
    private val quarters: List<QuarterEntry> = TestIndex.quarters,
    private val pages: Map<Int, List<AyahKey>> = emptyMap(),
    /** The printed words of the pages whose lines a test reads. */
    private val words: Map<Int, List<WordRef>> = emptyMap(),
    var failing: Boolean = false,
) : MushafRepository {
    override suspend fun page(number: Int): MushafPage {
        check(!failing) { "broken pack" }
        return MushafPage(
            number = number,
            juz = 1,
            juzTitle = "الجزء الأول",
            headerSurahs = emptyList(),
            startingQuarter = null,
            lines =
                words[number]
                    ?.let { printed ->
                        listOf(MushafLine(1, LineType.TEXT, false, printed.map { WordBox(it, 0f, 0f) }))
                    }.orEmpty(),
            ayahs = pages[number].orEmpty().map { PageAyah(key = it, section = 0, segments = emptyList()) },
            markers = emptyList(),
            surahHeaders = emptyList(),
        )
    }

    override suspend fun surahs(): List<SurahEntry> = surahs.also { check(!failing) { "broken pack" } }

    override suspend fun juzs(): List<JuzEntry> = juzs.also { check(!failing) { "broken pack" } }

    override suspend fun quarters(): List<QuarterEntry> = quarters.also { check(!failing) { "broken pack" } }

    override suspend fun pageOf(ayah: AyahKey): Int {
        check(!failing) { "broken pack" }
        return pages.entries.firstOrNull { ayah in it.value }?.key ?: error("$ayah is on no test page")
    }
}
