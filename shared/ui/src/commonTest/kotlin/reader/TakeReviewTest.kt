package com.haithamassoli.aywabayan.ui.reader

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzRecitation
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzUnit
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.practice.Madd
import com.haithamassoli.aywabayan.core.practice.MaddRule
import com.haithamassoli.aywabayan.core.practice.Slip
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.reader.Recitation.Phase
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Heard
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.tip_lazim
import com.haithamassoli.aywabayan.ui.resources.tip_letter
import com.haithamassoli.aywabayan.ui.resources.tip_madd
import com.haithamassoli.aywabayan.ui.resources.tip_qaf
import com.haithamassoli.aywabayan.ui.testing.FakeHifzRepository
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What is left of a take once it ended: its notes, its recording and the result of its pages. */
class TakeReviewTest {
    private val engine = FakeReciter()

    private val printed =
        mapOf(
            4 to words(17, 1..10) + words(18, 1..10) + words(19, 1..20) + words(20, 1..10) + words(24, 1..10),
            5 to words(25, 1..15),
        )
    private val mushaf =
        FakeMushafRepository(
            pages = printed.mapValues { (_, words) -> words.map { it.ayah }.distinct() },
            words = printed,
        )
    private val recorded = mutableListOf<HifzRecitation>()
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
        assertEquals(AyahKey(2, 19)..AyahKey(2, 19), review.ayahs)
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
    fun onlyATakeWithNothingNotedIsCalledClean() {
        assertEquals(TakeOutcome.NOTES, takeOutcome(notes = 1, noted = true, slips = 1, heard = true))
        assertEquals(TakeOutcome.SLIPS, takeOutcome(notes = 0, noted = true, slips = 1, heard = true))
        assertEquals(TakeOutcome.NONE_LEFT, takeOutcome(notes = 0, noted = true, slips = 0, heard = true))
        assertEquals(TakeOutcome.UNHEARD, takeOutcome(notes = 0, noted = false, slips = 0, heard = false))
        assertEquals(TakeOutcome.CLEAN, takeOutcome(notes = 0, noted = false, slips = 0, heard = true))
        // The similar places are looked up after the notes are there.
        assertEquals(TakeOutcome.PENDING, takeOutcome(notes = 0, noted = false, slips = null, heard = true))
        assertEquals(TakeOutcome.UNHEARD, takeOutcome(notes = 0, noted = false, slips = null, heard = false))
    }

    @Test
    fun aPageRecitedWholeIsRecordedAndFollowsTheDismissals() =
        runTest {
            listen()
            practice.Hint().show(WordRef(AyahKey(2, 20), 3))
            engine.emit(Heard(2, 19, 20, startWord = 1))
            engine.emit(Heard(2, 20, 10, startAyah = 19, startWord = 18))
            engine.emit(Check("a", 2, 19, 3, "omitted_word", confirmed = true))
            engine.emit(Check("again", 2, 19, 3, "added_word", confirmed = true))
            engine.emit(Check("sound", 2, 19, 5, "ghunna", confirmed = true))
            engine.emit(RecitationEvent.Ended)
            val review = checkNotNull(take.review)
            review.judge(mushaf, knowing(4 to 19..20)) { all, _ -> recorded += all }
            val first = recorded.single()
            assertEquals(listOf(19, 20), first.ayahs, "a word left out and a word uncovered")
            assertEquals(review.report.timestamp, first.at)

            for (note in review.notes.filter { it.warning.word.word == 3 }) review.toggle(note, practice)
            assertEquals(listOf(20), recorded.last().ayahs)
            assertEquals(first.at, recorded.last().at, "the correction replaces the first result")

            review.grade(review.results.single().part, HifzStrength.LOST)
            assertEquals(HifzStrength.LOST, recorded.last().grade)
        }

