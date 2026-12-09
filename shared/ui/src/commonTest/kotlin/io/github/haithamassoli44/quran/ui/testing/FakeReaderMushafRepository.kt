package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.RevelationPlace
import io.github.haithamassoli44.quran.core.mushaf.JuzEntry
import io.github.haithamassoli44.quran.core.mushaf.MushafPage
import io.github.haithamassoli44.quran.core.mushaf.QuarterEntry
import io.github.haithamassoli44.quran.core.mushaf.SurahEntry
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository

/**
 * A mushaf for the reader tests: every page is [page10Line3] renumbered, with the header surahs a test sets in
 * [headerSurahs]; [failingPages] throw, and so do the indexes once [failingIndexes] is set.
 */
internal class FakeReaderMushafRepository(
    private val surahNames: Map<Int, String> = mapOf(2 to "البقرة", 112 to "الإخلاص", 113 to "الفلق"),
) : MushafRepository {
    val failingPages = mutableSetOf<Int>()
    val headerSurahs = mutableMapOf<Int, List<Int>>()
    var failingIndexes = false

    override suspend fun page(number: Int): MushafPage {
        check(number !in failingPages) { "Broken page $number" }
        val page = page10Line3(number)
        return headerSurahs[number]?.let { page.copy(headerSurahs = it) } ?: page
    }

    override suspend fun surahs(): List<SurahEntry> =
        surahNames.also { check(!failingIndexes) { "Broken index" } }.map { (number, name) ->
            SurahEntry(number, name, "", 1, RevelationPlace.MAKKAH, 1, 1, 0)
        }

    override suspend fun juzs(): List<JuzEntry> {
        check(!failingIndexes) { "Broken index" }
        return listOf(JuzEntry(1, "الجزء الأول", AyahKey(1, 1), startPage = 1))
    }

    override suspend fun quarters(): List<QuarterEntry> = emptyList()

    override suspend fun pageOf(ayah: AyahKey): Int = 1
}
