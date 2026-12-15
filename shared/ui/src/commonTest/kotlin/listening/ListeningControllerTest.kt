package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.reciterIds
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.listening.ListeningPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class ListeningControllerTest {
    private val library = TestLibrary()
    private val player = TestPlayer()
    private val clock = TestTimeSource()

    @Test
    fun switchingVoiceIgnoresOldCompletionAndResumesEachSurahIndependently() =
        runTest {
            assertEquals(reciterIds(), Reciter.entries.map { it.id })
            val controller = ListeningController(library, this, clock, { player }) { it }
            runCurrent()
            controller.selectSurah(2)
            controller.selectAyah(255)
            runCurrent()
            val stale = player.end
            controller.selectReciter(Reciter.ALAFASY)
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
            val restored = ListeningController(library, this, clock, { player }) { it }
            runCurrent()
            assertFalse(restored.state.value.playing)
            assertEquals(AyahKey(2, 255), restored.state.value.key)
            assertEquals(Reciter.ALAFASY, restored.state.value.reciter)
            restored.previousSurah()
            runCurrent()
            assertEquals("alafasy/1:1", player.path)
        }

    @Test
    fun theMushafRecitesFromTheAyahOnIntoTheStartOfTheNextSurah() =
        runTest {
            val controller = ListeningController(library, this, clock, { player }) { it }
            runCurrent()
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
            val controller = ListeningController(library, this, clock, { player }) { it }
            runCurrent()
            controller.setTimer(SleepTimer.entries.first { it.minutes > 0 })
            controller.playFrom(AyahKey(2, 1))
            runCurrent()
            assertEquals(SleepTimer.OFF, controller.state.value.timer)
            assertEquals(null, controller.remainingMinutes())
        }

    @Test
    fun allTimedPresetsWaitForThePlayingVerse() =
        runTest {
            val controller = ListeningController(library, this, clock, { player }) { it }
            runCurrent()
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
            val controller = ListeningController(library, this, clock, { player }) { it }
            runCurrent()
            controller.selectSurah(1)
            runCurrent()
            val path = player.path
            controller.setSpeed(150)
            runCurrent()
            assertEquals(1.5f, player.speed)
            assertEquals(path, player.path)
            assertTrue(controller.state.value.playing)
            player.speed = 1f
            player.end()
            runCurrent()
            assertEquals("husary/1:2", player.path)
            assertEquals(listOf(1f, 1.5f), player.speeds)

            val next = TestPlayer()
            val restored = ListeningController(library, this, clock, { next }) { it }
            runCurrent()
            assertEquals(150, restored.state.value.speed)
            restored.play()
            runCurrent()
            assertEquals(listOf(1.5f), next.speeds)
        }

    @Test
    fun anUnknownSavedSpeedFallsBackToTheRecordedPace() =
        runTest {
            library.save(ListeningPreferences(speed = 0))
            val controller = ListeningController(library, this, clock, { player }) { it }
            runCurrent()
            assertEquals(NORMAL_SPEED, controller.state.value.speed)
        }

    @Test
    fun surahTimerResetsAtTheLastAyah() =
        runTest {
            val controller = ListeningController(library, this, clock, { player }) { it }
            runCurrent()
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
            val controller = ListeningController(library, this, clock, { player }) { it }
            runCurrent()
            controller.setTimer(SleepTimer.MINUTES_15)
            clock += 10.minutes
            assertEquals(5, controller.remainingMinutes())
            controller.setTimer(SleepTimer.MINUTES_15)
            assertEquals(15, controller.remainingMinutes())
        }

    @Test
    fun theSurahListLeavesTheSurahBeingRecitedAsItIs() =
        runTest {
            val controller = ListeningController(library, this, clock, { player }) { it }
            runCurrent()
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
            val controller = ListeningController(library, this, clock, { player }) { it }
            runCurrent()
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
}

internal class TestLibrary : ListeningLibrary {
    private var saved = ListeningPreferences()

    override suspend fun restore() = saved

    override suspend fun save(preferences: ListeningPreferences) {
        saved = preferences
    }

    override suspend fun downloaded(reciter: String) = 0

    override suspend fun remove(reciter: String) = Unit

    override suspend fun download(
        reciter: String,
        progress: suspend (Int) -> Unit,
    ) = Unit

    override suspend fun clip(
        reciter: String,
        key: AyahKey,
    ) = "$reciter/$key"
}

internal class TestPlayer : PlatformPlayer {
    var path = ""
    var end: () -> Unit = {}
    var resumes = 0
    override var speed = 1f

    /** What each clip started at. */
    val speeds = mutableListOf<Float>()

    override fun prepare(
        title: String,
        artist: String,
    ) = Unit

    override fun play(
        path: String,
        onStarted: () -> Unit,
        onEnded: () -> Unit,
        onError: () -> Unit,
    ) {
        this.path = path
        speeds += speed
        end = onEnded
        onStarted()
    }

    override fun pause() = Unit

    override fun resume() {
        resumes++
    }

    override fun stop() = Unit
}