    @Test
    fun whatIsNotInTheRecordJoinsItOnlyWhenTheReaderSaysSo() =
        runTest {
            listen()
            engine.emit(Heard(2, 18, 10, startAyah = 17, startWord = 1))
            engine.emit(Heard(2, 24, 10, startAyah = 19, startWord = 1))
            engine.emit(RecitationEvent.Ended)
            val review = checkNotNull(take.review)
            review.judge(mushaf, HifzRecord()) { all, _ -> recorded += all }
            assertTrue(recorded.isEmpty())
            val result = review.results.single()
            assertFalse(result.counts)
            review.add(result.part)
            assertEquals(17 to 24, recorded.single().let { it.from to it.to })
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun closingTheReviewAtOnceKeepsTheResultAndAPlanChangedMeanwhile() =
        runTest {
            val hifz = FakeHifzRepository(knowing(4 to 19..20))
            listen()
            engine.emit(Heard(2, 20, 10, startAyah = 19, startWord = 1))
            engine.emit(RecitationEvent.Ended)
            TakeResults(mushaf, hifz, { null }, this, Logger(StaticConfig())).save(take)
            take.close()
            hifz.update { it.copy(plan = it.plan.copy(minutes = 45)) }
            advanceUntilIdle()
            val record = hifz.record.value
            assertEquals(
                1,
                record.units
                    .single()
                    .results.size,
            )
            assertEquals(45, record.plan.minutes)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aPlaceMixedIsRecordedAndTakenBackWithItsNote() =
        runTest {
            val hifz = FakeHifzRepository(knowing(4 to 19..20))
            val table = SimilarTable("1\t2:19:3-6/4,3:1:3-6/4")
            listen()
            engine.emit(Heard(2, 20, 10, startAyah = 19, startWord = 1))
            engine.emit(Check("changed", 2, 19, 4, "wrong_word", confirmed = true))
            engine.emit(RecitationEvent.Ended)
            TakeResults(mushaf, hifz, { table }, this, Logger(StaticConfig())).save(take)
            advanceUntilIdle()
            assertEquals(
                listOf("2:19|3:1"),
                hifz.record.value.pairs
                    .map { it.id },
            )
            val review = checkNotNull(take.review)
            review.toggle(review.notes.single(), practice)
            advanceUntilIdle()
            assertEquals(emptyList(), hifz.record.value.pairs)
        }

    /** The page is written first, and the place mixed on it is judged with the page in the record. */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aPlaceMixedOnAPageTheTakeAddsIsRecordedWithIt() =
        runTest {
            val stored = FakeHifzRepository(knowing(5 to 25..25))
            val slow =
                object : HifzRepository by stored {
                    override suspend fun update(transform: (HifzRecord) -> HifzRecord) {
                        yield()
                        stored.update(transform)
                    }
                }
            listen()
            engine.emit(Heard(2, 18, 10, startAyah = 17, startWord = 1))
            engine.emit(Heard(2, 24, 10, startAyah = 19, startWord = 1))
            engine.emit(Check("changed", 2, 19, 4, "wrong_word", confirmed = true))
            engine.emit(RecitationEvent.Ended)
            TakeResults(
                mushaf,
                slow,
                { SimilarTable("1\t2:19:3-6/4,3:1:3-6/4") },
                this,
                Logger(StaticConfig()),
            ).save(take)
            advanceUntilIdle()
            assertEquals(emptyList(), stored.record.value.pairs)
            val review = checkNotNull(take.review)
            review.add(review.results.single().part)
            advanceUntilIdle()
            assertEquals(
                listOf("2:19|3:1"),
                stored.record.value.pairs
                    .map { it.id },
            )
        }

    @Test
    fun goingBackKeepsWhatWasReadFurtherOnButNotTheWordsTilawaTakesBack() =
        runTest {
            listen()
            engine.emit(Heard(2, 20, 10, startAyah = 19, startWord = 6))
            engine.emit(Heard(2, 19, 10, startWord = 1))
            // All of page 5, taken for its opening before the place was known.
            engine.emit(Heard(2, 25, 15, startWord = 1))
            engine.emit(
                RecitationEvent.Withdrawn(printed.getValue(5).map { RecitationLocation(2, it.ayah.ayah, it.word) }),
            )
            engine.emit(RecitationEvent.Ended)
            assertEquals(Passage(2, 19, 20), take.repeatRange, "25 was never read")
            assertEquals(2, take.report?.ayahs)
            take.review?.judge(mushaf, knowing(4 to 19..20, 5 to 25..25)) { all, _ -> recorded += all }
            assertEquals(listOf(19 to 20), recorded.map { it.from to it.to })
            assertEquals(HifzStrength.STRONG, recorded.single().grade)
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
    fun aWordLeftOutHasNoNotesOnItsSoundAndNoNoteTwice() {
        listen()
        engine.emit(Heard(2, 19, 9, startWord = 1))
        engine.emit(Check("before", 2, 19, 3, "ghunna", confirmed = true))
        engine.emit(Check("left", 2, 19, 3, "omitted_word", confirmed = false, provisional = true))
        assertEquals(setOf("before", "left"), take.warnings.keys, "it may still be taken back")
        engine.emit(Check("left", 2, 19, 3, "omitted_word", confirmed = true))
        engine.emit(Check("after", 2, 19, 3, "short_vowel", confirmed = true))
        assertEquals("left", take.latest, "a note that is not kept is not shown either")

        engine.emit(Check("once", 2, 19, 5, "short_vowel", confirmed = true))
        engine.emit(Check("other", 2, 19, 5, "ghunna", confirmed = true))
        engine.emit(Check("twice", 2, 19, 5, "short_vowel", confirmed = true))
        engine.emit(Check("doubt", 2, 19, 5, "short_vowel", confirmed = false, provisional = true))
        engine.emit(RecitationEvent.Ended)
        assertEquals(setOf("left", "other", "twice"), checkNotNull(take.review).notes.map { it.key }.toSet())
    }

    @Test
    fun theSlipsFollowTheOrderOfTheTakeAndTheNotesThatStand() {
        val table =
            SimilarTable(
                """
                1	2:19:3-6/4,2:24:3-6/4
                2	2:17:3-5/4,3:1:3-5/4
                3	2:18:3-5/4,3:2:3-5/4
                """.trimIndent(),
            )
        listen()
        engine.emit(Heard(2, 17, 10, startWord = 1))
        engine.emit(Check("changed", 2, 17, 4, "wrong_word", confirmed = true))
        engine.emit(Heard(2, 18, 10, startWord = 1))
        engine.emit(Check("sound", 2, 18, 4, "ghunna", confirmed = true))
        engine.emit(Check("extra", 2, 18, 4, "added_word", confirmed = true))
        engine.emit(Heard(2, 19, 6, startWord = 1))
        engine.emit(Heard(2, 24, 10, startWord = 5))
        engine.emit(RecitationEvent.Ended)
        val review = checkNotNull(take.review)

        fun slips() = review.slips(table).map { it.from to it.to }
        val moved = AyahKey(2, 19) to AyahKey(2, 24)
        assertEquals(
            listOf(moved, AyahKey(2, 17) to null),
            slips(),
            "neither a sound nor a word added is a place mixed",
        )
        review.toggle(review.notes.first { it.key == "changed" }, practice)
        assertEquals(listOf<Pair<AyahKey, AyahKey?>>(moved), slips())
    }

    @Test
    fun aMoveOutOfThePassageIsSeenAndOneTakenBackIsNot() {
        val table = SimilarTable("1	2:19:3-6/4,2:24:3-6/4")

        fun slipsOf(vararg events: RecitationEvent): List<Pair<AyahKey, AyahKey?>> {
            take.choose()
            take.start(engine, Passage(2, 17, 19))
            engine.emit(RecitationEvent.Listening)
            events.forEach { engine.emit(it) }
            engine.emit(RecitationEvent.Ended)
            return checkNotNull(take.review).slips(table).map { it.from to it.to }.also { take.close() }
        }
        val here = Heard(2, 19, 5, startWord = 1, startAyah = 18)
        assertEquals(listOf(AyahKey(2, 19) to AyahKey(2, 24)), slipsOf(here, Heard(2, 24, 10, startWord = 5)))

        val taken = (4..10).map { RecitationLocation(2, 24, it) }
        val chosen = Heard(2, 24, 10, startWord = 1)
        assertEquals(
            emptyList(),
            slipsOf(here, Heard(2, 24, 10, startWord = 4), RecitationEvent.Withdrawn(taken), here, chosen),
        )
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

    /** A record that holds ayahs of Al-Baqarah, by their page. */
    private fun knowing(vararg known: Pair<Int, IntRange>) =
        HifzRecord(
            started = true,
            units =
                known.map { (page, ayahs) ->
                    HifzUnit(MushafUnits.ofPage(page).single().id, ayahs.first, ayahs.last)
                },
        )

    private fun words(
        ayah: Int,
        numbers: IntRange,
    ) = numbers.map { WordRef(AyahKey(2, ayah), it) }
}
