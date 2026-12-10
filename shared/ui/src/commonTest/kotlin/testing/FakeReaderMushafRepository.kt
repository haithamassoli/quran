package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.RevelationPlace
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.QuarterEntry
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository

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
