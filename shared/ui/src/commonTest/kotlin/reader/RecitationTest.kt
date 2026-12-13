package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.reader.Recitation.Phase
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Failure
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Heard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Synthetic pages exercise the same session boundary on Android and iOS without needing the pack or a mic. */
class RecitationTest {
    private val engine = FakeReciter()
    private val page = words(112, 4, 3) + words(113, 1, 2) + words(113, 2, 4)
    private val practice = exercise(page)
    private val take = practice.recitation
    private val passage = Passage(113, 2, 2)

    @Test
    fun rangeResetsOnlyAfterListeningAndOnlyWithinTheSelectedSurah() {
        practice.setPageVisible(true)
        practice.playing = true
        assertEquals(listOf(Passage(112, 4, 4), Passage(113, 1, 2)), take.passages)
        take.choose()
        assertFalse(practice.playing)
        take.start(engine, passage)
        assertEquals(passage, engine.passage)
        assertTrue(page.all(practice::visible))
        engine.emit(RecitationEvent.Listening)
        assertEquals(page.filterNot(passage::contains), page.filter(practice::visible))
        engine.emit(Heard(113, 1, 1))
        engine.emit(Heard(115, 1, 1))
        engine.emit(Heard(113, 2, 0))
        assertNull(take.current)
        engine.emit(Heard(113, 2, 3, startWord = 1))
        engine.emit(Heard(113, 2, 1))
        assertEquals(page.dropLast(1), page.filter(practice::visible))
        assertEquals(page[5], take.current)
    }

    @Test
    fun lateStartAndSkippedWordsStayHiddenUntilHeard() {
        take.choose()
        take.start(engine, Passage(113, 1, 2))
        engine.emit(RecitationEvent.Listening)
        engine.emit(Heard(113, 1, 2))
        engine.emit(Heard(113, 2, 4, startWord = 3))
        assertEquals(listOf(page[4], page[7], page[8]), page.filter(practice::visible))
        engine.emit(Heard(113, 2, 2, startAyah = 1, startWord = 2))
        assertEquals(page.drop(4), page.filter(practice::visible))
    }

    @Test
    fun failedDrainDoesNotProduceAReview() {
        take.choose()
        take.start(engine, passage)
        engine.emit(RecitationEvent.Listening)
        take.stop()
        engine.emit(Failure.ENGINE)
        engine.emit(RecitationEvent.Ended)
        assertEquals(Phase.FAILED, take.phase)
        assertEquals(Failure.ENGINE, take.failure)
    }

    @Test
    fun finalDecisionsAreDrainedAndNeverBecomeManualMarks() {
        val note = Check("a", 113, 2, 1, "omitted_word", true)
        take.choose()
        take.start(engine, passage)
        engine.emit(RecitationEvent.Listening)
        engine.emit(note)
        engine.emit(note.copy(id = "b"))
        engine.emit(note.copy(confirmed = false))
        engine.emit(note.copy(id = "c", ayah = 1))
        assertEquals(setOf("b"), take.warnings.keys)
        take.stop()
        take.stop()
        assertEquals(1, engine.stops)
        assertEquals(Phase.FINISHING, take.phase)
        engine.emit(note.copy(id = "d", word = 3))
        engine.emit(RecitationEvent.Ended)
        engine.emit(note.copy(id = "late", word = 4))
        assertEquals(Phase.REVIEW, take.phase)
        assertEquals(setOf(page[5], page[7]), take.flagged)
        assertTrue(practice.options.marks.isEmpty())
        take.close()
        assertTrue(take.flagged.isEmpty())
        assertEquals(0, engine.cancels)
    }

    @Test
    fun permissionFailureAndBackgroundingCannotStartALateMicrophoneSession() {
        practice.setPageVisible(true)
        take.choose()
        take.start(engine, passage)
        engine.emit(Failure.DENIED)
        assertEquals(Failure.DENIED, take.failure)
        assertEquals(Phase.FAILED, take.phase)
        assertTrue(page.all(practice::visible))
        take.close()
        take.choose()
        take.start(engine, passage)
        val stale = engine.emit
        take.interrupt()
        assertEquals(Phase.IDLE, take.phase)
        assertEquals(1, engine.cancels)
        take.choose()
        take.start(engine, passage)
        stale(RecitationEvent.Listening)
        stale(RecitationEvent.Ended)
        assertEquals(Phase.LOADING, take.phase)
        assertTrue(page.all(practice::visible))
        engine.emit(RecitationEvent.Listening)
        take.interrupt()
        assertEquals(2, engine.cancels)
        assertFalse(take.active)
    }

    @Test
    fun referenceAndPrintedWordBoundariesAgreeAtTheTwoExceptions() {
        val opening = exercise(words(2, 1, 5))
        val joined = exercise(words(15, 7, 7))
        for (exercise in listOf(opening, joined)) {
            val state = exercise.recitation
            state.choose()
            state.start(engine, state.passages.single())
            engine.emit(RecitationEvent.Listening)
            if (exercise === opening) {
                engine.emit(Heard(2, 1, 1))
                assertTrue(exercise.words.all(exercise::visible))
            } else {
                engine.emit(Heard(15, 7, 1))
                engine.emit(Check("1", 15, 7, 2, "wrong_word", true))
                assertEquals(setOf(state.current), state.flagged)
                engine.emit(Heard(15, 7, 8))
            }
            assertEquals(exercise.words.last(), state.current)
            state.close()
        }
    }

    private fun words(
        surah: Int,
        ayah: Int,
        count: Int,
    ) = (1..count).map { WordRef(AyahKey(surah, ayah), it) }

    private fun exercise(words: List<WordRef>) = Memorization(1, words, MemorizationPreferences(), save = {})
}

private class FakeReciter : Reciter {
    lateinit var emit: (RecitationEvent) -> Unit
    lateinit var passage: Passage
    var stops = 0
    var cancels = 0

    override fun start(
        surah: Int,
        fromAyah: Int,
        toAyah: Int,
        emit: (RecitationEvent) -> Unit,
    ) {
        passage = Passage(surah, fromAyah, toAyah)
        this.emit = emit
    }

    override fun stop() {
        stops++
    }

    override fun cancel() {
        cancels++
    }
}
