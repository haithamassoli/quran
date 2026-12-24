package com.haithamassoli.aywabayan.ui.widgets

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzKnown
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzRecitation
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.hifz.key
import com.haithamassoli.aywabayan.ui.hifz.sessionItems
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository
import com.haithamassoli.aywabayan.ui.testing.FakeDataPack
import com.haithamassoli.aywabayan.ui.testing.FakeHifzRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class ReadingWidgetsTest : MainDispatcherTest() {
    private val bookmarks = FakeBookmarkRepository()
    private val hifz = FakeHifzRepository()
    private val pack = FakeDataPack()
    private val host = TestHost()

    private fun TestScope.widgets(study: FakeStudyRepository = FakeStudyRepository(ayahs = allAyahs)) =
        ReadingWidgets(host, bookmarks, hifz, study, pack, logger, { TODAY }, backgroundScope)

    @Test
    fun theBookmarkMovedLastComesFirstAndLeadsToItself() =
        runTest {
            val fajr = bookmarks.create("الفجر", BookmarkColor.PURPLE)
            val isha = bookmarks.create("العشاء", BookmarkColor.BLUE)
            bookmarks.create("فارغ", BookmarkColor.RED)
            bookmarks.place(fajr, AyahKey(2, 255))
            bookmarks.place(isha, AyahKey(18, 10))
            widgets().refresh()
            runCurrent()
            assertEquals(listOf("العشاء", "الفجر"), host.cards.map { it.title })

            bookmarks.place(fajr, AyahKey(3, 8))
            runCurrent()
            val first = host.cards.first()
            assertEquals(BookmarkCard("الفجر", "purple", "آل عمران: ٨", "bookmark:$fajr"), first)
        }

    @Test
    fun theDaysAheadHaveTheirOwnPortionsAndFollowTheRecord() =
        runTest {
            val pages = MushafUnits.all.filter { it.page in 582..604 }.map { HifzKnown(it.id, HifzStrength.STRONG) }
            hifz.update { it.after(HifzCommand.Begin(HifzPlan(weekdays = setOf(FIRST, FIRST + 1)), pages), TODAY) }
            val record = hifz.record.value.on(TODAY)
            val said = record.days(TODAY) { items -> items.firstOrNull { !it.done }?.key.orEmpty() }
            assertEquals((TODAY until TODAY + said.size).toList(), said.map { it.day })
            assertTrue(said[0].total > 1)
            assertEquals(0, said[2].total, "not a day of the plan")

            val item = record.sessionItems().first()
            assertEquals(item.key, said[0].detail)
            val recited = HifzRecitation(item.unit, 1, HifzStrength.STRONG, from = item.from, to = item.to)
            val after = record.after(HifzCommand.Recite(listOf(recited)), TODAY)
            val days = after.days(TODAY) { items -> items.firstOrNull { !it.done }?.key.orEmpty() }
            assertEquals(listOf(1, 0), days.take(2).map { it.done })
            assertTrue(days[0].detail != item.key)
        }

    @Test
    fun aReaderWhoHasNotBegunHasNoPortion() =
        runTest {
            assertTrue(
                hifz.record.value
                    .days(TODAY) { "" }
                    .isEmpty(),
            )
        }

    @Test
    fun theAyahsWaitForThePackAndAreDeliveredOnce() =
        runTest {
            val widgets = widgets()
            widgets.refresh()
            runCurrent()
            assertTrue(host.ayahs.isEmpty())
            pack.ensureInstalled()
            runCurrent()
            assertEquals(dailyAyahs.map { it.toString() }, host.ayahs.map { "${it.surah}:${it.ayah}" })

            host.ayahs = emptyList()
            widgets().refresh()
            runCurrent()
            assertTrue(host.ayahs.isEmpty())
        }

    // 35:15 opens a quarter: beside an ayah alone, the sign of it looks like an asterisk in the mushaf's font.
    @Test
    fun theSignOfAQuarterIsLeftOnTheMushafsPage() =
        runTest {
            val key = AyahKey(35, 15)
            val study = AyahStudy(key, "\u06DE\u00A0يَٰٓأَيُّهَا", irab = null, nozool = null, tajweedNotes = null)
            val ayah = FakeStudyRepository(ayahs = mapOf(key to study)).dailyAyah(key, logger)
            assertEquals("يَٰٓأَيُّهَا", ayah?.text)
        }

    // The widget finds a day's ayah by its place: a list with a gap would show every later day another ayah.
    @Test
    fun anAyahThatCannotBeReadHoldsBackTheWholeCycle() =
        runTest {
            pack.ensureInstalled()
            widgets(FakeStudyRepository(ayahs = allAyahs - dailyAyahs[7])).refresh()
            runCurrent()
            assertTrue(host.ayahs.isEmpty())
        }

    // Two months without a repeat; a malformed place in the list would be left out silently.
    @Test
    fun theCycleHasSixtyDifferentAyahsAndNeverTheSameSurahTwoDaysInARow() {
        assertEquals(60, dailyAyahs.toSet().size)
        val days = (TODAY..TODAY + dailyAyahs.size).map { ayahOf(it).surah }
        assertTrue(days.zipWithNext().none { (day, next) -> day == next })
    }

    private class TestHost : ReadingWidgetHost {
        var cards = emptyList<BookmarkCard>()
        var ayahs = emptyList<DailyAyah>()
        private var edition = 0

        override fun showBookmarks(cards: List<BookmarkCard>) {
            this.cards = cards
        }

        override fun showWird(days: List<WirdDay>) = Unit

        override fun hasAyahs(edition: Int): Boolean = this.edition == edition

        override fun showAyahs(
            edition: Int,
            ayahs: List<DailyAyah>,
        ) {
            this.edition = edition
            this.ayahs = ayahs
        }
    }

    private companion object {
        const val TODAY = 20_454

        /** The weekday of [TODAY], counted from Sunday. */
        const val FIRST = (TODAY + 4) % 7

        val allAyahs =
            dailyAyahs.associateWith { AyahStudy(it, "نص $it", irab = null, nozool = null, tajweedNotes = null) }
    }
}
