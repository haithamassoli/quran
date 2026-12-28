package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.Excerpts
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.data.listening.ListeningPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

/** The selected recitations, and the voices that recorded only some of the surahs. */
@OptIn(ExperimentalCoroutinesApi::class)
class ListeningExcerptsTest {
    private val library = TestLibrary()
    private val player = TestPlayer()
    private val clock = TestTimeSource()
    private val talib = Reciters.require("saleh-talib")

    /** One whose reciter goes back to an ayah already recited. */
    private val repeated =
        Excerpts.all.first {
            it.marks
                .map { mark -> mark.ayah }
                .toSet()
                .size < it.marks.size
        }

    private fun TestScope.controller() =
        ListeningController(library, backgroundScope, clock, { player }) { it }.also { runCurrent() }

    private val ListeningController.now get() = state.value

    /** The surah, the ayah and the voice of the reader, before an excerpt. */
    private fun TestScope.atOwnPlace(): ListeningController =
        controller().apply {
            choose(Reciters.require("alafasy"), 2)
            selectAyah(255)
            runCurrent()
        }

    @Test
    fun anExcerptLeavesTheReadersPlaceAsItWasAndGivesItBack() =
        runTest {
            val controller = atOwnPlace()
            val saved = library.restore()
            controller.playExcerpt(repeated)
            runCurrent()
            assertEquals(repeated.url, player.path)
            assertEquals(repeated.name, controller.now.voice)
            controller.nextAyah()
            controller.setSpeed(150)
            runCurrent()
            assertEquals(saved.copy(speed = 150), library.restore())
            controller.selectReciter(Reciters.require("husary"))
            runCurrent()
            assertEquals("husary/2:255", player.path)
            assertNull(controller.now.excerpt)

            controller.playExcerpt(repeated)
            runCurrent()
            controller.close()
            assertEquals(AyahKey(2, 255), controller.now.key)
            assertNull(controller.now.excerpt)
            assertFalse(controller.now.active)
        }

    @Test
    fun theVoiceChosenBeforeAnExcerptCanBeGoneBackTo() =
        runTest {
            val controller = atOwnPlace()
            controller.playExcerpt(repeated)
            runCurrent()
            controller.selectReciter(Reciters.require("alafasy"))
            runCurrent()
            assertEquals("alafasy/2:255", player.path)
        }

    @Test
    fun aRepeatedAyahIsPassedByItsMark() =
        runTest {
            val controller = controller()
            controller.playExcerpt(repeated)
            runCurrent()
            val heard = mutableListOf(controller.now.key.ayah)
            repeat(repeated.marks.lastIndex) {
                player.end()
                runCurrent()
                heard += controller.now.key.ayah
            }
            assertEquals(repeated.marks.map { it.ayah }, heard)
            assertEquals(repeated.marks.size, controller.now.place)
            controller.seek(1)
            runCurrent()
            assertEquals(repeated.key(0), controller.now.key)
            val ayahs = repeated.marks.map { it.ayah }.toSet()
            assertEquals(ayahs.size - 1, controller.now.ayahsLeft, "an ayah that returns is one ayah")
            controller.previousAyah()
            assertEquals(1, controller.now.place)
        }

    @Test
    fun theListPlaysOnAndEndsWithItsLast() =
        runTest {
            val controller = controller()
            val (before, last) = Excerpts.all.takeLast(2)
            controller.playExcerpt(before)
            controller.seek(before.marks.size)
            runCurrent()
            player.end()
            runCurrent()
            assertEquals(last, controller.now.excerpt?.excerpt)
            assertTrue(controller.now.playing)
            controller.nextSurah()
            assertEquals(last, controller.now.excerpt?.excerpt, "there is none after it")
            controller.seek(last.marks.size)
            runCurrent()
            player.end()
            runCurrent()
            assertFalse(controller.now.playing)
            assertEquals(ExcerptPlace(last), controller.now.excerpt)
            controller.previousSurah()
            assertEquals(before, controller.now.excerpt?.excerpt)
        }

