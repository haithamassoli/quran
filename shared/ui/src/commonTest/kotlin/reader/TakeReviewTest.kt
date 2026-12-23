package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.practice.PageStanding
import com.haithamassoli.aywabayan.core.practice.Slip
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.PageResult
import com.haithamassoli.aywabayan.ui.reader.Recitation.Phase
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Heard
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.tip_letter
import com.haithamassoli.aywabayan.ui.resources.tip_qaf
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What is left of a take once it ended: its notes, its recording and the result of its pages. */
class TakeReviewTest {
    private val engine = FakeReciter()

    /** Ayah 20 begins on page 4 and runs on to page 5, as many ayahs of the mushaf do. */
    private val printed =
        mapOf(
            4 to words(19, 1..20) + words(20, 1..10),
            5 to words(20, 11..25) + words(21, 1..15),
        )
    private val mushaf =
        FakeMushafRepository(
            pages = mapOf(4 to listOf(AyahKey(2, 19), AyahKey(2, 20)), 5 to listOf(AyahKey(2, 21))),
            words = printed,
        )
    private var saved = MemorizationPreferences(recordingIntroduced = true)
    private val practice = Memorization(4, printed.getValue(4), saved, save = { saved = it })
    private val take = practice.recitation

    @Test
    fun aDismissedNoteLeavesTheFiguresThePageAndTheSavedResult() {
        listen()
        engine.emit(Heard(2, 19, 20, startWord = 1))
        engine.emit(Check("a", 2, 19, 3, "wrong_word", confirmed = true))
        engine.emit(Check("b", 2, 19, 5, "consonant_qaf_kaf", confirmed = true, slip = Slip("ق", "ك")))
        engine.emit(RecitationEvent.Ended)
        val review = checkNotNull(take.review)
        practice.saveResult(review.report)
        assertEquals(
            Slip("ق", "ك"),
            saved.reports
                .single()
                .warnings
                .last()
                .slip,
        )

        val wrong = review.notes.first()
        review.toggle(wrong, practice)
        assertEquals(setOf(WordRef(AyahKey(2, 19), 5)), take.flagged)
        assertEquals(1, take.report?.notes)
        assertEquals(
            listOf(5),
            saved.reports
                .single()
                .warnings
                .map { it.word },
        )
        assertEquals(2, review.notes.size, "the note stays, to be brought back")

        review.toggle(wrong, practice)
        assertEquals(
            listOf(3, 5),
            saved.reports
                .single()
                .warnings
                .map { it.word },
        )
        practice.saveResult(review.report)
        assertEquals(1, saved.reports.size)
    }

    @Test
    fun aPageRecitedWholeGetsAResultThatFollowsTheDismissals() =
        runTest {
            listen()
            practice.Hint().show(WordRef(AyahKey(2, 19), 7))
            engine.emit(Heard(2, 19, 20, startWord = 1))
            engine.emit(Heard(2, 20, 12, startAyah = 19, startWord = 18))
            engine.emit(Check("a", 2, 19, 3, "omitted_word", confirmed = true))
            engine.emit(Check("again", 2, 19, 3, "added_word", confirmed = true))
            engine.emit(Check("sound", 2, 19, 5, "ghunna", confirmed = true))
            engine.emit(RecitationEvent.Ended)
            val review = checkNotNull(take.review)
            review.judge(mushaf) { practice }
            val result = saved.pages.getValue(4)
            assertEquals(PageResult(review.report.timestamp, 30, mistakes = 1, hints = 1), result)
            assertEquals(setOf(4), saved.pages.keys, "two words of page 5 are not the page")

            for (note in review.notes.filter { it.warning.word.word == 3 }) review.toggle(note, practice)
            assertEquals(0, saved.pages.getValue(4).mistakes)

            // A later take of the page is not undone from an old review.
            val later = result.copy(at = result.at + 1, mistakes = 9)
            practice.configure(practice.options.copy(pages = mapOf(4 to later)))
            review.toggle(review.notes.first(), practice)
            assertEquals(later, saved.pages[4])
        }

