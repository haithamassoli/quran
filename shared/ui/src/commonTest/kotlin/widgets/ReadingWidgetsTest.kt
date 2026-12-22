package com.haithamassoli.aywabayan.ui.widgets

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.settings.DailyPlan
import com.haithamassoli.aywabayan.ui.reader.DailyPart
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository
import com.haithamassoli.aywabayan.ui.testing.FakeDataPack
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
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
    private val pack = FakeDataPack()
    private val host = TestHost()

    private fun TestScope.widgets(study: FakeStudyRepository = FakeStudyRepository(ayahs = allAyahs)) =
        ReadingWidgets(host, bookmarks, FakeSettingsRepository(), study, pack, logger, { TODAY }, backgroundScope)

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
    fun ticksCountOnTheirOwnDayAndTheNextDayStartsUnticked() =
        runTest {
            val plan = DailyPlan(startPage = 1, startDay = TODAY - 3, fresh = 2, near = 2, far = 0, checkedDay = TODAY)
            val pages = plan.days(TODAY) { it.next?.page.toString() }.first()
            val ticked = plan.copy(checked = setOf(pages.detail.toInt()))
            val days = ticked.days(TODAY) { progress -> progress.next?.let { "${it.part} ${it.page}" }.orEmpty() }
            assertEquals((TODAY until TODAY + days.size).toList(), days.map { it.day })
            assertEquals(listOf(1, 0), days.take(2).map { it.done })
            assertTrue(days[0].detail.startsWith(DailyPart.FRESH.name), days[0].detail)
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

        val allAyahs =
            dailyAyahs.associateWith { AyahStudy(it, "نص $it", irab = null, nozool = null, tajweedNotes = null) }
    }
}
