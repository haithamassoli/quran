package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.listening.Excerpts
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.listening.ListeningPreferences
import com.haithamassoli.aywabayan.ui.pack.FakeImageBitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.CoroutineContext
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

    private fun TestScope.controller() = ListeningController(library, backgroundScope, createPlayer = { player }) { it }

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
        val first = ListeningState(ready = true)
        val shown = { state: ListeningState -> state.snapshot()!! }
        assertEquals(0f, shown(first).progress)
        assertEquals(1f, shown(first.copy(key = AyahKey(1, 7))).progress)
        assertEquals(0.5f, shown(first.copy(key = AyahKey(1, 4))).progress)
        assertFalse(shown(first).hasPrevious)
        assertTrue(shown(first).hasNext)
        val last = first.copy(key = AyahKey(TOTAL_SURAHS, 1))
        assertTrue(shown(last).hasPrevious)
        assertFalse(shown(last).hasNext)
        assertTrue(shown(first.copy(shuffle = ListeningShuffle.SURAH)).hasPrevious)
        assertTrue(shown(last.copy(shuffle = ListeningShuffle.SURAH)).hasNext)
        // The last surah of a voice with some of them is where its recitation ends.
        assertFalse(shown(first.copy(key = AyahKey(86, 1), reciter = Reciters.require("saleh-talib"))).hasNext)
    }

    @Test
    fun anExcerptShowsItsOwnReciterAndItsOwnProgress() {
        val excerpt = Excerpts.all.last()
        val place = ExcerptPlace(excerpt, excerpt.marks.lastIndex)
        val shown = ListeningState(ready = true, key = place.key, excerpt = place).snapshot()!!
        assertEquals(excerpt.name, shown.reciter)
        assertEquals(1f, shown.progress)
        assertTrue(shown.hasPrevious)
        assertFalse(shown.hasNext)
    }

    @Test
    fun aCommandWaitsForTheRestoredPositionInsteadOfStartingAlFatihah() =
        runTest {
            library.save(ListeningPreferences(surah = 2, positions = mapOf(2 to 255)))
            val slow = SlowLibrary(library)
            val controller = ListeningController(slow, backgroundScope, createPlayer = { player }) { it }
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
            val covers = mutableMapOf<Int, CompletableDeferred<SurahCover>>()
            ListeningWidgets(
                controller,
                sink,
                { covers.getOrPut(it) { CompletableDeferred() }.await() },
                backgroundScope,
                ::fakeArtwork,
                held,
            )
            held.release()
            runCurrent()
            assertEquals(listOf(1), sink.shown.map { it.surah }.distinct())
            controller.selectSurah(2)
            runCurrent()
            covers.getValue(1).complete(fakeCover(1))
            runCurrent()
            held.release()
            runCurrent()
            assertTrue(sink.covers.isEmpty())
            covers.getValue(2).complete(fakeCover(2))
            runCurrent()
            held.release()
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
                { surah -> if (fail) error("No pack") else fakeCover(surah) },
                backgroundScope,
                ::fakeArtwork,
                held,
            )
            runCurrent()
            assertTrue(sink.covers.isEmpty())
            fail = false
            controller.selectSurah(2)
            controller.selectSurah(1)
            runCurrent()
            held.release()
            runCurrent()
            assertEquals(listOf(1), sink.covers.takeLast(1))
        }

    @Test
    fun theCoverIsEncodedOffMainAndHandedOverBackOnIt() =
        runTest {
            val controller = controller()
            ListeningWidgets(controller, sink, ::fakeCover, backgroundScope, ::fakeArtwork, held)
            runCurrent()
            // Drawn, then waiting for the background: nothing reached the sink yet.
            assertEquals(1, held.waiting)
            assertTrue(sink.covers.isEmpty())
            held.release()
            runCurrent()
            assertEquals(listOf(1), sink.covers)
            assertEquals(listOf("1"), sink.pngs.map { it.decodeToString() })
        }

    @Test
    fun aSurahLeftWhileItsCoverWasEncodedGetsNoCover() =
        runTest {
            val controller = controller()
            ListeningWidgets(controller, sink, ::fakeCover, backgroundScope, ::fakeArtwork, held)
            runCurrent()
            controller.selectSurah(2)
            runCurrent()
            held.release()
            runCurrent()
            assertEquals(listOf(2), sink.covers)
            assertEquals(listOf("2"), sink.pngs.map { it.decodeToString() })
        }

    @Test
    fun aCoverTheWidgetsKeptIsNotDrawnAgainUntilItsSurahChanges() =
        runTest {
            val controller = controller()
            val drawn = mutableListOf<Int>()
            sink.stored = 1 to ARTWORK_DESIGN
            ListeningWidgets(
                controller,
                sink,
                { surah -> fakeCover(surah).also { drawn += surah } },
                backgroundScope,
                ::fakeArtwork,
                held,
            )
            runCurrent()
            held.release()
            runCurrent()
            assertEquals(1, sink.shown.last().surah)
            assertTrue(drawn.isEmpty())
            controller.selectSurah(2)
            runCurrent()
            held.release()
            runCurrent()
            assertEquals(listOf(2), drawn)
            assertEquals(listOf(2), sink.covers)
        }

    @Test
    fun aCoverOfAnEarlierDesignIsDrawnAgain() =
        runTest {
            val controller = controller()
            sink.stored = 1 to ARTWORK_DESIGN - 1
            ListeningWidgets(controller, sink, ::fakeCover, backgroundScope, ::fakeArtwork, held)
            runCurrent()
            held.release()
            runCurrent()
            assertEquals(listOf(1), sink.covers)
        }

    private val held = HeldDispatcher()
}

private fun fakeCover(surah: Int) = SurahCover(FakeImageBitmap("$surah"), titled = true)

/** Encoding without Skia or android.graphics: the PNG is the cover's name. */
private fun fakeArtwork(cover: SurahCover) =
    WidgetArtwork(cover.image, (cover.image as FakeImageBitmap).name.encodeToByteArray(), ARTWORK_DESIGN)

/** The background the widgets encode on, which runs what it was given only when the test releases it. */
private class HeldDispatcher : CoroutineDispatcher() {
    private val held = mutableListOf<Runnable>()
    val waiting get() = held.size

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        held += block
    }

    fun release() {
        while (held.isNotEmpty()) held.removeAt(0).run()
    }
}

private class TestSink : WidgetSink {
    val shown = mutableListOf<RecitationSnapshot>()
    val covers = mutableListOf<Int>()
    val pngs = mutableListOf<ByteArray>()

    /** The surah and the design of the one cover on disk. */
    var stored: Pair<Int, Int>? = null

    override fun show(snapshot: RecitationSnapshot) {
        shown += snapshot
    }

    override fun hasArtwork(
        surah: Int,
        design: Int,
    ) = stored == surah to design

    override fun showArtwork(
        surah: Int,
        artwork: WidgetArtwork,
    ) {
        covers += surah
        pngs += artwork.png
        stored = surah to artwork.design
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