    @Test
    fun theTimerStopsAfterTheAyahOrTheExcerpt() =
        runTest {
            val controller = controller()
            controller.playExcerpt(repeated)
            controller.setTimer(SleepTimer.MINUTES_15)
            runCurrent()
            clock += 16.minutes
            player.end()
            runCurrent()
            assertFalse(controller.now.playing)
            assertEquals(2, controller.now.place)
            assertEquals(SleepTimer.OFF, controller.now.timer)

            controller.play()
            controller.setTimer(SleepTimer.END_SURAH)
            controller.seek(repeated.marks.size)
            runCurrent()
            player.end()
            runCurrent()
            assertFalse(controller.now.playing)
            assertEquals(ExcerptPlace(repeated), controller.now.excerpt)
        }

    @Test
    fun aShuffleWaitsBehindAnExcerpt() =
        runTest {
            val controller = controller()
            controller.setShuffle(ListeningShuffle.SURAH)
            runCurrent()
            val drawn = controller.now.key
            controller.playExcerpt(Excerpts.all.first())
            controller.nextSurah()
            runCurrent()
            assertEquals(Excerpts.all[1], controller.now.excerpt?.excerpt)
            controller.selectReciter(Reciters.require("husary"))
            runCurrent()
            assertEquals(drawn, controller.now.key)
            assertEquals(ListeningShuffle.SURAH, controller.now.shuffle)
        }

    @Test
    fun aLinkOpenedDuringAnExcerptStillWaitsBesideTheReadersPlace() =
        runTest {
            val controller = atOwnPlace()
            controller.playExcerpt(repeated)
            runCurrent()
            controller.cue(AyahKey(18, 10))
            assertNull(controller.now.excerpt)
            assertEquals(AyahKey(18, 10), controller.now.key)
            assertEquals(2, library.restore().surah)
        }

    @Test
    fun anExcerptHeardInsteadOfALinkGoesBackToWhatWasThereBeforeTheLink() =
        runTest {
            val saved = ListeningPreferences(surah = 2, positions = mapOf(2 to 255), shuffle = "SURAH")
            library.save(saved)
            val controller = controller()
            controller.cue(AyahKey(25, 10), talib)
            controller.playExcerpt(repeated)
            runCurrent()
            assertEquals(2, controller.now.ownSurah, "what another voice would go on with")
            controller.close()
            runCurrent()
            assertEquals(AyahKey(2, 255), controller.now.key)
            assertEquals(ListeningShuffle.SURAH, controller.now.shuffle)
            assertEquals(saved.shuffle, library.restore().shuffle)
        }

    @Test
    fun aVoiceWithoutTheSurahGoesOnAtItsNextOneAndSkipsWhatItLacks() =
        runTest {
            val controller = atOwnPlace()
            controller.selectReciter(talib)
            runCurrent()
            assertEquals("saleh-talib/25", player.path)
            assertEquals(AyahKey(25, 1), controller.now.key)
            controller.nextSurah()
            assertEquals(34, controller.now.key.surah)
            controller.previousSurah()
            controller.selectAyah(77)
            runCurrent()
            player.end()
            runCurrent()
            assertEquals("saleh-talib/34", player.path)
            controller.selectSurah(86)
            assertFalse(controller.hasNext)
            controller.selectAyah(17)
            runCurrent()
            player.end()
            runCurrent()
            assertFalse(controller.now.playing)
        }

    @Test
    fun anAyahAskedForIsHeardInAVoiceThatHasItAndTheMushafIsNotTurnedPastAGap() =
        runTest {
            library.save(ListeningPreferences(surah = 25, reciter = talib.id))
            val controller = controller()
            controller.playFrom(AyahKey(25, 77))
            runCurrent()
            player.end()
            runCurrent()
            assertFalse(controller.now.playing, "ash-Shu'ara is not in this voice")
            assertEquals(25, controller.now.key.surah)
            controller.playFrom(AyahKey(26, 5))
            runCurrent()
            assertEquals("husary/26:5", player.path)
        }

