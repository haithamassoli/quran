package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.RevelationPlace
import io.github.haithamassoli44.quran.core.mushaf.JuzEntry
import io.github.haithamassoli44.quran.core.mushaf.MushafPage
import io.github.haithamassoli44.quran.core.mushaf.QuarterEntry
import io.github.haithamassoli44.quran.core.mushaf.SurahEntry
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository
import io.github.haithamassoli44.quran.data.pack.DataPack
import io.github.haithamassoli44.quran.data.pack.DataPackState
import kotlinx.coroutines.flow.MutableStateFlow

/** A pack whose state the test sets; [ensureInstalled] makes a checking pack ready, like an installed one. */
internal class FakeDataPack(
    initial: DataPackState = DataPackState.Checking,
) : DataPack {
    override val state = MutableStateFlow(initial)
    var installCalls = 0

    override suspend fun ensureInstalled() {
        installCalls++
        if (state.value == DataPackState.Checking) state.value = DataPackState.Ready
    }
}

/** Every page is [page10Line3] renumbered; [failingPages] throw. */
internal class FakeMushafRepository(
    private val surahNames: Map<Int, String> = mapOf(2 to "البقرة", 112 to "الإخلاص", 113 to "الفلق"),
) : MushafRepository {
    val failingPages = mutableSetOf<Int>()
    val headerSurahs = mutableMapOf<Int, List<Int>>()

    override suspend fun page(number: Int): MushafPage {
        check(number !in failingPages) { "Broken page $number" }
        val page = page10Line3(number)
        return headerSurahs[number]?.let { page.copy(headerSurahs = it) } ?: page
    }

    override suspend fun surahs(): List<SurahEntry> =
        surahNames.map { (number, name) ->
            SurahEntry(number, name, "", 1, RevelationPlace.MAKKAH, 1, 1, 0)
        }

    override suspend fun juzs(): List<JuzEntry> = emptyList()

    override suspend fun quarters(): List<QuarterEntry> = emptyList()

    override suspend fun pageOf(ayah: AyahKey): Int = 1
}
