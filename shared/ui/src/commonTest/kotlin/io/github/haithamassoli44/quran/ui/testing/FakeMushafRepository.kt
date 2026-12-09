package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.JuzEntry
import io.github.haithamassoli44.quran.core.mushaf.MushafPage
import io.github.haithamassoli44.quran.core.mushaf.PageAyah
import io.github.haithamassoli44.quran.core.mushaf.QuarterEntry
import io.github.haithamassoli44.quran.core.mushaf.SurahEntry
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository

/**
 * An in-memory mushaf. [pages] lists the ayahs of each page that tests open; other pages have none.
 * With [failing] set every call throws, like a broken pack.
 */
internal class FakeMushafRepository(
    private val surahs: List<SurahEntry> = TestIndex.surahs,
    private val juzs: List<JuzEntry> = TestIndex.juzs,
    private val quarters: List<QuarterEntry> = TestIndex.quarters,
    private val pages: Map<Int, List<AyahKey>> = emptyMap(),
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
            lines = emptyList(),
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
