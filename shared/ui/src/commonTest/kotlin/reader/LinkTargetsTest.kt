package com.haithamassoli.aywabayan.ui.reader

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.navigation.AppLink
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository
import com.haithamassoli.aywabayan.ui.testing.FakeReaderMushafRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LinkTargetsTest {
    private val mushaf = FakeReaderMushafRepository()

    private suspend fun find(path: String): LinkTarget {
        val link = assertNotNull(AppLink.of("https://quran.assoli.site$path"))
        return assertNotNull(LinkTargets(FakeBookmarkRepository(), mushaf, Logger).find(link))
    }

    @Test
    fun aWordIsOpenedOnlyWhenItsAyahHasIt() =
        runTest {
            // The page of the fake has the words 1 and 2 of 2:63.
            assertEquals(WordRef(AyahKey(2, 63), 2), find("/surah/2/63?word=2").word)
            assertNull(find("/surah/2/63?word=9").word)
            // A page that cannot be read still opens at the ayah, and says so itself.
            mushaf.failingPages += 10
            val target = find("/surah/2/63?word=2")
            assertNull(target.word)
            assertEquals(AyahKey(2, 63), target.key)
        }

    @Test
    fun aTafsirIsOpenedOnlyForTheAyahALinkNames() =
        runTest {
            assertEquals("saadi", find("/surah/2/63?tafsir=saadi").source)
            assertNull(find("/page/50?tafsir=saadi").source)
        }
}
