package com.haithamassoli.aywabayan.ui.wird

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.reminders.ReminderKind
import com.haithamassoli.aywabayan.core.reminders.WirdAnswer
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaPlan
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.ui.navigation.AppShortcut
import com.haithamassoli.aywabayan.ui.navigation.WirdReadLink
import com.haithamassoli.aywabayan.ui.reminders.ReminderHost
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.testing.FakeWirdRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** A Sunday: 2026-12-20. */
private const val TODAY = 20_807

@OptIn(ExperimentalCoroutinesApi::class)
internal class WirdCenterTest : MainDispatcherTest() {
    private val wird =
        FakeWirdRepository(
            WirdRecord()
                .after(WirdCommand.Goal(WirdKind.READING, WirdUnit.MINUTES, List(7) { 15 }), TODAY)
                .after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 4), TODAY), TODAY),
        )
    private val host = TestHost()
    private val words = WirdWords { text, _ -> text.key }
    private val center by lazy { WirdCenter(wird, host, Logger, words, { TODAY }) }

    /** The center of an app that has just come to the front, on the clock of the test. */
    private fun TestScope.opened() =
        WirdCenter(wird, host, logger, words, { TODAY }, backgroundScope, EmptyCoroutineContext).also { it.refresh() }

    @BeforeTest
    fun remind() = Reminders.attach(SilentHost, """{"wird":true,"portion":true}""")

    @AfterTest
    fun forget() = Reminders.attach(SilentHost, "")

    @Test
    fun readingFromTheMushafDoesTheDayAndSilencesIt() =
        runTest {
            val reply = assertNotNull(center.answer("wird.read", TODAY, null, ""))
            assertTrue(wirdOn(wird.record.value, TODAY, TODAY).done)
            assertTrue(
                TODAY !in
                    Reminders.settings.value.wirdDays
                        .map { it.day },
            )
            assertEquals("done", host.today().state)
            assertEquals(listOf("done", "done"), host.today().rows.map { it.state })

            assertNull(center.answer("wird.undo", TODAY, reply.undo, ""))
            assertEquals(
                0,
                wird.record.value.khatma
                    ?.read
                    ?.size,
            )
            assertEquals(
                TODAY,
                Reminders.settings.value.wirdDays
                    .first()
                    .day,
            )
        }

    @Test
    fun aPauseSilencesBothPortionsUntilItEnds() =
        runTest {
            val first = assertNotNull(center.answer("wird.pause", TODAY, null, ""))
            assertEquals(listOf(WirdAnswer.WEEK, WirdAnswer.UNDO), first.answers)
            assertEquals(
                TODAY + 3,
                Reminders.settings.value.wirdDays
                    .first()
                    .day,
            )
            center.answer("wird.week", TODAY, first.undo, "")
            assertEquals(TODAY + 7, Reminders.settings.value.quietUntil)
            center.answer("wird.undo", TODAY, first.undo, "")
            assertNull(Reminders.settings.value.quietUntil)
            assertEquals(
                TODAY,
                Reminders.settings.value.wirdDays
                    .first()
                    .day,
            )
        }

    @Test
    fun whatTheWidgetCountedIsTakenInOnce() =
        runTest {
            host.taps = listOf(WirdTapped(TODAY, mapOf("pages" to 4)))
            center.settle()
            center.settle()
            assertEquals(
                4,
                wird.record.value.days
                    .single()
                    .handPages,
            )
            assertEquals(
                4 to 4,
                host
                    .today()
                    .rows
                    .first { it.id == "khatma" }
                    .run { value to tapped },
            )
        }

    @Test
    fun theKhatmaGoesOnAfterThePagesTheWidgetCounted() =
        runTest {
            host.taps = listOf(WirdTapped(TODAY, mapOf("pages" to 4)))
            assertEquals(5, center.khatmaPage())
        }

    // «الملك» has a reminder of its own after Isha: an answer to one of the two is not one to the other.
    @Test
    fun anAnswerIsAboutTheWirdsItsNotificationAskedFor() =
        runTest {
            wird.update { it.after(WirdCommand.Surah(67, (0..6).toSet()), TODAY) }
            val today = words.alerts(wird.record.value, TODAY).filter { it.day == TODAY }
            assertEquals(listOf("plans", "67"), today.map { it.part })

            fun left() = wirdOn(wird.record.value, TODAY, TODAY).stands.filter { it.pending }.map { it.kind }
            val reply = assertNotNull(center.answer("wird.read", TODAY, null, "67"))
            assertEquals(listOf(WirdKind.KHATMA, WirdKind.READING), left())
            center.answer("wird.undo", TODAY, reply.undo, "67")
            center.answer("wird.read", TODAY, null, "plans")
            assertEquals(listOf(WirdKind.SURAH), left())
            center.answer("wird.read", TODAY, null, "plans,67")
            assertEquals(emptyList(), left())
        }

    // The one of «الكهف» is still there when the one of the khatma is answered with a pause.
    @Test
    fun anAnswerAfterAPauseIsStillWrittenDown() =
        runTest {
            center.answer("wird.pause", TODAY, null, "plans")
            val reply = assertNotNull(center.answer("wird.read", TODAY, null, "plans"))
            assertEquals(listOf(WirdAnswer.UNDO), reply.answers)
            assertEquals(
                4,
                wird.record.value.days
                    .single()
                    .handPages,
            )
        }

    // It asks for nothing, so nothing else of the day may be what brings its reminder.
    @Test
    fun anOpenWirdIsRemindedOfBesideASurah() =
        runTest {
            val open =
                WirdRecord()
                    .after(WirdCommand.Goal(WirdKind.READING, WirdUnit.OPEN, emptyList()), TODAY)
                    .after(WirdCommand.Surah(67, (0..6).toSet()), TODAY)
            assertEquals(
                listOf("plans" to "wird_alert_open", "67" to "recite_surah"),
                words.alerts(open, TODAY).filter { it.day == TODAY }.map { it.part to it.body },
            )
            val read = open.after(WirdCommand.Add(TODAY, surahs = listOf(67)), TODAY)
            assertEquals(listOf("plans"), words.alerts(read, TODAY).filter { it.day == TODAY }.map { it.part })
        }

    // The widget of iOS counts apart: «قرأت من مصحفي» means what is left after its taps.
    @Test
    fun anAnswerCountsWhatTheWidgetHasNotTold() =
        runTest {
            host.taps = listOf(WirdTapped(TODAY, mapOf("pages" to 3)))
            center.answer("wird.read", TODAY, null, "")
            assertEquals(
                4,
                wird.record.value.days
                    .single()
                    .handPages,
            )
        }

    // «الكهف» on a Friday beside «الملك» every day: every wird has its row on every day, and a button of its own.
    @Test
    fun eachDayOfTheWidgetListsAllTheWirds() =
        runTest {
            val friday = TODAY + 5
            wird.update { it.after(WirdCommand.Surah(18, setOf(5)), TODAY) }
            wird.update { it.after(WirdCommand.Surah(67, (0..6).toSet()), TODAY) }
            val cards = words.cards(wird.record.value, TODAY).associateBy { it.day }
            val today = cards.getValue(TODAY)
            assertEquals(listOf("khatma", "reading", "surah:67", "surah:18"), today.rows.map { it.id })
            assertEquals(listOf("pages", "minutes", "surah.67", ""), today.rows.map { it.tap })
            assertEquals(listOf("due", "due", "due", "rest"), today.rows.map { it.state })
            assertEquals(3, today.asked)
            val kahf = cards.getValue(friday).rows.first { it.id == "surah:18" }
            assertEquals("due" to 12, kahf.state to kahf.target)
            // As the widget will show it if nothing is read until then.
            assertEquals(
                1,
                cards
                    .getValue(TODAY + 1)
                    .rows
                    .first { it.id == "khatma" }
                    .first,
            )
            // Days before today have a mark and nothing to press.
            assertTrue(cards.getValue(TODAY - 1).rows.isEmpty())

            center.tap("surah.67", 1)
            assertEquals(1, host.today().done)
            center.tap("pages", 1)
            center.tap("pages", 1)
            center.tap("pages", -1)
            // One page is of the khatma and of the reading at once.
            assertEquals(
                listOf(1, 1),
                host
                    .today()
                    .rows
                    .filter { it.id == "khatma" }
                    .map { it.value } +
                    host
                        .today()
                        .rows
                        .first { it.id == "khatma" }
                        .byHand,
            )
            center.tap("surah.67", -1)
            assertEquals(0, host.today().done)
        }

    // The pages were read for the reading alone, before the khatma began.
    @Test
    fun theKhatmaTakesBackOnlyPagesOfItsOwn() =
        runTest {
            val record =
                WirdRecord()
                    .after(WirdCommand.Goal(WirdKind.READING, WirdUnit.PAGES, List(7) { 5 }), TODAY)
                    .after(WirdCommand.Add(TODAY, pages = 2), TODAY)
                    .after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 4), TODAY), TODAY)
                    .after(WirdCommand.Add(TODAY, pages = 1), TODAY)
            val today = words.cards(record, TODAY).first { it.day == TODAY }
            val rows = today.rows.associateBy { it.id }
            assertEquals(listOf(1, 3), listOf("khatma", "reading").map { rows.getValue(it).byHand })
            assertEquals(listOf(TODAY, 0), listOf("khatma", "reading").map { rows.getValue(it).since })
            // Pressed twice before the widget was drawn again.
            wird.update { record }
            repeat(2) { center.tap("pages", -1, row = "khatma") }
            assertEquals(
                2,
                wird.record.value.days
                    .single()
                    .handPages,
            )
        }

    // The widget of iOS goes on for days without the app, and has to stop where the khatma does.
    @Test
    fun everyDayOfTheWidgetKnowsWhereTheKhatmaEnds() =
        runTest {
            // Pages 1 to 10, two of them read, and none asked for on a Monday.
            val plan = WirdKhatmaPlan(rate = 4, weekdays = setOf(0, 2, 3, 4, 5, 6))
            val record = WirdRecord().after(WirdCommand.Khatma(plan, TODAY, at = 3, last = 10), TODAY)
            val khatma = words.cards(record, TODAY).filter { it.day in TODAY..TODAY + 2 }.map { it.rows.single() }
            assertEquals(listOf("due", "rest", "due"), khatma.map { it.state })
            assertEquals(List(3) { 8 to 10 }, khatma.map { it.left to it.end })
        }

    // Sunday's «الملك» is still on the Home Screen when it is pressed on Monday, which asks for none.
    @Test
    fun aSurahPressedAfterMidnightIsOfTheDayThatAskedForIt() =
        runTest {
            wird.update { it.after(WirdCommand.Surah(67, setOf(0)), TODAY) }
            val monday = WirdCenter(wird, host, Logger, words, { TODAY + 1 })
            monday.tap("surah.67", 1, shown = TODAY)
            assertEquals(
                listOf(TODAY to setOf(67)),
                wird.record.value.days
                    .filter { it.handSurahs.isNotEmpty() }
                    .map { it.day to it.handSurahs },
            )
        }

    @Test
    fun aMarkTakenBackAfterMidnightIsTheOneTheWidgetShowed() =
        runTest {
            wird.update { it.after(WirdCommand.Surah(67, (0..6).toSet()), TODAY) }
            for (day in TODAY..TODAY + 1) wird.update { it.after(WirdCommand.Add(day, surahs = listOf(67)), day) }
            val monday = WirdCenter(wird, host, Logger, words, { TODAY + 1 })
            repeat(2) { monday.tap("surah.67", -1, shown = TODAY) }
            assertEquals(
                listOf(TODAY + 1),
                wird.record.value.days
                    .filter { it.handSurahs.isNotEmpty() }
                    .map { it.day },
            )
        }

    @Test
    fun aWirdOfTheWidgetGoesOnFromWhereItIsByThen() =
        runTest {
            assertEquals(WirdReadLink(1), center.goOn("khatma"))
            host.taps = listOf(WirdTapped(TODAY, mapOf("pages" to 4, "pages.back" to 1)))
            assertEquals(WirdReadLink(4), center.goOn("khatma"))
            // Given up since the widget was drawn.
            assertEquals(AppShortcut.WIRD, center.goOn("surah:67"))
            wird.update { it.after(WirdCommand.Surah(67, (0..6).toSet()), TODAY) }
            assertEquals(WirdReadLink(562), center.goOn("surah:67"))
        }

    @Test
    fun comingBackToTheAppTellsNothingThatIsKnown() =
        runTest {
            Reminders.attach(SilentHost, "")
            val center = opened()
            advanceTimeBy(5.seconds)
            assertEquals(1, host.told)
            center.refresh()
            advanceTimeBy(5.seconds)
            assertEquals(1, host.told)

            // The days are the same, and the reminder that is turned on has not heard of them.
            Reminders.save(Reminders.settings.value.copy(wird = true))
            advanceTimeBy(5.seconds)
            assertEquals(1, host.told)
            assertEquals(
                TODAY,
                Reminders.settings.value.wirdDays
                    .first()
                    .day,
            )
        }

    private class TestHost : WirdWidgetHost {
        var days = emptyList<WirdCardDay>()
        var taps = emptyList<WirdTapped>()

        /** How often it was given days to draw. */
        var told = 0

        fun today() = days.first { it.day == TODAY }

        override fun showDays(days: List<WirdCardDay>) {
            this.days = days
            told++
        }

        override fun tapped() = taps
    }

    private object SilentHost : ReminderHost {
        override fun save(json: String) = Unit

        override fun preview(
            sound: String,
            kind: ReminderKind,
            overSilent: Boolean,
        ) = Unit

        override fun requestPermission() = Unit

        override fun requestExactAlarms() = Unit

        override fun requestAlarmAccess() = Unit

        override fun openBackgroundSettings() = Unit

        override fun incrementTasbih() = Unit

        override fun showTasbih(visible: Boolean) = Unit
    }
}
