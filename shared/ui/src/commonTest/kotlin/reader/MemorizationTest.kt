package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MemorizationTest {
    private val first = WordRef(AyahKey(1, 1), 1)
    private val second = first.copy(word = 2)
    private val next = WordRef(AyahKey(1, 2), 1)
    private val words = listOf(first, second, next)
    private var stored = MemorizationPreferences()

    private fun session() = Memorization(1, words, stored, save = { stored = it })

    @Test
    fun comparingCoversTheExerciseWithoutChangingRevealsOrMarks() {
        val practice = session()
        practice.toggle(first.ayah)
        practice.compare(first.ayah)
        assertTrue(practice.covered)
        assertEquals(first.ayah, practice.comparison?.start)
        practice.comparison = null
        assertFalse(practice.covered)
        assertEquals(listOf(first, second), words.filter(practice::visible))
        practice.recitation.choose()
        practice.compare(next.ayah)
        assertFalse(practice.covered)
    }

    @Test
    fun aHiddenNumberComesBackWithTheLastWordOfItsAyah() {
        assertTrue(session().numberShown(first.ayah))
        stored = stored.copy(hideNumbers = true)
        val practice = session()
        practice.reveal(first)
        assertFalse(practice.numberShown(first.ayah))
        practice.reveal(second)
        assertTrue(practice.numberShown(first.ayah))
        assertFalse(practice.numberShown(next.ayah))
    }

    @Test
    fun peeksExpireIndependentlyAndRenewOnTap() =
        runTest {
            val practice = session()
            practice.peek(first, this)
            practice.peek(second, this)
            advanceTimeBy(1000)
            practice.peek(first, this)
            advanceTimeBy(1000)
            runCurrent()
            assertTrue(practice.visible(first))
            assertFalse(practice.visible(second))
            advanceTimeBy(1000)
            runCurrent()
            assertFalse(practice.visible(first))
        }

    @Test
    fun strokesExpireTogetherTwoSecondsAfterReleaseAndAnAyahTapPinsOnlyThatAyah() =
        runTest {
            val practice = session()
            val stroke = practice.Hint()
            stroke.show(first)
            advanceTimeBy(3000)
            stroke.show(next)
            assertTrue(practice.peeking(first))
            stroke.release(this)
            advanceTimeBy(1999)
            assertTrue(practice.peeking(first))
            assertTrue(practice.peeking(next))
            val taps = PracticeTaps(practice, this, 300, testScheduler.timeSource)
            taps.tap(PageHit.Ayah(first.ayah))
            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf(first, second), words.filter(practice::visible))
            assertFalse(practice.peeking(first))
            taps.tap(PageHit.Ayah(first.ayah))
            assertFalse(words.any(practice::visible))
        }

    @Test
    fun aSecondStrokeRenewsOnlyCrossedWordsAndCannotHideRecitedWords() =
        runTest {
            val practice = session()
            practice.marks.toggle(first)
            val earlier = practice.Hint()
            words.forEach(earlier::show)
            earlier.release(this)
            advanceTimeBy(1000)
            val later = practice.Hint()
            later.show(second)
            later.show(next)
            later.release(this)
            practice.reveal(next)
            advanceTimeBy(1000)
            runCurrent()
            assertFalse(practice.visible(first))
            assertTrue(practice.peeking(second))
            advanceTimeBy(1000)
            runCurrent()
            assertEquals(listOf(next), words.filter(practice::visible))
            assertEquals(MarkColor.ORANGE, practice.marks.color(first))
        }

    @Test
    fun stepCompletesPartialAyahAndSkipsRevealedOnes() {
        val practice = session()
        practice.toggle(next.ayah)
        practice.reveal(first)
        assertTrue(practice.visible(first))
        assertFalse(practice.visible(second))
        practice.step(true)
        assertTrue(words.all(practice::visible))
        practice.step(false)
        assertFalse(practice.visible(next))
        assertTrue(practice.visible(second))
        practice.toggle(first.ayah)
        assertFalse(words.any(practice::visible))
    }

    @Test
    fun onlyMarksSurviveResetAndPageChanges() {
        val practice = session()
        practice.marks.toggle(first)
        practice.setPageVisible(true)
        practice.setPageVisible(false)
        assertFalse(words.any(practice::visible))
        assertTrue(session().marks.color(first) == MarkColor.ORANGE)
        session().marks.toggle(first)
        assertTrue(session().marks.color(first) == null)
    }

    @Test
    fun quickTapsMustBeOnTheSameWordToMarkIt() =
        runTest {
            val practice = session()
            val taps = PracticeTaps(practice, this, 300, testScheduler.timeSource)
            taps.tap(PageHit.Word(first))
            assertTrue(practice.visible(first))
            taps.tap(PageHit.Word(second))
            assertTrue(practice.marks.color(second) == null)
            advanceTimeBy(350)
            taps.tap(PageHit.Word(second))
            assertTrue(practice.marks.color(second) == null)
            taps.tap(PageHit.Word(second))
            assertTrue(practice.marks.color(second) == MarkColor.ORANGE)
            practice.marks.set(second, MarkColor.GREEN)
            assertTrue(session().marks.color(second) == MarkColor.GREEN)
            practice.setPageVisible(true)
            assertTrue(words.all(practice::visible))
        }

    @Test
    fun peekedWordsAreToldApartFromRevealedOnes() =
        runTest {
            val practice = session()
            practice.peek(first, this)
            assertTrue(practice.peeking(first))
            practice.toggle(first.ayah)
            assertFalse(practice.peeking(first))
            assertTrue(practice.visible(first))
            practice.choosingColor = next
            assertTrue(practice.peeking(next))
            practice.choosingColor = null
            assertFalse(practice.visible(next))
        }

    @Test
    fun wordStepsMoveOneWordAtATime() {
        stored = MemorizationPreferences(byWord = true)
        val practice = session()
        practice.step(true)
        assertTrue(practice.visible(first))
        assertFalse(practice.visible(second))
        practice.step(true)
        practice.step(true)
        assertTrue(words.all(practice::visible))
        practice.step(false)
        assertFalse(practice.visible(next))
        assertTrue(practice.visible(second))
    }

    @Test
    fun changingTheDefaultColorKeepsExistingMarks() {
        val practice = session()
        practice.marks.toggle(first)
        practice.adopt(stored.copy(defaultColor = MarkColor.BLUE))
        assertEquals(MarkColor.ORANGE, practice.marks.color(first))
        practice.marks.toggle(second)
        assertEquals(MarkColor.BLUE, practice.marks.color(second))
    }

    @Test
    fun secondsReadWithTheArabicDecimalSeparator() {
        assertEquals("١٫٥", secondsLabel(15))
        assertEquals("٢", secondsLabel(20))
    }

    @Test
    fun theExerciseSurvivesRebuildingTheSamePage() =
        runTest {
            val sessions = PracticeSessions({ stored }) { stored = it }
            val page = sessions.of(1, words)
            page.peek(first, this)
            page.toggle(next.ayah)
            // Back from the settings: the same exercise, with the preferences changed there.
            stored = stored.copy(byWord = true)
            val back = sessions.of(1, words)
            assertSame(page, back)
            assertTrue(back.options.byWord)
            assertTrue(back.visible(next))
            assertFalse(back.peeking(first))
            // A page turn starts a fresh exercise.
            val turned = sessions.of(2, listOf(WordRef(AyahKey(1, 3), 1)))
            assertFalse(turned.visible(next))
        }

    @Test
    fun onlyAyahsRevealedEntirelyCountAsShown() {
        val practice = session()
        assertEquals(0, practice.revealedAyahs.size)
        practice.reveal(first)
        assertEquals(0, practice.revealedAyahs.size)
        practice.reveal(second)
        assertEquals(1, practice.revealedAyahs.size)
        practice.setPageVisible(true)
        assertEquals(2, practice.revealedAyahs.size)
    }

    @Test
    fun aScreenReaderOpensTheCardOfTheNextHiddenWord() {
        val practice = session()
        assertEquals(first, practice.nextHiddenWord())
        practice.reveal(first)
        assertEquals(second, practice.nextHiddenWord())
        practice.setPageVisible(true)
        assertEquals(null, practice.nextHiddenWord())
    }

    @Test
    fun theEyeShowsThePageUnlessAllOfItShowsAndThenCoversIt() {
        val practice = session()
        assertFalse(practice.wholePageShown)
        // Part of the page shown: the eye shows the rest rather than covering what the reader has recalled.
        practice.reveal(first)
        practice.toggleWholePage()
        assertTrue(words.all(practice::visible))
        assertTrue(practice.wholePageShown)
        practice.toggleWholePage()
        assertFalse(words.any(practice::visible))
        assertFalse(practice.wholePageShown)
        // A page still loading has no words: nothing to show, so the eye is not on.
        assertFalse(Memorization(2, emptyList(), stored, save = {}).wholePageShown)
    }

    @Test
    fun theControlsOverThePageLeaveOnEachRecallButStayForTheEye() =
        runTest {
            val practice = session()
            var before = practice.recalls

            fun leaves(action: () -> Unit): Boolean {
                action()
                return (practice.recalls != before).also { before = practice.recalls }
            }
            assertTrue(leaves { practice.step(forward = true) })
            assertTrue(leaves { practice.step(forward = false) })
            assertTrue(leaves { practice.toggle(first.ayah) })
            assertTrue(leaves { practice.peek(next, this) })
            assertTrue(leaves { practice.stepWholePage(forward = true) })
            assertFalse(leaves { practice.toggleWholePage() })
        }

    @Test
    fun showingAnAyahFromTheWordCardNeverHidesIt() {
        val practice = session()
        practice.showAyah(first.ayah)
        assertEquals(listOf(first, second), words.filter(practice::visible))
        practice.showAyah(first.ayah)
        assertEquals(listOf(first, second), words.filter(practice::visible))
    }

    @Test
    fun theStepToggleSavesTheSettingOfTheSettingsScreen() {
        val practice = session()
        practice.stepByWord(true)
        assertTrue(stored.byWord)
        practice.step(forward = true)
        assertEquals(listOf(first), words.filter(practice::visible))
        practice.stepByWord(false)
        assertFalse(stored.byWord)
    }

    @Test
    fun aSwatchMarksTheWordAndTheSelectedOneUnmarksIt() {
        val practice = session()
        practice.marks.choose(first, MarkColor.BLUE)
        assertEquals(MarkColor.BLUE, practice.marks.color(first))
        practice.marks.choose(first, MarkColor.GREEN)
        assertEquals(MarkColor.GREEN, practice.marks.color(first))
        assertEquals(MarkColor.GREEN, stored.marks[first.toString()]?.color)
        practice.marks.choose(first, MarkColor.GREEN)
        assertEquals(null, practice.marks.color(first))
        assertFalse(first.toString() in stored.marks)
    }
}
