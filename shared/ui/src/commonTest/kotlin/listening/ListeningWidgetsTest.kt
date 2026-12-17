package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.ui.graphics.ImageBitmap
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.listening.ListeningPreferences
import com.haithamassoli.aywabayan.ui.pack.FakeImageBitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ListeningWidgetsTest {
    private val library = TestLibrary()
    private val player = TestPlayer()
    private val sink = TestSink()

    private fun TestScope.controller() = ListeningController(library, this, createPlayer = { player }) { it }

    @Test
    fun aWidgetShowsNothingUntilTheControllerRestoredWhereTheReaderLeftOff() =
        runTest {
            val controller = controller()
            assertNull(controller.state.value.snapshot())
            runCurrent()
            val snapshot = controller.state.value.snapshot()!!
            assertEquals(1, snapshot.surah)
            assertEquals(1, snapshot.ayah)
            assertEquals(7, snapshot.ayahCount)
            assertEquals(AyahKey.of(1, 1)!!.surahInfo.nameArabic, snapshot.surahName)
            assertFalse(snapshot.playing)
        }

    @Test
    fun theProgressRunsFromTheFirstAyahToTheLastAndTheStepsStopAtTheEnds() {
        val first = RecitationSnapshot(1, 1, 7, "", "", playing = false, failed = false)
        assertEquals(0f, first.progress)
        assertEquals(1f, first.copy(ayah = 7).progress)
        assertEquals(0.5f, first.copy(ayah = 4).progress)
        assertFalse(first.hasPrevious)
        assertTrue(first.hasNext)
        val last = first.copy(surah = TOTAL_SURAHS)
        assertTrue(last.hasPrevious)
        assertFalse(last.hasNext)
    }

    @Test
    fun aCommandWaitsForTheRestoredPositionInsteadOfStartingAlFatihah() =
        runTest {
            library.save(ListeningPreferences(surah = 2, positions = mapOf(2 to 255)))
            val slow = SlowLibrary(library)
            val controller = ListeningController(slow, this, createPlayer = { player }) { it }
            launch { controller.performWhenReady(RecitationCommand.PLAY) }
            runCurrent()
            assertEquals("", player.path)
            slow.restored.complete(Unit)
            runCurrent()
            assertEquals("husary/2:255", player.path)
            assertTrue(controller.state.value.playing)
        }

    @Test
    fun aPauseFromAWidgetLeftBehindStartsNothing() =
        runTest {
            val controller = controller()
            launch { controller.performWhenReady(RecitationCommand.PAUSE) }
            runCurrent()
            assertEquals("", player.path)
            assertFalse(controller.state.value.playing)
        }

    @Test
    fun theStepsMoveBetweenSurahs() =
        runTest {
            val controller = controller()
            runCurrent()
            controller.perform(RecitationCommand.NEXT)
            runCurrent()
            assertEquals(2, controller.state.value.key.surah)
            controller.perform(RecitationCommand.PREVIOUS)
            runCurrent()
            assertEquals(1, controller.state.value.key.surah)
        }

    @Test
    fun aLateCoverOfASurahLeftMeanwhileIsDropped() =
        runTest {
            val controller = controller()
            val covers = mutableMapOf<Int, CompletableDeferred<ImageBitmap>>()
            ListeningWidgets(
                controller,
                sink,
                { covers.getOrPut(it) { CompletableDeferred() }.await() },
                backgroundScope,
            )
            runCurrent()
            assertEquals(listOf(1), sink.shown.map { it.surah }.distinct())
            controller.selectSurah(2)
            runCurrent()
            covers.getValue(1).complete(FakeImageBitmap("1"))
            runCurrent()
            assertTrue(sink.covers.isEmpty())
            covers.getValue(2).complete(FakeImageBitmap("2"))
            runCurrent()
            assertEquals(listOf(2), sink.covers)
            assertEquals(2, sink.shown.last().surah)
        }

    @Test
    fun aCoverThatFailedIsDrawnAgainWhenTheSurahComesBack() =
        runTest {
            val controller = controller()
            var fail = true
            ListeningWidgets(
                controller,
                sink,
                { surah -> if (fail) error("No pack") else FakeImageBitmap("$surah") },
                backgroundScope,
            )
            runCurrent()
            assertTrue(sink.covers.isEmpty())
            fail = false
            controller.selectSurah(2)
            controller.selectSurah(1)
            runCurrent()
            assertEquals(listOf(1), sink.covers.takeLast(1))
        }
}

private class TestSink : WidgetSink {
    val shown = mutableListOf<RecitationSnapshot>()
    val covers = mutableListOf<Int>()

    override fun show(snapshot: RecitationSnapshot) {
        shown += snapshot
    }

    override fun showArtwork(
        surah: Int,
        image: ImageBitmap,
    ) {
        covers += surah
    }
}

/** A library whose saved position arrives only when the test says so, as a slow disk would deliver it. */
private class SlowLibrary(
    private val library: TestLibrary,
) : ListeningLibrary by library {
    val restored = CompletableDeferred<Unit>()

    override suspend fun restore(): ListeningPreferences {
        restored.await()
        return library.restore()
    }
}
