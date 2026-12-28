package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.listening.ListeningRepeat
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
import com.haithamassoli.aywabayan.core.listening.RepeatScope
import com.haithamassoli.aywabayan.core.practice.RecitationAudio
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.listening.ListeningPreferences
import com.haithamassoli.aywabayan.data.listening.RecitationClip
import com.haithamassoli.aywabayan.data.listening.SurahProgress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class ListeningControllerTest {
    private val library = TestLibrary()
    private val player = TestPlayer()
    private val clock = TestTimeSource()

    /** A controller once it has taken up what was saved. */
    private fun TestScope.controller(speaker: TestPlayer = player) =
        ListeningController(library, backgroundScope, clock, { speaker }) { it }.also { runCurrent() }

    @Test
    fun switchingVoiceIgnoresOldCompletionAndResumesEachSurahIndependently() =
        runTest {
            val controller = controller()
            controller.selectSurah(2)
            controller.selectAyah(255)
            runCurrent()
            val stale = player.end
            controller.selectReciter(Reciters.require("alafasy"))
            runCurrent()
            stale()
            assertEquals("alafasy/2:255", player.path)
            controller.previousSurah()
            runCurrent()
            controller.selectAyah(7)
            runCurrent()
            player.end()
            runCurrent()
            assertEquals("alafasy/2:255", player.path)
            controller.pause()
            controller.play()
            assertEquals(1, player.resumes)
            controller.close()
            runCurrent()
            val restored = controller()
            assertFalse(restored.state.value.playing)
            assertEquals(AyahKey(2, 255), restored.state.value.key)
            assertEquals(Reciters.require("alafasy"), restored.state.value.reciter)
            restored.previousSurah()
            runCurrent()
            assertEquals("alafasy/1:1", player.path)
        }

    @Test
    fun aLinkWaitsAtItsAyahAndKeepsThePlaceTheReaderLeft() =
        runTest {
            val controller = controller()
            controller.selectSurah(2)
            controller.selectAyah(255)
            runCurrent()
            val heard = player.path
            controller.cue(AyahKey(2, 10), Reciters.require("alafasy"))
            runCurrent()
            assertFalse(controller.state.value.playing)
            assertEquals(AyahKey(2, 10), controller.state.value.key)
            assertEquals(heard, player.path)
            // Nothing of the link is saved until it is played.
            assertEquals(255, library.restore().positions[2])

            // Nor with a choice that has nothing to do with the link, or as the session ends.
            controller.setSpeed(125)
            controller.close()
            runCurrent()
            val left = library.restore()
            assertEquals(255, left.positions[2])
            assertEquals("husary", left.reciter)
            assertEquals(125, left.speed)

            controller.play()
            runCurrent()
            assertEquals("alafasy/2:10", player.path)
            assertEquals(10, library.restore().positions[2])
            assertEquals("alafasy", library.restore().reciter)
        }

    @Test
    fun aVoiceChosenWhileALinkWaitsIsKeptWithoutTheLinksAyah() =
        runTest {
            val controller = controller()
            controller.selectSurah(2)
            controller.selectAyah(255)
            runCurrent()
            controller.cue(AyahKey(18, 10))
            controller.selectReciter(Reciters.require("alafasy"))
            runCurrent()
            assertEquals(AyahKey(18, 10), controller.state.value.key)
            val saved = library.restore()
            assertEquals("alafasy", saved.reciter)
            assertEquals(2, saved.surah)
            assertEquals(mapOf(2 to 255), saved.positions)
        }

    @Test
    fun anImportReplacesWhatWasBeingHeard() =
        runTest {
            val controller = controller()
            controller.setSpeed(150)
            controller.selectSurah(2)
            runCurrent()
            val imported = ListeningPreferences(surah = 5, positions = mapOf(5 to 3), reciter = "alafasy")
            controller.replaceSaved {
                library.save(imported)
                // The end of the ayah, or the lock screen, reaches the player while the file is being applied.
                controller.play()
            }
            runCurrent()
            assertEquals(imported, library.restore())
            val state = controller.state.value
            assertFalse(state.active)
            assertEquals(AyahKey(5, 3), state.key)
            assertEquals(Reciters.require("alafasy"), state.reciter)
            // Not in the file, so not what it was before the import either.
            assertEquals(100, state.speed)
        }

    @Test
    fun anImportThatFailsLeavesThePlaceWhereItWas() =
        runTest {
            val controller = controller()
            controller.selectSurah(2)
            controller.selectAyah(255)
            runCurrent()
            assertFailsWith<IllegalStateException> { controller.replaceSaved { error("No space left") } }
            runCurrent()
            assertEquals(AyahKey(2, 255), controller.state.value.key)
            controller.play()
            runCurrent()
            assertEquals("husary/2:255", player.path)
            // And what is chosen from now on is saved again.
            controller.selectAyah(256)
            runCurrent()
            assertEquals(256, library.restore().positions[2])
        }

    @Test
    fun anImportGivenUpBeforeItBeganStillSavesWhatIsChosenNext() =
        runTest {
            val controller = controller()
            controller.selectSurah(2)
            runCurrent()
            val written = CompletableDeferred<Unit>()
            library.beforeSave = { written.await() }
            controller.selectAyah(255)
            // The screen that asked is left while the last ayah is still being written.
            val import = launch { controller.replaceSaved { error("Given up before") } }
            runCurrent()
            import.cancel()
            runCurrent()
            written.complete(Unit)
            runCurrent()
            assertEquals(AyahKey(2, 255), controller.state.value.key)
            controller.setSpeed(150)
            runCurrent()
            assertEquals(150, library.restore().speed)
            assertEquals(255, library.restore().positions[2])
        }

    @Test
    fun nothingSoundsUnderTheNameOfAnImportedSurah() =
        runTest {
            val controller = controller()
            controller.selectSurah(2)
            runCurrent()
            val read = CompletableDeferred<Unit>()
            val import =
                launch {
                    controller.replaceSaved {
                        library.save(ListeningPreferences(surah = 5, positions = mapOf(5 to 3)))
                        library.beforeRestore = { read.await() }
                    }
                }
            runCurrent()
            // A widget starts the old surah while the file's choices are being read.
            controller.play()
            runCurrent()
            read.complete(Unit)
            runCurrent()
            assertTrue(import.isCompleted)
            val state = controller.state.value
            assertEquals(AyahKey(5, 3), state.key)
            assertFalse(state.playing)
            assertFalse(state.active)
        }

    @Test
    fun aCarStartsASurahInAnotherVoiceAsOneStep() =
        runTest {
            val controller = controller()
            controller.selectSurah(2)
            controller.selectAyah(255)
            runCurrent()
            controller.selectSurah(18)
            runCurrent()
            val started = player.speeds.size
            controller.choose(Reciters.require("alafasy"), 2)
            runCurrent()
            // Straight to where al-Baqarah was left, without al-Kahf in the new voice first.
            assertEquals("alafasy/2:255", player.path)
            assertEquals(started + 1, player.speeds.size)
            // The pair being heard goes on rather than starting the ayah again.
            controller.choose(Reciters.require("alafasy"), 2)
            runCurrent()
            assertEquals(started + 1, player.speeds.size)
            controller.pause()
            controller.choose(Reciters.require("alafasy"), 2)
            assertEquals(1, player.resumes)
            assertTrue(controller.state.value.playing)
        }

    @Test
    fun theMushafRecitesFromTheAyahOnIntoTheStartOfTheNextSurah() =
        runTest {
            val controller = controller()
            controller.close()
            assertFalse(controller.state.value.active)
            controller.selectSurah(2)
            controller.selectAyah(255)
            runCurrent()
            controller.playFrom(AyahKey(1, 6))
            runCurrent()
            assertEquals("husary/1:6", player.path)
            repeat(2) {
                player.end()
                runCurrent()
            }
            assertEquals("husary/2:1", player.path)
            controller.pause()
            assertTrue(controller.state.value.active)
            // A skip on the lock screen stays in the printed order too, and the end of the session ends that.
            controller.previousSurah()
            controller.nextSurah()
            runCurrent()
            assertEquals("husary/2:1", player.path)
            controller.selectAyah(255)
            controller.close()
            assertFalse(controller.state.value.active)
            controller.previousSurah()
            controller.nextSurah()
            runCurrent()
            assertEquals("husary/2:255", player.path)
        }

    @Test
    fun theMushafDropsATimerLeftBehindInTheListeningMode() =
        runTest {
            val controller = controller()
            controller.setTimer(SleepTimer.entries.first { it.minutes > 0 })
            controller.playFrom(AyahKey(2, 1))
            runCurrent()
            assertEquals(SleepTimer.OFF, controller.state.value.timer)
            assertEquals(null, controller.remainingMinutes())
        }

    @Test
    fun allTimedPresetsWaitForThePlayingVerse() =
        runTest {
            val controller = controller()
            for (timer in SleepTimer.entries.filter { it.minutes > 0 }) {
                controller.selectSurah(2)
                controller.setTimer(timer)
                runCurrent()
                clock += (timer.minutes - 1).minutes
                assertEquals(1, controller.remainingMinutes())
                player.end()
                runCurrent()
                val verse = controller.state.value.key.ayah
                clock += 2.minutes
                assertEquals(0, controller.remainingMinutes())
                assertTrue(controller.state.value.playing)
                player.end()
                runCurrent()
                assertFalse(controller.state.value.playing)
                assertEquals(verse + 1, controller.state.value.key.ayah)
                assertEquals(SleepTimer.OFF, controller.state.value.timer)
            }
        }

    @Test
    fun theSpeedHoldsAcrossAyahsAndComesBackWithTheApp() =
        runTest {
            val controller = controller()
            controller.selectSurah(1)
            runCurrent()
            val path = player.path
            // Between the presets of old: a speed of the reader's own, heard while the slider is dragged...
            controller.setSpeed(135, keep = false)
            runCurrent()
            assertEquals(1.35f, player.speed)
            val dragging = controller(TestPlayer())
            assertEquals(NORMAL_SPEED, dragging.state.value.speed)
            // ...and kept where the drag ends, though the speed did not change then.
            controller.setSpeed(135)
            runCurrent()
            assertEquals(135, library.restore().speed)
            assertEquals(1.35f, player.speed)
            assertEquals(path, player.path)
            assertTrue(controller.state.value.playing)
            player.speed = 1f
            player.end()
            runCurrent()
            assertEquals("husary/1:2", player.path)
            assertEquals(listOf(1f, 1.35f), player.speeds)

            val next = TestPlayer()
            val restored = controller(next)
            assertEquals(135, restored.state.value.speed)
            restored.play()
            runCurrent()
            assertEquals(listOf(1.35f), next.speeds)
        }

    @Test
    fun aSpeedOffTheStepsOrOutOfRangeFallsBackToTheRecordedPace() =
        runTest {
            for (saved in listOf(0, 137, 305)) {
                library.save(ListeningPreferences(speed = saved))
                val controller = controller()
                assertEquals(NORMAL_SPEED, controller.state.value.speed, "saved $saved")
            }
            library.save(ListeningPreferences(speed = MAX_SPEED))
            val fastest = controller()
            assertEquals(MAX_SPEED, fastest.state.value.speed)
        }

    @Test
    fun surahTimerResetsAtTheLastAyah() =
        runTest {
            val controller = controller()
            controller.selectAyah(7)
            controller.setTimer(SleepTimer.END_SURAH)
            controller.play()
            runCurrent()
            player.end()
            runCurrent()
            assertFalse(controller.state.value.playing)
            assertEquals(AyahKey(1, 1), controller.state.value.key)
        }

    @Test
    fun choosingTheRunningTimerAgainStartsItsTimeOver() =
        runTest {
            val controller = controller()
            controller.setTimer(SleepTimer.MINUTES_15)
            clock += 10.minutes
            assertEquals(5, controller.remainingMinutes())
            controller.setTimer(SleepTimer.MINUTES_15)
            assertEquals(15, controller.remainingMinutes())
        }

    @Test
    fun theSurahListLeavesTheSurahBeingRecitedAsItIs() =
        runTest {
            val controller = controller()
            controller.selectSurah(2)
            controller.selectAyah(5)
            runCurrent()
            val clips = player.speeds.size
            controller.chooseSurah(2)
            runCurrent()
            assertEquals(clips, player.speeds.size)
            assertEquals(AyahKey(2, 5), controller.state.value.key)
            assertTrue(controller.state.value.playing)
            // Paused, the same row plays it again from where it stopped.
            controller.pause()
            controller.chooseSurah(2)
            runCurrent()
            assertEquals(clips + 1, player.speeds.size)
            assertEquals("husary/2:5", player.path)
            assertTrue(controller.state.value.playing)
            controller.chooseSurah(3)
            runCurrent()
            assertEquals("husary/3:1", player.path)
        }

    @Test
    fun theSurahListKnowsWhereEachSurahWasLeftUntilItIsHeardToTheEnd() =
        runTest {
            val controller = controller()
            controller.selectSurah(2)
            controller.selectAyah(255)
            controller.selectSurah(1)
            controller.selectAyah(7)
            runCurrent()
            assertEquals(255, controller.rememberedAyahs()[2])
            assertEquals(7, controller.rememberedAyahs()[1])
            player.end()
            runCurrent()
            assertEquals(null, controller.rememberedAyahs()[1])
            assertEquals(255, controller.rememberedAyahs()[2])
        }

    @Test
    fun aSurahFileRunsOnFromAyahToAyahWithoutStartingAgain() =
        runTest {
            val controller = controller()
            controller.selectReciter(Reciters.require(SURAH_RECITER))
            controller.selectSurah(1)
            runCurrent()
            assertEquals("$SURAH_RECITER/1", player.path)
            assertEquals(1, player.speeds.size)
            repeat(5) {
                player.end()
                runCurrent()
            }
            // One file from the start, and the highlight moved with the voice.
            assertEquals(1, player.speeds.size)
            assertEquals(5, player.continued)
            assertEquals(AyahKey(1, 6), controller.state.value.key)
            assertEquals(RecitationClip("$SURAH_RECITER/1", 6_000L, 7_000L), player.stretch)
            // Another surah is another file.
            controller.nextSurah()
            runCurrent()
            assertEquals("$SURAH_RECITER/2", player.path)
            assertEquals(2, player.speeds.size)
        }

    @Test
    fun anAyahWithoutATimeOfItsOwnIsHeardWithTheOneBefore() =
        runTest {
            library.missing += AyahKey(1, 3)
            val controller = controller()
            controller.selectReciter(Reciters.require(SURAH_RECITER))
            controller.selectSurah(1)
            runCurrent()
            player.end()
            runCurrent()
            assertEquals(AyahKey(1, 2), controller.state.value.key)
            // Ayah 2's stretch held ayah 3: the voice goes on with ayah 4, not back to the start of ayah 2.
            player.end()
            runCurrent()
            assertEquals(AyahKey(1, 4), controller.state.value.key)
            assertEquals(RecitationClip("$SURAH_RECITER/1", 4_000L, 5_000L), player.stretch)
            // Without loading the file again.
            assertEquals(2, player.continued)
        }

    @Test
    fun aLongRunOfAyahsInOneStretchIsHeardOnce() =
        runTest {
            // As when a timing misses ayahs next to some that Warsh joins.
            library.missing += (2..6).map { AyahKey(1, it) }
            val controller = controller()
            controller.selectReciter(Reciters.require(SURAH_RECITER))
            controller.selectSurah(1)
            runCurrent()
            player.end()
            runCurrent()
            assertEquals(AyahKey(1, 7), controller.state.value.key)
            assertEquals(1, player.continued)
        }

    @Test
    fun aStoppingTimerDoesNotCarryTheVoiceIntoTheNextAyah() =
        runTest {
            val controller = controller()
            controller.selectReciter(Reciters.require(SURAH_RECITER))
            controller.selectSurah(1)
            controller.selectAyah(6)
            runCurrent()
            controller.setTimer(SleepTimer.END_SURAH)
            player.end()
            runCurrent()
            assertEquals(1, player.continued)
            player.end()
            runCurrent()
            assertFalse(controller.state.value.playing)
            assertEquals(1, player.continued)
        }

    private fun repeatOf(
        scope: RepeatScope,
        from: AyahKey,
        to: AyahKey = from,
        times: Int = 2,
    ) = ListeningRepeat(scope, from, to, times)

    @Test
    fun aRepeatedPassageGoesBackInTheSameFileAndThenStops() =
        runTest {
            // Ayah 3 shares the stretch of ayah 2: at the end of the passage the voice still goes back.
            library.missing += AyahKey(1, 3)
            val controller = controller()
            controller.selectReciter(Reciters.require(SURAH_RECITER))
            controller.selectSurah(1)
            controller.selectAyah(2)
            runCurrent()
            val starts = player.speeds.size
            val passage = repeatOf(RepeatScope.PASSAGE, AyahKey(1, 2), AyahKey(1, 3))
            controller.setRepeat(passage)
            runCurrent()
            player.end()
            runCurrent()
            assertEquals(AyahKey(1, 2), controller.state.value.key)
            assertEquals(
                2,
                controller.state.value.repeat
                    ?.round,
            )
            assertTrue(controller.state.value.heard)
            // Going back loads nothing again.
            assertEquals(1, player.returns)
            assertEquals(starts, player.speeds.size)
            player.end()
            runCurrent()
            val done = controller.state.value
            assertFalse(done.playing)
            assertEquals(AyahKey(1, 2), done.key)
            assertEquals(null, done.repeat)
            assertEquals(passage.copy(round = 2), done.repeated)
        }

    @Test
    fun aRepeatedSurahIsNotFollowedByTheNextOneAndATimerStillEndsIt() =
        runTest {
            val controller = controller()
            controller.playFrom(AyahKey(112, 4))
            controller.setRepeat(
                repeatOf(RepeatScope.SURAH, AyahKey(112, 1), AyahKey(112, 4), ListeningRepeat.ENDLESS),
            )
            runCurrent()
            player.end()
            runCurrent()
            assertEquals("husary/112:1", player.path)
            assertTrue(controller.state.value.playing)
            controller.selectAyah(4)
            controller.setTimer(SleepTimer.END_SURAH)
            runCurrent()
            player.end()
            runCurrent()
            val stopped = controller.state.value
            assertFalse(stopped.playing)
            // The repeat waits with the voice; only a complete one is told.
            assertEquals(3, stopped.repeat?.round)
            assertEquals(null, stopped.repeated)
        }

    @Test
    fun aRepeatEndsWhereTheReaderLeavesIt() =
        runTest {
            val controller = controller()
            controller.playFrom(AyahKey(18, 54))
            controller.setRepeat(repeatOf(RepeatScope.AYAH, AyahKey(18, 54), times = 3))
            controller.nextAyah()
            runCurrent()
            assertEquals(
                AyahKey(18, 55),
                controller.state.value.repeat
                    ?.from,
            )
            // Asked for from outside, the voice goes to the passage.
            controller.setRepeat(repeatOf(RepeatScope.PASSAGE, AyahKey(18, 60), AyahKey(18, 62)))
            runCurrent()
            assertEquals("husary/18:60", player.path)
            assertEquals(60..62, controller.state.value.reach)
            controller.nextSurah()
            runCurrent()
            assertEquals(null, controller.state.value.repeat)
        }

    @Test
    fun aShuffleDrawsAtOnceAndAfterEachSurahAndGoesBackToWhatWasHeard() =
        runTest {
            val controller = controller()
            controller.selectSurah(1)
            controller.selectAyah(7)
            controller.setShuffle(ListeningShuffle.ALL)
            runCurrent()
            val drawn = controller.state.value
            assertTrue(drawn.playing)
            assertNotEquals(1, drawn.key.surah)
            assertNotEquals("husary", drawn.reciter.id)
            controller.selectAyah(drawn.key.surahInfo.ayahCount)
            runCurrent()
            val fetched = library.fetched.toList()
            player.end()
            runCurrent()
            val next = controller.state.value
            assertTrue(next.playing)
            // The draw fetched ahead is the one heard, not a second one.
            assertTrue(player.path in fetched)
            assertNotEquals(drawn.key.surah, next.key.surah)
            assertNotEquals(drawn.reciter, next.reciter)
            assertTrue(player.path.startsWith("${next.reciter.id}/${next.key.surah}"))
            controller.previousSurah()
            assertEquals(drawn.reciter, controller.state.value.reciter)
            assertEquals(AyahKey(drawn.key.surah, 1), controller.state.value.key)
            controller.previousSurah()
            assertEquals("husary", controller.state.value.reciter.id)
            assertEquals(AyahKey(1, 7), controller.state.value.key)
            // A voice the reader chose is not undone: previous starts the surah over in it.
            controller.nextSurah()
            val chosen = Reciters.all.first { it != controller.state.value.reciter && it.id != "husary" }
            controller.selectReciter(chosen)
            val surah = controller.state.value.key.surah
            controller.previousSurah()
            assertEquals(chosen, controller.state.value.reciter)
            assertEquals(AyahKey(surah, 1), controller.state.value.key)
        }

    @Test
    fun anotherVoiceKeepsTheAyahAtOnceAndStartsTheSurahOverAtItsEnd() =
        runTest {
            val controller = controller()
            controller.selectSurah(114)
            controller.selectAyah(6)
            controller.setShuffle(ListeningShuffle.RECITER)
            runCurrent()
            val drawn = controller.state.value
            assertEquals(AyahKey(114, 6), drawn.key)
            assertNotEquals("husary", drawn.reciter.id)
            player.end()
            runCurrent()
            assertEquals(AyahKey(114, 1), controller.state.value.key)
            assertNotEquals(drawn.reciter, controller.state.value.reciter)
            assertTrue(controller.state.value.playing)
            // The timer for the end of the surah comes before a draw.
            controller.selectAyah(6)
            runCurrent()
            val last = controller.state.value.reciter
            controller.setTimer(SleepTimer.END_SURAH)
            player.end()
            runCurrent()
            assertFalse(controller.state.value.playing)
            assertEquals(last, controller.state.value.reciter)
        }

    @Test
    fun aShuffleComesBackWithTheAppAndEndsWithTheOrderOrTheMushaf() =
        runTest {
            val controller = controller()
            controller.setShuffle(ListeningShuffle.SURAH)
            runCurrent()
            val restored = controller()
            assertEquals(ListeningShuffle.SURAH, restored.state.value.shuffle)
            restored.playFrom(AyahKey(1, 7))
            runCurrent()
            assertEquals(ListeningShuffle.OFF, restored.state.value.shuffle)
            player.end()
            runCurrent()
            assertEquals(AyahKey(2, 1), restored.state.value.key)
            // Back in order without a break, though the draw was already fetched.
            restored.setShuffle(ListeningShuffle.ALL)
            restored.selectSurah(1)
            restored.selectAyah(7)
            runCurrent()
            val clips = player.speeds.size
            restored.setShuffle(ListeningShuffle.OFF)
            runCurrent()
            assertEquals(clips, player.speeds.size)
            val voice = restored.state.value.reciter
            player.end()
            runCurrent()
            assertEquals(2, restored.state.value.key.surah)
            assertEquals(voice, restored.state.value.reciter)
        }

    @Test
    fun aFailureSaysWhatStoppedTheVoiceUntilTheNextAttempt() =
        runTest {
            val controller = controller()
            library.unreachable = true
            controller.play()
            runCurrent()
            assertEquals(PlaybackFailure.CONNECTION, controller.state.value.failure)
            library.unreachable = false
            controller.play()
            runCurrent()
            assertEquals(null, controller.state.value.failure)
            assertTrue(controller.state.value.playing)
            player.error(null)
            assertEquals(PlaybackFailure.PLAYBACK, controller.state.value.failure)
            library.host = "https://host/"
            controller.play()
            runCurrent()
            player.error(null)
            assertEquals(PlaybackFailure.CONNECTION, controller.state.value.failure)
            controller.play()
            runCurrent()
            player.error(PlaybackFailure.BUSY)
            assertEquals(PlaybackFailure.BUSY, controller.state.value.failure)
        }

    @Test
    fun loadingCutShortInTheBackgroundIsAFailureNotAPause() =
        runTest {
            val controller = controller()
            controller.selectSurah(2)
            controller.giveUpLoading()
            runCurrent()
            assertEquals(PlaybackFailure.CONNECTION, controller.state.value.failure)
            assertFalse(controller.state.value.playing)
            assertEquals("", player.path)
            controller.play()
            runCurrent()
            assertEquals(AyahKey(2, 1), controller.state.value.key)
            assertTrue(controller.state.value.heard)
        }
}

