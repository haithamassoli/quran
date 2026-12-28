package com.haithamassoli.aywabayan.ui.hifz

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzHeard
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.ayahIndex
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.ui.reader.FakeReciter
import com.haithamassoli.aywabayan.ui.reader.Passage
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent
import com.haithamassoli.aywabayan.ui.reader.RecitationLocation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a test makes of an answer said to the microphone, from the events of the engine. */
class AnswerTakeTest {
    /** البقرة 3 and 4 of eight and twelve words; the first three stand in the question. */
    private val rows =
        listOf(3 to 8, 4 to 12).map { (ayah, words) ->
            val text = (1..words).joinToString(" ") { "كلمة" }
            SearchableAyah(AyahKey(2, ayah), 2, text, text)
        }
    private val question = HifzQuestion(HifzQuestionKind.CONTINUE, 9, 9, 10)
    private val reciter = FakeReciter()
    private var heard: HifzHeard? = null

    private fun take(
        examined: Boolean = false,
        introduced: Boolean = true,
    ) = AnswerTake(TestVoice(introduced, vibration = true) {}, question, AnswerWords(rows, given = 3), 15, examined) {
        heard = it
    }

    private fun AnswerTake.listening() =
        apply {
            request()
            start(reciter)
            reciter.emit(RecitationEvent.Listening)
        }

    /** The voice reads the words from [first] on, up to [word] of [ayah]. */
    private fun reads(
        ayah: Int,
        word: Int,
        firstAyah: Int = ayah,
        first: Int = 1,
    ) = reciter.emit(RecitationEvent.Heard(2, ayah, word, firstAyah, first))

    private fun misses(
        ayah: Int,
        word: Int,
        confirmed: Boolean,
        kind: String = "omitted_word",
    ) = reciter.emit(
        RecitationEvent.Check("$ayah:$word", 2, ayah, word, kind, confirmed, provisional = !confirmed),
    )

    private fun AnswerTake.ended() {
        finish()
        reciter.emit(RecitationEvent.Ended)
    }

    @Test
    fun theWordsThatWentWrongAreFoundInTheAnswer() {
        val take = take().listening()
        assertEquals(Passage(2, 3, 4), reciter.passage)
        assertEquals(false, reciter.request?.record)
        reads(3, 8, first = 4)
        reads(4, 5)
        reads(4, 12, first = 7)
        misses(4, 6, confirmed = true)
        // Only suspected when the reader ended it, and taken back: neither is held against them.
        misses(4, 9, confirmed = false)
        take.ended()
        assertEquals(HifzHeard(HifzStrength.FAIR, listOf(13), prompts = 1, ayahs = listOf(ayahIndex(2, 4))), heard)
    }

    /** What comes out from under the bars, and when a silence is the end of the answer and not a pause. */
    @Test
    fun theWordsHeardComeOutAndTheLastOfThemEndsTheTake() {
        val take = take().listening()
        reads(3, 8, first = 4)
        assertEquals((3..7).toSet(), take.read)
        assertEquals(7, take.at)
        reciter.emit(RecitationEvent.Withdrawn(listOf(RecitationLocation(2, 3, 8))))
        assertEquals((3..6).toSet(), take.read)
        // The tracker jumped to the end: what was left out is not done.
        reads(4, 12, first = 12)
        assertEquals(false, take.through)
        reads(4, 11)
        assertTrue(take.through)
        take.ended()
        assertEquals(false, take.through)
        take.listening()
        assertEquals(emptySet(), take.read)
        // The words the reader had shown to them need not be said.
        take.cancel()
        take.request(hints = 5)
        take.start(reciter)
        reciter.emit(RecitationEvent.Listening)
        reads(4, 12)
        assertTrue(take.through)
    }

