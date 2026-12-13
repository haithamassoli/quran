package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class DrillTest {
    private val first = AyahKey(1, 7)
    private val second = AyahKey(2, 1)
    private val third = AyahKey(2, 2)
    private val word = WordRef(first, 1)
    private val practice = Memorization(1, listOf(word), MemorizationPreferences(), save = {})

    @Test
    fun eachGestureCountsAtMostOnceAndMasteryPreservesManualAnnotations() {
        practice.recordHints(setOf(word))
        practice.recordHints(setOf(word.copy(word = 2)))
        assertTrue(practice.weakSpots().isEmpty())
        practice.recordHints(setOf(word))
        assertEquals(listOf(first), practice.weakSpots())
        practice.marks.toggle(word)
        practice.master(first)
        assertTrue(practice.weakSpots().isEmpty())
        assertTrue(word.toString() in practice.options.marks)
        practice.recordHints(setOf(word))
        assertTrue(practice.weakSpots().isEmpty())
        practice.recordHints(setOf(word))
        assertEquals(listOf(first), practice.weakSpots())
    }

    @Test
    fun explicitConfirmationRepeatedVersesAndSavedPairsAreGroupedByAyah() {
        practice.retryAyahs(listOf(first))
        practice.confirmSpot(second.toString())
        practice.confirmSpot(WordRef(second, 5).toString())
        assertEquals(listOf(second), practice.weakSpots())
        practice.retryAyahs(listOf(first))
        practice.saveComparison("$second|$third", "")
        assertEquals(listOf(first, second, third), practice.weakSpots())
        practice.master(second)
        assertEquals(listOf(first, third), practice.weakSpots())
        practice.saveComparison("$second|$third", "ملاحظة")
        assertEquals(listOf(first, third), practice.weakSpots())
        practice.saveComparison("$second|$third", null)
        assertEquals(listOf(first), practice.weakSpots())
        practice.saveComparison("$second|$third", "")
        assertEquals(listOf(first, second, third), practice.weakSpots())
    }

    @Test
    fun pageJoinAndReviewUseOnlyTheRequestedPages() {
        val rows = listOf(first, second, third).mapIndexed { i, key -> SearchableAyah(key, i + 1, "a b", "a b") }
        val deck = Questions(DrillRequest(DrillKind.BRIDGE, 2..3), rows, emptySet())
        assertEquals(listOf(0), deck.order)
        assertEquals(listOf(Passage(2, 1, 2)), questionPassages(DrillKind.BRIDGE, deck.rows))
        assertEquals(listOf(Passage(1, 7, 7), Passage(2, 1, 1)), questionPassages(DrillKind.BRIDGE, rows.take(2)))
        val review = Questions(DrillRequest(DrillKind.WEAK, 2..3), rows, setOf(first, third))
        assertEquals(listOf(1), review.order)
    }

    @Test
    fun overlappingWindowsCountOnceAndTheFinalDrainDoesNotExtendDuration() {
        val clock = TestTimeSource()
        val metrics = TakeMetrics(clock)
        metrics.begin()
        clock += 4.seconds
        metrics.observe(second, third)
        metrics.observe(first, second)
        metrics.observe(first, second)
        metrics.hint(word)
        metrics.hint(word)
        metrics.stop()
        clock += 3.seconds
        metrics.hint(word.copy(word = 2))
        val report = metrics.summary(emptyList(), listOf(first, second))
        assertEquals(4, report.seconds)
        assertEquals(3, report.ayahs)
        assertEquals(1, report.hints)
        assertTrue(practice.options.reports.isEmpty())
        repeat(2) { practice.saveResult(report) }
        assertEquals(listOf(report), practice.options.reports)
    }
}