/** A reciter with one file per surah: its tests use the fake timings of [TestLibrary]. */
internal val SURAH_RECITER = Reciters.all.first { it.audio is RecitationAudio.PerSurah }.id

/**
 * An ayah of a per-ayah reciter is the file «reciter/surah:ayah». One of a per-surah reciter is the second
 * [AyahKey.ayah] of the file «reciter/surah», and an ayah in [missing] shares the stretch of the one before it.
 */
internal class TestLibrary : ListeningLibrary {
    private var saved = ListeningPreferences()
    val missing = mutableSetOf<AyahKey>()

    /** The source of each clip asked for, those fetched ahead included. */
    val fetched = mutableListOf<String>()

    /** Before each source: an address makes it a stream. */
    var host = ""
    var unreachable = false

    /** Holds a read or a write of the choices, as a slow disk does. */
    var beforeRestore: suspend () -> Unit = {}
    var beforeSave: suspend () -> Unit = {}

    override suspend fun restore(): ListeningPreferences {
        beforeRestore()
        return saved
    }

    override suspend fun save(preferences: ListeningPreferences) {
        beforeSave()
        saved = preferences
    }

    override val favorites = MutableStateFlow(ListeningFavorites())

    override suspend fun updateFavorites(change: (ListeningFavorites) -> ListeningFavorites) = favorites.update(change)

