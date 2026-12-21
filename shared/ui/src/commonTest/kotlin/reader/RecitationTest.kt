package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.reader.Recitation.Phase
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Failure
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Heard
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.recite_shadda
import com.haithamassoli.aywabayan.ui.resources.recite_short_vowel
import com.haithamassoli.aywabayan.ui.resources.recite_wrong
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
    fun aRunningTakeIsNotReplacedByThePassagePicker() {
        take.choose()
        take.start(engine, passage)
        engine.emit(RecitationEvent.Listening)
        take.choose()
        assertEquals(Phase.LISTENING, take.phase)
        assertEquals(passage, take.repeatRange)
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

    @Test
    fun freeTakeFollowsTheReciterAcrossPageLoadsAndKeepsTheWholeReview() {
        val sessions = PracticeSessions({ MemorizationPreferences() }) {}
        val first = sessions.of(1, words(1, 1, 4))
        val state = first.recitation
        state.choose()
        state.start(engine, null)
        assertNull(engine.passage)
        engine.emit(RecitationEvent.Listening)
        engine.emit(Heard(2, 5, 2))
        assertEquals(AyahKey(2, 5), state.destination)
        sessions.of(2, emptyList())
        engine.emit(Heard(2, 5, 4, startWord = 3))
        val second = sessions.of(2, words(2, 5, 4))
        assertEquals(second.words.drop(1), second.words.filter(second::visible))
        engine.emit(Check("miss", 2, 5, 1, "omitted_word", true))
        engine.emit(Heard(2, 6, 2, startAyah = 5, startWord = 4))
        val next = sessions.of(3, words(2, 6, 4))
        assertEquals(next.words.take(2), next.words.filter(next::visible))
        assertEquals(next.recitation, state)
        assertEquals(0, engine.cancels)
        engine.emit(RecitationEvent.Searching())
        assertNull(state.current)
        assertNull(state.destination)
        assertTrue(state.recognized)
        state.stop()
        engine.emit(Check("last", 2, 6, 2, "wrong_word", true))
        engine.emit(RecitationEvent.Ended)
        assertEquals(setOf(second.words.first(), next.words[1]), state.flagged)
        state.close()
        assertEquals(listOf(Passage(2, 6, 6)), state.passages)
        assertFalse(state.recognized)
    }

    @Test
    fun ambiguousAndHeldPositionsCannotMoveThePage() {
        take.choose()
        take.start(engine, null)
        engine.emit(RecitationEvent.Listening)
        val here = RecitationLocation(113, 1, 2)
        val there = RecitationLocation(114, 1, 1)
        val elsewhere = listOf(there, RecitationLocation(36, 1, 1))
        engine.emit(recitationPosition("ambiguous", false, emptyList(), elsewhere, null))
        assertEquals(listOf(AyahKey(114, 1), AyahKey(36, 1)), take.candidates)
        assertNull(take.destination)
        engine.emit(recitationPosition("locked", true, listOf(here), emptyList(), here))
        assertNull(take.destination)
        assertTrue(page.none(practice::visible))
        engine.emit(recitationPosition("locked", false, listOf(here), emptyList(), there))
        assertEquals(AyahKey(113, 1), take.destination)
        assertEquals(listOf(page[4]), page.filter(practice::visible))
        assertTrue(take.candidates.isEmpty())
        assertEquals(2, take.similar.size)
        assertEquals(1, take.metrics.summary(emptyList(), emptyList()).ayahs)
        take.close()
        assertTrue(take.similar.isEmpty())
    }

    @Test
    fun anAmbiguousPlaceOnThisPageIsShownMeanwhileButIsNotEvidence() {
        take.recite(engine)
        take.start(engine, null)
        engine.emit(RecitationEvent.Listening)
        val here = RecitationLocation(113, 1, 2)
        val places = listOf(RecitationLocation(114, 1, 1), here, RecitationLocation(115, 1, 1))
        engine.emit(recitationPosition("ambiguous", false, emptyList(), places, null))
        assertEquals(page[4], take.current)
        assertTrue(take.candidates.isEmpty())
        assertFalse(take.recognized)
        assertEquals(listOf(AyahKey(114, 1), AyahKey(113, 1)), take.similar)
        assertEquals(listOf(page[4]), page.filter(practice::visible))
        val twice = places + RecitationLocation(113, 2, 1)
        engine.emit(recitationPosition("ambiguous", false, emptyList(), twice, null))
        assertNull(take.current, "two places on the page are as ambiguous as two pages")
        assertEquals(listOf(page[4]), page.filter(practice::visible))
    }

    @Test
    fun onlyTheFirstTakeStopsForTheIntroduction() {
        take.recite(engine)
        assertEquals(Phase.INTRO, take.phase)
        take.close()
        take.recite(engine)
        assertEquals(Phase.INTRO, take.phase, "dismissing it is not reading it")
        take.start(engine, null)
        assertEquals(Phase.LOADING, take.phase)
        take.recite(engine)
        assertEquals(Phase.LOADING, take.phase)
        take.close()
        take.recite(engine)
        assertEquals(Phase.LOADING, take.phase)
        assertNull(engine.passage)
    }

    @Test
    fun onlyDueOmissionsAreProvisionalAndOnlyConfirmedDecisionsReachReview() {
        take.choose()
        take.start(engine, passage)
        engine.emit(RecitationEvent.Listening)
        val location = RecitationLocation(113, 2, 1)

        fun decision(
            id: String,
            state: String,
            due: Boolean = false,
        ) = location.decision(id, "omitted_word", state, due)?.let(engine.emit)
        decision("a", "suspected")
        assertTrue(take.flagged.isEmpty())
        decision("a", "suspected", true)
        assertEquals(setOf(page[5]), take.provisional)
        decision("a", "resolved")
        assertTrue(take.flagged.isEmpty())
        decision("b", "suspected", true)
        decision("b", "confirmed")
        decision("c", "suspected", true)
        assertTrue(take.provisional.isEmpty())
        take.stop()
        engine.emit(RecitationEvent.Ended)
        assertEquals(setOf("b"), take.warnings.keys)
    }

    @Test
    fun aBoundedTakeDoesNotDisableNavigationOnTheNextFreeTake() {
        take.choose()
        take.start(engine, passage)
        engine.emit(RecitationEvent.Listening)
        engine.emit(Heard(113, 2, 1))
        assertNull(take.destination)
        take.close()
        take.choose()
        take.start(engine, null)
        engine.emit(RecitationEvent.Listening)
        engine.emit(Heard(36, 2, 1))
        assertEquals(AyahKey(36, 2), take.destination)
    }

    @Test
    fun evidenceCanSpanTheEndOfOneSurahAndTheStartOfTheNext() {
        take.choose()
        take.start(engine, null)
        engine.emit(RecitationEvent.Listening)
        val first = RecitationLocation(112, 4, 3)
        val last = RecitationLocation(113, 1, 2)
        engine.emit(recitationPosition("locked", false, listOf(last), emptyList(), first))
        assertEquals(page.subList(2, 5), page.filter(practice::visible))
    }

    @Test
    fun aDrillCanStartOffPageAndRetryItsSelectedPassageWithoutSavingAnyWarnings() {
        val range = Passage(2, 4, 7)
        take.choose()
        take.start(engine, range, follow = true)
        assertEquals(AyahKey(2, 4), take.destination)
        engine.emit(RecitationEvent.Listening)
        practice.Hint().show(page[0])
        engine.emit(Heard(2, 6, 2, startAyah = 5))
        engine.emit(Check("a", 2, 5, 1, "wrong_word", true))
        assertEquals(AyahKey(2, 6), take.destination)
        engine.emit(RecitationEvent.Ended)
        assertEquals(1, take.report?.hints)
        assertEquals(2, take.report?.ayahs)
        assertEquals(1, take.report?.notes)
        assertTrue(practice.weakSpots().isEmpty())
        take.retry(engine)
        assertEquals(range, engine.passage)
        assertEquals(AyahKey(2, 4), take.destination)
        assertNull(take.report)
        assertTrue(practice.weakSpots().isEmpty())
    }

    @Test
    fun eachTakeAsksForPronunciationChecksOnlyWhenTheReaderTurnedThemOn() {
        take.choose()
        take.start(engine, passage)
        assertEquals(false, engine.pronunciation)
        take.close()
        practice.configure(practice.options.copy(pronunciation = true))
        take.choose()
        take.start(engine, passage)
        assertEquals(true, engine.pronunciation)
    }

    @Test
    fun pronunciationNotesAreKeptAndNamedByTheirClass() {
        take.choose()
        take.start(engine, passage)
        engine.emit(RecitationEvent.Listening)
        engine.emit(Check("vowel", 113, 2, 1, "short_vowel", true))
        engine.emit(Check("shadda", 113, 2, 2, "missing_shadda", true))
        engine.emit(RecitationEvent.Ended)
        assertEquals(listOf("short_vowel", "missing_shadda"), take.report?.warnings?.map { it.kind })
        assertEquals(Res.string.recite_short_vowel, warningLabel("short_vowel"))
        assertEquals(Res.string.recite_shadda, warningLabel("missing_shadda"))
        assertEquals(Res.string.recite_wrong, warningLabel("a_later_class"))
    }

    private fun words(
        surah: Int,
        ayah: Int,
        count: Int,
    ) = (1..count).map { WordRef(AyahKey(surah, ayah), it) }

    private fun exercise(words: List<WordRef>) = Memorization(1, words, MemorizationPreferences(), save = {})
}

internal class FakeReciter : Reciter {
    lateinit var emit: (RecitationEvent) -> Unit
    var passage: Passage? = null
    var pronunciation: Boolean? = null
    var stops = 0
    var cancels = 0

    override fun start(
        passage: Passage?,
        pronunciation: Boolean,
        emit: (RecitationEvent) -> Unit,
    ) {
        this.passage = passage
        this.pronunciation = pronunciation
        this.emit = emit
    }

    override fun stop() {
        stops++
    }

    override fun cancel() {
        cancels++
    }
}
