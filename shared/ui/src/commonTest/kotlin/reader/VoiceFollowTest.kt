package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Failure
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Heard
import com.haithamassoli.aywabayan.ui.reader.VoiceFollow.Phase
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.testing.page10Line3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The reader's voice follow: the memorization's model without its test, and nothing left once it ends. */
class VoiceFollowTest {
    private val engine = FakeReciter()
    private var introduced = false
    private val follow = VoiceFollow({ introduced }, { introduced = true })

    private fun listen() {
        follow.request()
        if (follow.phase == Phase.INTRO) follow.accept()
        follow.start(engine)
        engine.emit(RecitationEvent.Listening)
    }

    @Test
    fun onlyTheFirstFollowExplainsAndItTakesTheWholeQuranWithoutPronunciation() {
        var begun = 0
        follow.request { begun++ }
        assertEquals(Phase.INTRO, follow.phase)
        follow.start(engine)
        assertNull(engine.request, "nothing starts before the reader accepts")
        assertEquals(0, begun, "the explanation stops nothing else, in case it is cancelled")
        follow.accept()
        assertEquals(1, begun)
        assertTrue(introduced)
        follow.start(engine)
        assertEquals(Phase.LOADING, follow.phase)
        assertNull(engine.passage)
        assertEquals(TakeRequest(passage = null), engine.request, "nothing checked, nothing recorded")
        follow.end()
        follow.request()
        assertEquals(Phase.LOADING, follow.phase)
    }

    @Test
    fun theWordStaysWhileTilawaSearchesAndNotesAreNotShown() {
        listen()
        assertTrue(follow.running)
        engine.emit(Heard(2, 1, 1))
        // The printed boxes of 2:1 count the basmala's four words before «الٓمٓ».
        assertEquals(WordRef(AyahKey(2, 1), 5), follow.word)
        engine.emit(Heard(2, 2, 3))
        engine.emit(RecitationEvent.Searching(listOf(AyahKey(2, 2), AyahKey(3, 7))))
        assertEquals(WordRef(AyahKey(2, 2), 3), follow.word)
        assertTrue(follow.searching)
        engine.emit(Check("a", 2, 2, 3, "wrong_word", confirmed = true))
        engine.emit(Heard(2, 2, 4))
        assertFalse(follow.searching)
        assertEquals(WordRef(AyahKey(2, 2), 4), follow.word)
    }

    @Test
    fun theRecitedAyahIsHighlightedOnceItsPageIsKnown() {
        listen()
        engine.emit(Heard(2, 2, 3))
        assertNull(follow.selection)
        follow.located(WordRef(AyahKey(2, 2), 3), 2)
        assertEquals(PageSelection(2, PageHit.Ayah(AyahKey(2, 2))), follow.selection)
        // The next ayah keeps the last page until its own is known, so the highlight does not blink at each ayah, and
        // a page looked up for a word the voice has already left is not applied to it.
        engine.emit(Heard(2, 6, 1))
        assertEquals(PageSelection(2, PageHit.Ayah(AyahKey(2, 6))), follow.selection)
        follow.located(WordRef(AyahKey(2, 6), 1), 3)
        follow.located(WordRef(AyahKey(2, 2), 3), 2)
        assertEquals(PageSelection(3, PageHit.Ayah(AyahKey(2, 6))), follow.selection)
    }

    @Test
    fun theLastPrintedWordOfAPageOpensTheNextOne() {
        // The only text of this page is line 3: 2:62 words 18–24, then 2:63 words 1–2.
        val page = page10Line3()
        assertEquals(10, page.pageAfter(WordRef(AyahKey(2, 62), 24)), "the end of an ayah is not the end of a page")
        assertEquals(11, page.pageAfter(WordRef(AyahKey(2, 63), 2)))
        assertEquals(10, page.pageAfter(WordRef(AyahKey(2, 64), 1)), "a word the page does not print")
        assertEquals(604, page10Line3(604).pageAfter(WordRef(AyahKey(2, 63), 2)), "nothing comes after the last page")
    }

    @Test
    fun endingReleasesTheMicrophoneAndIgnoresTheTakesLateEvents() {
        listen()
        engine.emit(Heard(1, 2, 1))
        val late = engine.emit
        follow.end()
        assertEquals(1, engine.cancels)
        late(Heard(1, 3, 1))
        late(RecitationEvent.Listening)
        assertEquals(Phase.IDLE, follow.phase)
        assertNull(follow.word)
        assertFalse(follow.running)
    }

    @Test
    fun aFailureOffersAnotherAttemptThatStartsANewTake() {
        listen()
        engine.emit(Heard(2, 6, 1))
        val failed = engine.emit
        failed(Failure.MICROPHONE)
        assertEquals(Phase.FAILED, follow.phase)
        assertEquals(Failure.MICROPHONE, follow.failure)
        follow.request()
        assertEquals(Phase.FAILED, follow.phase, "the button does not hide the failure")
        follow.retry()
        assertEquals(Phase.LOADING, follow.phase)
        assertNull(follow.failure)
        assertNull(follow.word, "the failed take's word is not shown before the new take hears one")
        failed(Heard(2, 7, 1))
        assertNull(follow.word, "the failed take's late events are dropped")
        assertTrue(follow.pending)
        follow.start(engine)
        engine.emit(RecitationEvent.Ended)
        assertEquals(Phase.IDLE, follow.phase)
    }
}
