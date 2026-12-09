package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.JuzEntry
import io.github.haithamassoli44.quran.core.mushaf.MushafPage
import io.github.haithamassoli44.quran.core.mushaf.QuarterEntry
import io.github.haithamassoli44.quran.core.mushaf.SurahEntry
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository

/**
 * A [MushafRepository] for the study tests, which only need [pageOf]; the page and index calls are not used and
 * fail loudly if that changes.
 */
internal class StubMushafRepository(
    private val pages: Map<AyahKey, Int> = emptyMap(),
) : MushafRepository {
    override suspend fun pageOf(ayah: AyahKey): Int = pages[ayah] ?: error("No page for $ayah")

    override suspend fun page(number: Int): MushafPage = error("Not used by the study tests")

    override suspend fun surahs(): List<SurahEntry> = error("Not used by the study tests")

    override suspend fun juzs(): List<JuzEntry> = error("Not used by the study tests")

    override suspend fun quarters(): List<QuarterEntry> = error("Not used by the study tests")
}