    override suspend fun downloaded(reciter: String) = emptyMap<Int, Int>()

    override suspend fun reciterFolders() = emptySet<String>()

    override suspend fun bytes(reciter: String) = 0L

    override suspend fun remove(reciter: String) = Unit

    override suspend fun remove(
        reciter: String,
        surah: Int,
    ) = Unit

    override suspend fun download(
        reciter: String,
        surah: Int,
        progress: suspend (SurahProgress) -> Unit,
    ) = Unit

    override suspend fun clip(
        reciter: String,
        key: AyahKey,
    ): RecitationClip {
        if (unreachable) error("No connection")
        return stream(reciter, key).let { it.copy(source = host + it.source) }.also { fetched += it.source }
    }

    override suspend fun stream(
        reciter: String,
        key: AyahKey,
    ): RecitationClip =
        when {
            Reciters.require(reciter).audio is RecitationAudio.PerAyah -> {
                RecitationClip("$reciter/$key")
            }

            key in missing -> {
                stream(reciter, AyahKey(key.surah, key.ayah - 1))
            }

            else -> {
                val next = generateSequence(key.ayah + 1) { it + 1 }.first { AyahKey.of(key.surah, it) !in missing }
                RecitationClip("$reciter/${key.surah}", key.ayah * SECOND, next * SECOND)
            }
        }