    @Test
    fun aRecitationThroughTheMushafIsStillOneAfterAnExcerpt() =
        runTest {
            library.save(ListeningPreferences(surah = 25, reciter = talib.id))
            val controller = controller()
            controller.playFrom(AyahKey(25, 76))
            controller.playExcerpt(repeated)
            runCurrent()
            controller.selectReciter(talib)
            controller.nextAyah()
            runCurrent()
            assertEquals("saleh-talib/25", player.path)
            player.end()
            runCurrent()
            assertFalse(controller.now.playing, "it stops at the gap as it would have")
        }

    @Test
    fun aSavedSurahTheVoiceLacksIsMadeOneItHas() =
        runTest {
            library.save(ListeningPreferences(surah = 2, positions = mapOf(2 to 5, 25 to 9), reciter = talib.id))
            val controller = controller()
            assertEquals(AyahKey(25, 9), controller.now.key)
            assertEquals(talib, controller.now.reciter)
        }

    @Test
    fun aStarGivenDuringAnExcerptIsSavedAndLeavesTheReadersPlace() =
        runTest {
            val controller = atOwnPlace()
            val saved = library.restore()
            controller.playExcerpt(repeated)
            controller.toggleFavorite(repeated)
            controller.toggleFavorite(talib)
            runCurrent()
            assertEquals(ListeningFavorites(setOf(talib.id), setOf(repeated.id)), library.favorites.value)
            assertEquals(library.favorites.value, controller.now.favorites)
            controller.toggleFavorite(talib)
            runCurrent()
            assertEquals(ListeningFavorites(excerpts = setOf(repeated.id)), controller.now.favorites)
            assertEquals(saved, library.restore())
        }

    @Test
    fun aStarThatCameFromTheAccountIsShownAndKept() =
        runTest {
            val controller = controller()
            library.favorites.value = ListeningFavorites(setOf("newer"), setOf(repeated.id))
            runCurrent()
            assertTrue(repeated in controller.now.favorites)
            controller.toggleFavorite(talib)
            runCurrent()
            assertEquals(ListeningFavorites(setOf("newer", talib.id), setOf(repeated.id)), library.favorites.value)
        }

    @Test
    fun aStarTakenOnAnotherDeviceDoesNotComeBackWhenTheReaderTakesItToo() =
        runTest {
            library.favorites.value = ListeningFavorites(setOf(talib.id))
            val controller = controller()
            assertTrue(talib in controller.now.favorites)
            // The sync wrote it, and the screen does not show it yet.
            library.favorites.value = ListeningFavorites()
            controller.toggleFavorite(talib)
            runCurrent()
            assertEquals(ListeningFavorites(), library.favorites.value)
        }

    @Test
    fun aSearchWithoutAMatchInATabLeadsToTheOneThatHasSome() {
        val starred = ListeningFavorites(reciters = setOf("shuraym"))
        val matches = { query: String -> VoiceMatches(searchReciters(query), searchExcerpts(query), starred) }
        assertEquals(VoiceKind.EXCERPTS, matches("منصور مريم").elsewhere(VoiceKind.RECITERS))
        assertEquals(VoiceKind.EXCERPTS, matches("منصور مريم").elsewhere(VoiceKind.FAVORITES))
        assertEquals(VoiceKind.RECITERS, matches("الحصري").elsewhere(VoiceKind.FAVORITES))
        assertNull(matches("الحصري").elsewhere(VoiceKind.RECITERS))
        assertNull(matches("لا أحد بهذا").elsewhere(VoiceKind.RECITERS))
    }

    @Test
    fun oneSearchFindsReciterAndSurah() {
        assertEquals(listOf("islam-sobhi"), searchReciters("اسلام صبحي").map { it.id })
        assertTrue(searchExcerpts("إسلام").isNotEmpty())
        assertTrue(searchExcerpts("سوره مريم").all { it.surah == 19 })
        assertNotNull(searchExcerpts("منصور مريم").singleOrNull())
        assertTrue(searchExcerpts("لا أحد بهذا").isEmpty())
    }
}
