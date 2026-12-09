package io.github.haithamassoli44.quran.data.mushaf

import androidx.sqlite.SQLiteException
import androidx.sqlite.execSQL
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.RevelationPlace
import io.github.haithamassoli44.quran.core.mushaf.AyahMarker
import io.github.haithamassoli44.quran.core.mushaf.AyahSegment
import io.github.haithamassoli44.quran.core.mushaf.JuzEntry
import io.github.haithamassoli44.quran.core.mushaf.LineType
import io.github.haithamassoli44.quran.core.mushaf.PageAyah
import io.github.haithamassoli44.quran.core.mushaf.QuarterEntry
import io.github.haithamassoli44.quran.core.mushaf.QuarterStart
import io.github.haithamassoli44.quran.core.mushaf.SurahEntry
import io.github.haithamassoli44.quran.core.mushaf.SurahHeaderFrame
import io.github.haithamassoli44.quran.core.mushaf.WordBox
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.data.sqlite.FixtureDatabases
import io.github.haithamassoli44.quran.data.sqlite.ReadOnlyDatabase
import io.github.haithamassoli44.quran.data.sqlite.coreFixtureRows
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SqliteMushafRepositoryTest {
    private val file = FixtureDatabases.create("core.sql", coreFixtureRows)
    private var opens = 0
    private val database =
        ReadOnlyDatabase {
            opens++
            file.path
        }
    private val repository = SqliteMushafRepository(database)

    @AfterTest
    fun closeDatabase() = runBlocking<Unit> { database.close() }

    @Test
    fun aPageHasFifteenTypedLineSlots() =
        runTest {
            val page = repository.page(2)

            assertEquals((1..15).toList(), page.lines.map { it.number })
            assertEquals(LineType.SURAH_HEADER, page.lines[0].type)
            assertEquals(LineType.BASMALA, page.lines[1].type)
            assertTrue(page.lines.drop(2).all { it.type == LineType.TEXT })
            assertEquals(listOf(15), page.lines.filter { it.isEmpty }.map { it.number })
        }

    @Test
    fun theBasmalaOfAlBaqarahIsWordsOneToFourOfItsFirstAyah() =
        runTest {
            val basmala = repository.page(2).lines[1]

            assertEquals((1..4).map { WordRef(AyahKey(2, 1), it) }, basmala.words.map { it.word })
            assertEquals(WordBox(WordRef(AyahKey(2, 1), 1), left = 0.7f, right = 0.8f), basmala.words.first())
        }

    @Test
    fun wordsAreOrderedRightToLeftWithinTheirLine() =
        runTest {
            val page = repository.page(2)

            assertEquals(
                listOf(WordRef(AyahKey(2, 1), 5), WordRef(AyahKey(2, 2), 1), WordRef(AyahKey(2, 2), 2)),
                page.lines[2].words.map { it.word },
            )
            assertEquals(listOf(WordRef(AyahKey(2, 5), 1)), page.lines[13].words.map { it.word })
            assertEquals(emptyList(), page.lines[0].words)
            assertEquals(emptyList(), page.lines[14].words)
        }

    @Test
    fun ayahsAreInReadingOrderWithOneSegmentPerLine() =
        runTest {
            val page = repository.page(2)

            assertEquals(
                listOf(
                    PageAyah(
                        AyahKey(2, 1),
                        section = 0,
                        segments = listOf(AyahSegment(2, 0.25f, 0.8f), AyahSegment(3, 0.79f, 0.95f)),
                    ),
                    PageAyah(AyahKey(2, 2), section = 1, segments = listOf(AyahSegment(3, 0.05f, 0.71f))),
                    PageAyah(AyahKey(2, 5), section = 1, segments = listOf(AyahSegment(14, 0.05f, 0.9f))),
                ),
                page.ayahs,
            )
            assertTrue(page.ayahs[0].isShadedSection)
            assertFalse(page.ayahs[1].isShadedSection)
        }

    @Test
    fun anAyahSpanningTwoPagesHasItsMarkerOnlyWhereItEnds() =
        runTest {
            val first = repository.page(2)
            val second = repository.page(3)

            assertEquals(listOf(AyahKey(2, 1), AyahKey(2, 2)), first.markers.map { it.ayah })
            assertEquals(AyahMarker(AyahKey(2, 1), line = 3, centerX = 0.77f, centerY = 0.55f), first.markers[0])
            assertEquals(listOf(AyahKey(2, 5), AyahKey(2, 6)), second.ayahs.map { it.key })
            assertEquals(listOf(AyahSegment(1, 0.5f, 0.95f)), second.ayahs[0].segments)
            assertEquals(listOf(AyahKey(2, 5)), second.markers.map { it.ayah })
        }

    @Test
    fun theHeaderAndFooterComeFromThePageRow() =
        runTest {
            val first = repository.page(2)
            val second = repository.page(3)

            assertEquals(1, first.juz)
            assertEquals("الجزء الأول", first.juzTitle)
            assertEquals(listOf(2), first.headerSurahs)
            assertNull(first.startingQuarter)
            assertEquals(listOf(SurahHeaderFrame(surah = 2, line = 1, centerY = 0.5f)), first.surahHeaders)

            assertEquals(QuarterStart(quarter = 2, title = "٢/٤ الحزب ١"), second.startingQuarter)
            assertEquals(emptyList(), second.surahHeaders)
            assertTrue(second.isRight)
        }

    @Test
    fun pagesAreCached() =
        runTest {
            assertSame(repository.page(2), repository.page(2))
        }

    @Test
    fun pagesOutsideTheMushafAreRejected() =
        runTest {
            assertFailsWith<IllegalArgumentException> { repository.page(0) }
            assertFailsWith<IllegalArgumentException> { repository.page(605) }
        }

    @Test
    fun theIndexListsAreMapped() =
        runTest {
            assertEquals(
                SurahEntry(
                    number = 2,
                    nameArabic = "البقرة",
                    nameTransliterated = "Al-Baqarah",
                    ayahCount = 286,
                    revelationPlace = RevelationPlace.MADINAH,
                    startPage = 2,
                    endPage = 49,
                    titleCodePoint = 59394,
                ),
                repository.surahs()[1],
            )
            assertEquals(RevelationPlace.MAKKAH, repository.surahs()[0].revelationPlace)
            assertEquals(JuzEntry(2, "الجزء الثاني", AyahKey(2, 142), 22), repository.juzs()[1])
            assertEquals(
                QuarterEntry(2, 1, 1, 2, "٢/٤ الحزب ١", AyahKey(2, 6), 3, "إِنَّ ٱلَّذِينَ كَفَرُوا۟"),
                repository.quarters()[1],
            )
        }

    @Test
    fun pageOfFindsWhereAnAyahStarts() =
        runTest {
            assertEquals(2, repository.pageOf(AyahKey(2, 5)))
            assertEquals(3, repository.pageOf(AyahKey(2, 6)))
            assertFailsWith<IllegalStateException> { repository.pageOf(AyahKey(114, 6)) }
        }

    @Test
    fun theDatabaseIsOpenedLazilyOnceAndReadOnly() =
        runTest {
            assertEquals(0, opens)

            repository.surahs()
            repository.page(3)

            assertEquals(1, opens)
            assertFailsWith<SQLiteException> { database.read { it.execSQL("DELETE FROM surah") } }
        }
}
