package com.haithamassoli.aywabayan.ui.wird

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaPlan
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.ui.reminders.ReminderHost
import com.haithamassoli.aywabayan.ui.reminders.ReminderKind
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.testing.FakeWirdRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A Sunday: 2026-12-20. */
private const val TODAY = 20_807

internal class WirdCenterTest : MainDispatcherTest() {
    private val wird =
        FakeWirdRepository(
            WirdRecord()
                .after(WirdCommand.Goal(WirdKind.READING, WirdUnit.MINUTES, List(7) { 15 }), TODAY)
                .after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 4), TODAY), TODAY),
        )
    private val host = TestHost()
    private val center by lazy { WirdCenter(wird, host, Logger, WirdWords { text, _ -> text.key }, { TODAY }) }

    @BeforeTest
    fun remind() = Reminders.attach(SilentHost, """{"wird":true,"portion":true}""")

    @AfterTest
    fun forget() = Reminders.attach(SilentHost, "")

    @Test
    fun readingFromTheMushafDoesTheDayAndSilencesIt() =
        runTest {
            val reply = assertNotNull(center.answer("wird.read", TODAY, null))
            assertTrue(wirdOn(wird.record.value, TODAY, TODAY).done)
            assertTrue(
                TODAY !in
                    Reminders.settings.value.wirdDays
                        .map { it.day },
            )
            assertEquals("done", host.today().state)

            assertNull(center.answer("wird.undo", TODAY, reply.undo))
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
            val first = assertNotNull(center.answer("wird.pause", TODAY, null))
            assertEquals(listOf(WirdAnswer.WEEK, WirdAnswer.UNDO), first.answers)
            assertEquals(
                TODAY + 3,
                Reminders.settings.value.wirdDays
                    .first()
                    .day,
            )
            center.answer("wird.week", TODAY, first.undo)
            assertEquals(TODAY + 7, Reminders.settings.value.quietUntil)
            center.answer("wird.undo", TODAY, first.undo)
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

    // The widget of iOS counts apart: «قرأت من مصحفي» means what is left after its taps.
    @Test
    fun anAnswerCountsWhatTheWidgetHasNotTold() =
        runTest {
            host.taps = listOf(WirdTapped(TODAY, pages = 3, minutes = 0, tafsir = 0))
            center.answer("wird.read", TODAY, null)
            assertEquals(
                4,
                wird.record.value.days
                    .single()
                    .handPages,
            )
            // The reading was asked for as well as the khatma.
            assertEquals(false, host.days.first { it.day == TODAY + 1 }.alone)
        }

    private class TestHost : WirdWidgetHost {
        var days = emptyList<WirdCardDay>()
        var taps = emptyList<WirdTapped>()

        fun today() = days.first { it.day == TODAY }

        override fun showDays(days: List<WirdCardDay>) {
            this.days = days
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
