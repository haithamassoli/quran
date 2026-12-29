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
            host.taps = listOf(WirdTapped(TODAY, pages = 4, minutes = 0, tafsir = 0))
            center.settle()
            center.settle()
            assertEquals(
                4,
                wird.record.value.days
                    .single()
                    .handPages,
            )
            assertEquals(4 to 4, host.today().run { value to tapped })
        }

    @Test
    fun theKhatmaGoesOnAfterThePagesTheWidgetCounted() =
        runTest {
            host.taps = listOf(WirdTapped(TODAY, pages = 4, minutes = 0, tafsir = 0))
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
            host.taps = listOf(WirdTapped(TODAY, pages = 3, minutes = 0, tafsir = 0))
            center.answer("wird.read", TODAY, null, "")
            assertEquals(
                4,
                wird.record.value.days
                    .single()
                    .handPages,
            )
            // The reading was asked for as well as the khatma.
            assertEquals(false, host.days.first { it.day == TODAY + 1 }.alone)
        }

    // «الكهف» on a Friday and «الملك» every day: each day shows its own, with nothing for a + to count.
    @Test
    fun eachDayOfTheWidgetShowsTheSurahItAsksFor() =
        runTest {
            val friday = TODAY + 5
            val everyDay = (0..6).toSet()
            val surahs =
                WirdRecord()
                    .after(WirdCommand.Surah(18, setOf(5)), TODAY)
                    .after(WirdCommand.Surah(67, everyDay), TODAY)
            val cards = words.cards(surahs, TODAY).associateBy { it.day }
            assertEquals(listOf("surah", "surah"), listOf(TODAY, friday).map { cards.getValue(it).tap })
            assertEquals(listOf(3, 12), listOf(TODAY, friday).map { cards.getValue(it).target })
            assertEquals(listOf(true, true), listOf(TODAY, friday).map { cards.getValue(it).alone })
            // A khatma still to begin leads from its first day, though the app was not opened since.
            val later = surahs.after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 4), friday), TODAY)
            val ahead = words.cards(later, TODAY).associateBy { it.day }
            assertEquals(listOf("surah", "pages"), listOf(TODAY, friday).map { ahead.getValue(it).tap })
            // Alone it leaves the days between without a wird, and without a reminder.
            val kahf = WirdRecord().after(WirdCommand.Surah(18, setOf(5)), TODAY)
            assertEquals("none", words.cards(kahf, TODAY).first { it.day == TODAY }.state)
            assertEquals(friday, words.alerts(kahf, TODAY).first().day)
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
