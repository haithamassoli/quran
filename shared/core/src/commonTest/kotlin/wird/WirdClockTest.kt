package com.haithamassoli.aywabayan.core.wird

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val TODAY = 20_807

class WirdClockTest {
    private val clock = WirdClock()
    private var now = 1_000L

    /** Lets [seconds] pass as the apps do: asked every ten seconds. */
    private fun pass(seconds: Int) {
        repeat(seconds / 10) {
            now += 10_000
            clock.waiting(now)
        }
    }

    private fun show(
        doing: WirdDoing?,
        vararg pages: Int,
    ) = clock.show(doing, pages.toList(), now)

    private fun take(day: Int = TODAY) = clock.take(now, day)

    @Test
    fun onlyTheOpenPageIsReading() {
        show(WirdDoing.MUSHAF, 1)
        pass(30)
        show(null)
        pass(60)
        show(WirdDoing.TAFSIR)
        pass(40)
        assertEquals(WirdCommand.Read(TODAY, 30, 40, listOf(1)), take())
        assertNull(take())
    }

    @Test
    fun aPagePassedOverIsNotReadAndTwoVisitsAddUp() {
        show(WirdDoing.MUSHAF, 1)
        pass(10)
        show(WirdDoing.MUSHAF, 2)
        pass(10)
        assertEquals(emptyList(), take()?.pages)
        show(WirdDoing.MUSHAF, 1)
        pass(10)
        assertEquals(listOf(1), take()?.pages)
    }

    @Test
    fun aPageLeftOpenStopsCountingUntilItIsTouched() {
        show(WirdDoing.MUSHAF, 1)
        pass(3600)
        assertEquals(300, take()?.seconds)
        clock.touch(now)
        pass(20)
        assertEquals(20, take()?.seconds)
    }

    @Test
    fun aPageThatScrollsByItselfIsReadForAWhileAndNotAllNight() {
        repeat(60) { page ->
            clock.show(WirdDoing.MUSHAF, listOf(page + 1), now, byReader = false)
            pass(60)
        }
        assertEquals(20 * 60, take()?.seconds)
    }

    @Test
    fun aSlowReaderIsWaitedForLonger() {
        clock.paced(240)
        show(WirdDoing.MUSHAF, 1)
        pass(3600)
        assertEquals(480, take()?.seconds)
    }

    @Test
    fun aDeviceThatSleptAddsNothing() {
        show(WirdDoing.MUSHAF, 1)
        pass(10)
        now += 4 * 60_000
        clock.touch(now)
        assertEquals(10, take()?.seconds)
    }

    @Test
    fun facingPagesShareTheirTime() {
        show(WirdDoing.MUSHAF, 3, 4)
        pass(30)
        assertEquals(emptyList(), take()?.pages)
        pass(10)
        assertEquals(listOf(3, 4), take()?.pages)
    }

    @Test
    fun whatWasReadBeforeMidnightBelongsToTheDayBefore() {
        show(WirdDoing.MUSHAF, 1)
        take()
        pass(30)
        assertEquals(WirdCommand.Read(TODAY, 30, 0, listOf(1)), take(TODAY + 1))
        pass(20)
        assertEquals(WirdCommand.Read(TODAY + 1, 20, 0, listOf(1)), take(TODAY + 1))
    }

    @Test
    fun aFastReviewerNeedsLessTimeOnAPage() {
        clock.paced(24)
        show(WirdDoing.MUSHAF, 1)
        pass(10)
        assertEquals(emptyList(), take()?.pages)
        pass(10)
        assertEquals(listOf(1), take()?.pages)
        assertEquals(12, clock.needed)
    }

    @Test
    fun aReadingIsOfTheDayItBeganOnAndNotOfTheLastOneWritten() {
        show(WirdDoing.MUSHAF, 1)
        pass(30)
        show(null)
        assertEquals(TODAY, take()?.day)
        now += 20 * 60 * 60 * 1_000
        show(WirdDoing.MUSHAF, 1)
        pass(30)
        assertEquals(WirdCommand.Read(TODAY + 1, 30, 0, listOf(1)), take(TODAY + 1))
    }
}