    private companion object {
        const val SECOND = 1_000L
    }
}

internal class TestPlayer : PlatformPlayer {
    var path = ""
    var end: () -> Unit = {}
    var error: (PlaybackFailure?) -> Unit = {}
    var resumes = 0
    var continued = 0
    var returns = 0
    private var started: () -> Unit = {}
    var stretch: RecitationClip? = null
    override var speed = 1f

    /** What each clip started at. */
    val speeds = mutableListOf<Float>()

    override fun prepare(
        title: String,
        artist: String,
        surah: Int,
    ) = Unit

    override fun play(
        clip: RecitationClip,
        onStarted: () -> Unit,
        onEnded: () -> Unit,
        onError: (PlaybackFailure?) -> Unit,
    ) {
        path = clip.source
        stretch = clip
        speeds += speed
        end = onEnded
        error = onError
        started = onStarted
        onStarted()
    }

    override fun continueTo(
        clip: RecitationClip,
        title: String,
        onEnded: () -> Unit,
    ): Boolean {
        val previous = stretch
        if (previous == null || !clip.follows(previous)) return false
        stretch = clip
        end = onEnded
        continued++
        return true
    }

    override fun goBackTo(
        clip: RecitationClip,
        title: String,
        onEnded: () -> Unit,
    ): Boolean {
        if (clip.source != stretch?.source) return false
        stretch = clip
        end = onEnded
        returns++
        started()
        return true
    }

    override fun pause() = Unit

    override fun resume() {
        resumes++
    }

    override fun stop() = Unit
}