    @Test
    fun thePageAnAyahRunsOnToIsJudgedByItsOwnWords() =
        runTest {
            listen()
            engine.emit(Heard(2, 20, 25, startWord = 11))
            engine.emit(Heard(2, 21, 15, startAyah = 20, startWord = 24))
            engine.emit(RecitationEvent.Ended)
            take.review?.judge(mushaf) { practice }
            assertEquals(setOf(5), saved.pages.keys)
            assertEquals(PageStanding.CLEAN, saved.pages.getValue(5).standing)
        }

    @Test
    fun goingBackKeepsWhatWasReadFurtherOnButNotTheWordsTilawaTakesBack() =
        runTest {
            listen()
            engine.emit(Heard(2, 20, 10, startAyah = 19, startWord = 6))
            engine.emit(Heard(2, 19, 10, startWord = 1))
            // Six words of page 4 and all of page 5, taken for its opening before the place was known.
            engine.emit(Heard(2, 21, 15, startAyah = 20, startWord = 11))
            engine.emit(
                RecitationEvent.Withdrawn(printed.getValue(5).map { RecitationLocation(2, it.ayah.ayah, it.word) }),
            )
            engine.emit(RecitationEvent.Ended)
            take.review?.judge(mushaf) { practice }
            assertEquals(setOf(4), saved.pages.keys)
            assertEquals(PageStanding.CLEAN, saved.pages.getValue(4).standing)
        }

    @Test
    fun aNoteOnTheSoundOfAWordDoesNotReplaceThatItWasLeftOut() {
        practice.configure(practice.options.copy(teacher = true))
        listen()
        engine.emit(Heard(2, 19, 4, startWord = 1))
        engine.emit(Check("left", 2, 19, 3, "omitted_word", confirmed = false, provisional = true))
        assertEquals(3, take.stopped?.word?.word)
        engine.emit(Heard(2, 19, 2, startWord = 2))
        engine.emit(Heard(2, 19, 5, startWord = 2))
        engine.emit(Check("left", 2, 19, 3, "omitted_word", confirmed = false))
        engine.emit(Check("sound", 2, 19, 3, "ghunna", confirmed = true))
        engine.emit(RecitationEvent.Ended)
        assertEquals(setOf("missed:2:19:3", "sound"), checkNotNull(take.review).notes.map { it.key }.toSet())
    }

    @Test
    fun theRecordingLivesAsLongAsItsReview() {
        val deleted = mutableListOf<String>()

        fun recorded(path: String) = RecitationEvent.Recorded(TakeRecording(path) { deleted += path })
        listen()
        engine.emit(recorded("first"))
        engine.emit(RecitationEvent.Ended)
        assertEquals("first", take.review?.recording?.path)
        assertTrue(deleted.isEmpty())
        take.retry(engine)
        assertEquals(listOf("first"), deleted)

        // Closed while the last words were being written: nobody is left to delete it but the take itself.
        val late = engine.emit
        take.close()
        late(recorded("late"))
        assertEquals(listOf("first", "late"), deleted)
        assertNull(take.review)
    }

    @Test
    fun aReaderWhoKnowsRecitationReadsOnceThatItIsNowRecorded() {
        practice.configure(MemorizationPreferences(recitationIntroduced = true))
        val passage = Passage(2, 19, 20)
        take.recite(engine, passage)
        assertEquals(Phase.INTRO, take.phase)
        take.accept(engine)
        assertEquals(Phase.LOADING, take.phase)
        assertEquals(passage, engine.passage, "the introduction does not forget what was asked for")
        take.close()
        take.recite(engine)
        assertEquals(Phase.LOADING, take.phase)
    }

    @Test
    fun theTipGoesByTheExpectedLetterAndMistakesOfMemoryHaveNone() {
        assertEquals(Res.string.tip_qaf, tipFor("consonant_qaf_kaf", Slip("ق", "ك")))
        assertEquals(Res.string.tip_letter, tipFor("consonant_qaf_kaf", null))
        assertNull(tipFor("omitted_word", null))
    }

    private fun listen() {
        take.recite(engine)
        engine.emit(RecitationEvent.Listening)
    }

    private fun words(
        ayah: Int,
        numbers: IntRange,
    ) = numbers.map { WordRef(AyahKey(2, ayah), it) }
}