    /** One bar for the words of a line: a bar for each would tell how long they are. */
    @Test
    fun theWordsStillToSayAreUnderOneBarAndAreNotReadAloud() {
        val line = AnswerLine(AnswerWords(rows, given = 3), until = 20)
        assertTrue(line.text.endsWith("كلمة\u00A0٤") && "كلمة\u00A0٣ كلمة" in line.text)
        val look = { place: Int -> if (place < 3 || place == 10) WordLook.SHOWN else WordLook.HIDDEN }
        assertEquals(
            listOf(line.range(3).first..line.range(9).last, line.range(11).first..line.range(19).last),
            line.bars(look).map { it.first },
        )
        assertEquals(List(4) { "كلمة" }.joinToString(" "), line.spoken(look))
        assertEquals(2, line.bars { if (it < 5) WordLook.SAID else WordLook.HIDDEN }.size)
    }

    @Test
    fun silenceIsNoAnswer() {
        val take = take().listening()
        take.ended()
        assertNull(heard)
        assertTrue(take.unheard && !take.running)
        // The next attempt starts clean.
        take.listening()
        assertEquals(false, take.unheard)
    }

    @Test
    fun theReaderIsToldWhatListeningDoesBeforeTheFirstTake() {
        val take = take(introduced = false)
        take.request()
        take.start(reciter)
        assertNull(reciter.request)
        take.accept()
        take.start(reciter)
        assertEquals(Passage(2, 3, 4), reciter.passage)
    }

    @Test
    fun aTakeLeftBehindSaysNothing() {
        val take = take().listening()
        reads(3, 8)
        take.cancel()
        assertEquals(1, reciter.cancels)
        reads(4, 12)
        reciter.emit(RecitationEvent.Ended)
        assertNull(heard)
    }

    /** One mistake put right after the stop, one word given: a prompt and an opening. */
    @Test
    fun anExamStopsTheReaderAndCountsAsAnExaminerWould() {
        val take = take(examined = true).listening()
        reads(3, 8)
        misses(4, 2, confirmed = false)
        assertEquals(9, take.stopped)
        assertEquals(1, reciter.alerts)
        reads(4, 1, firstAyah = 3, first = 6)
        reads(4, 4, firstAyah = 3, first = 6)
        reciter.emit(RecitationEvent.Check("4:2", 2, 4, 2, "omitted_word", confirmed = false))
        misses(4, 7, confirmed = false)
        take.tell()
        assertNull(take.stopped)
        assertEquals(14, take.told?.let(AnswerWords(rows, 3)::placeOf))
        reads(4, 12, first = 7)
        assertNull(take.told)
        take.ended()
        assertEquals(listOf(9, 14), heard?.faults)
        assertEquals(1 to 1, heard?.run { prompts to openings })
    }

    /** The question already shows these: nobody has to recite them, so no exam stops there. */
    @Test
    fun anExamDoesNotStopInTheWordsOfTheQuestion() {
        val take = take(examined = true).listening()
        reads(3, 4, first = 4)
        misses(3, 2, confirmed = false)
        assertNull(take.stopped)
        assertEquals(0, reciter.alerts)
    }

    @Test
    fun onlyTheQuestionsMissedAreAskedAgainEachTimeOnAScreenOfItsOwn() {
        val other = question.copy(ayah = 20, first = 20, last = 20)
        val run =
            HifzTestRun(
                listOf(question, other),
                listOf(HifzAnswer(question, HifzStrength.STRONG), HifzAnswer(other, HifzStrength.LOST)),
            )
        val again = quickTest.retry(run)
        assertEquals(listOf(other), again?.again)
        val missed = HifzTestRun(listOf(other), listOf(HifzAnswer(other, HifzStrength.WEAK)))
        assertTrue(again != null && again.retry(missed) != again)
        assertNull(again.retry(HifzTestRun(listOf(other), listOf(HifzAnswer(other, HifzStrength.FAIR)))))
        assertNull(placementOf(2).retry(run).also { assertEquals(HifzTestKind.PLACEMENT, placementOf(2).kind) })
    }
}
