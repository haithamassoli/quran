package com.haithamassoli.aywabayan.ui.wird

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdDoing
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.ui.testing.FakeWirdRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val TODAY = 20_807
private const val SECOND = 1_000L

@OptIn(ExperimentalCoroutinesApi::class)
class WirdCounterTest {
    private val aMinuteADay =
        WirdRecord().after(WirdCommand.Goal(WirdKind.READING, WirdUnit.MINUTES, List(7) { 1 }), TODAY)

    private fun TestScope.counter(wird: FakeWirdRepository) =
        WirdCounter(wird, Logger, { testScheduler.currentTime }, { TODAY }, backgroundScope)

    private fun FakeWirdRepository.seconds() =
        record.value.days
            .lastOrNull()
            ?.seconds ?: 0

    @Test
    fun aReadingIsWrittenDownAsItGoesAndItsEndIsToldOnce() =
        runTest {
            val wird = FakeWirdRepository(aMinuteADay)
            val counter = counter(wird)
            var told = 0
            backgroundScope.launch { counter.finished.collect { told++ } }
            counter.show(this, WirdDoing.MUSHAF, listOf(1))
            backgroundScope.launch { counter.keep() }
            advanceTimeBy(31 * SECOND)
            assertEquals(30, wird.seconds())
            assertEquals(0, told)
            advanceTimeBy(60 * SECOND)
            assertEquals(90, wird.seconds())
            assertEquals(1, told)
        }

    @Test
    fun theScreenClosingUnderTheNextOneDoesNotEndItsReading() =
        runTest {
            val wird = FakeWirdRepository(aMinuteADay)
            val counter = counter(wird)
            counter.show("reader", WirdDoing.MUSHAF, listOf(1))
            advanceTimeBy(10 * SECOND)
            counter.show("tafsir", WirdDoing.TAFSIR, emptyList())
            counter.leave("reader")
            advanceTimeBy(20 * SECOND)
            counter.leave("tafsir")
            runCurrent()
            val read =
                wird.record.value.days
                    .single()
            assertEquals(10 to 20, read.seconds to read.tafsir)
        }

    @Test
    fun beforeThereIsAWirdNothingIsKeptAndTheStoreIsLeftAlone() =
        runTest {
            val wird = FakeWirdRepository(WirdRecord())
            val counter = counter(wird)
            counter.show(this, WirdDoing.MUSHAF, listOf(1))
            backgroundScope.launch { counter.keep() }
            advanceTimeBy(61 * SECOND)
            counter.leave(this@runTest)
            runCurrent()
            assertEquals(WirdRecord(), wird.record.value)
            assertEquals(0, wird.edits)
        }

    @Test
    fun theAmountGoesByOneAndThenByFiveAndBackTheSameWay() {
        assertEquals(listOf(9, 10, 15, 20), generateSequence(9) { it.stepped(1, coarse = true) }.take(4).toList())
        assertEquals(listOf(17, 15, 10, 9), generateSequence(17) { it.stepped(-1, coarse = true) }.take(4).toList())
    }
}
