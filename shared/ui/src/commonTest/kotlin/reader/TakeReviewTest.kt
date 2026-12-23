package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.practice.Madd
import com.haithamassoli.aywabayan.core.practice.MaddRule
import com.haithamassoli.aywabayan.core.practice.PageStanding
import com.haithamassoli.aywabayan.core.practice.Slip
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.PageResult
import com.haithamassoli.aywabayan.ui.reader.Recitation.Phase
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Heard
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.tip_lazim
import com.haithamassoli.aywabayan.ui.resources.tip_letter
import com.haithamassoli.aywabayan.ui.resources.tip_madd
import com.haithamassoli.aywabayan.ui.resources.tip_qaf
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun closingTheReviewAtOnceKeepsTheResultAndASettingChangedMeanwhile() =
        runTest {
            listen()
            engine.emit(Heard(2, 20, 10, startAyah = 19, startWord = 1))
            engine.emit(RecitationEvent.Ended)
            var stored = practice.options
            TakeResults(mushaf, this, Logger(StaticConfig())) { stored }.save(take)
            take.close()
            stored = stored.copy(hideNumbers = !stored.hideNumbers)
            advanceUntilIdle()
            assertEquals(setOf(4), saved.pages.keys)
            assertEquals(stored.hideNumbers, saved.hideNumbers)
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
            assertEquals(Passage(2, 19, 20), take.repeatRange, "ayah 20 was begun, 21 never read")
            assertEquals(2, take.report?.ayahs)
            take.review?.judge(mushaf) { practice }
            assertEquals(setOf(4), saved.pages.keys)
            assertEquals(PageStanding.CLEAN, saved.pages.getValue(4).standing)
        }

    @Test
    fun wordsTakenBackAreCoveredUntilTheyAreHeardAgain() {
        listen()
        val (hinted, voiced) = words(19, 1..2)
        practice.reveal(hinted)
        engine.emit(Heard(2, 19, 2, startWord = 1))
        engine.emit(RecitationEvent.Withdrawn(listOf(RecitationLocation(2, 19, 1), RecitationLocation(2, 19, 2))))
        assertTrue(practice.visible(hinted), "the reader uncovered it")
        assertFalse(practice.visible(voiced))
        engine.emit(Heard(2, 19, 2, startWord = 1))
        assertTrue(practice.visible(voiced))
    }

    @Test
    fun theOpeningOfAlBaqarahIsTakenBackWithItsBasmala() {
        val opening = (1..5).map { WordRef(AyahKey(2, 1), it) }
        val page = Memorization(2, opening, saved, save = { saved = it })
        page.recitation.recite(engine)
        engine.emit(RecitationEvent.Listening)
        engine.emit(Heard(2, 1, 1, startWord = 1))
        assertTrue(opening.all(page::visible))
        engine.emit(RecitationEvent.Withdrawn(listOf(RecitationLocation(2, 1, 1))))
        assertTrue(opening.none(page::visible))
        engine.emit(RecitationEvent.Ended)
        assertTrue(opening.none(page.recitation.metrics.evidence::read))
        assertEquals(0, page.recitation.report?.ayahs)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aPageChosenOnTheMapIsNotRecitedOnceTheReaderTurnedAway() =
        runTest {
            var place by mutableStateOf(1 to true)

            suspend fun ready(vararg turns: Pair<Int, Boolean>): Boolean {
                place = 1 to true
                val ready = async { pageReady(604) { place } }
                for (turn in turns) {
                    runCurrent()
                    place = turn
                    Snapshot.sendApplyNotifications()
                }
                return ready.await()
            }
            assertTrue(ready(604 to false, 604 to true))
            assertFalse(ready(2 to true, 604 to true), "another page")
            assertFalse(ready(604 to false, 1 to true, 604 to true), "there and back, before its words came")
            assertFalse(ready(604 to false), "a page that does not load")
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
        assertEquals(Res.string.tip_lazim, tipFor("madd_natural", null, Madd(MaddRule.LAZIM, 3)))
        assertEquals(Res.string.tip_madd, tipFor("madd_natural", null))
    }

    @Test
    fun theLengthOfAMaddIsReadFromTheEventAndSavedWithTheResult() {
        fun note(json: String) =
            RecitationLocation(2, 19, 5).decision("m", "madd_natural", "confirmed", due = false, json = json)
        val length = """{"held":2.7,"expected":{"min":4,"max":5},"direction":"short","rule":"muttasil"}"""
        val event = checkNotNull(note("""{"type":"checker","madd":$length}"""))
        assertEquals(Madd(MaddRule.MUTTASIL, 3), event.madd)
        assertNull(note("""{"madd":{"held":"long"}}""")?.madd, "another shape in a later engine")

        listen()
        engine.emit(Heard(2, 19, 20, startWord = 1))
        engine.emit(event)
        engine.emit(RecitationEvent.Ended)
        practice.saveResult(checkNotNull(take.review).report)
        val warning =
            saved.reports
                .single()
                .warnings
                .single()
        assertEquals(event.madd, warning.length)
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
