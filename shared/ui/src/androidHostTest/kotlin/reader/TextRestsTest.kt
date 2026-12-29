package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.study.PrintedAyah
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.ListeningState
import com.haithamassoli.aywabayan.ui.listening.TestLibrary
import com.haithamassoli.aywabayan.ui.listening.TestPlayer
import com.haithamassoli.aywabayan.ui.study.tafsir.ColumnRows
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirRow
import com.haithamassoli.aywabayan.ui.testing.FakeReaderMushafRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What the lists of the text mushaf tell of the recited ayah as the reader goes from one place to another. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class TextRestsTest {
    private val recited = AyahKey(surah = 2, ayah = 60)

    @Test
    fun aPageTurnedToTellsAtOnceWhetherItsAyahIsInSight() =
        runTest {
            val listening = listening()
            val position = ReaderPosition(ReadingAnchor(page = 8), vertical = false, textPages = true)
            backgroundScope.launch { listening.noticeRests(position) }

            fun turnTo(vararg inSight: AyahKey) {
                position.textPage.list = LazyListState().also { layOut(it, *inSight) }
                Snapshot.sendApplyNotifications()
                runCurrent()
            }
            turnTo(recited)
            assertFalse(listening.away)
            turnTo(AyahKey(surah = 2, ayah = 70))
            assertTrue(listening.away)
            // Its own page again, where it was left past the ayah, and then at it.
            turnTo(AyahKey(surah = 2, ayah = 65))
            assertTrue(listening.away)
            turnTo(recited, AyahKey(surah = 2, ayah = 61))
            assertFalse(listening.away)
        }

    /** The vertical text is read only after the reader jumped to where the recited ayah happens to be in sight. */
    @Test
    fun aJumpBeforeTheTextIsReadTellsOnceItIsLaidOut() =
        runTest {
            for (inSight in listOf(recited, AyahKey(surah = 2, ayah = 90))) {
                val listening = listening()
                val position = ReaderPosition(ReadingAnchor(page = 8), vertical = true, textPages = true)
                val column = assertNotNull(position.column)
                val following = backgroundScope.launch { listening.showEachAsked(position::showInText) }
                val noticing = backgroundScope.launch { listening.noticeRests(position) }

                fun settle() {
                    Snapshot.sendApplyNotifications()
                    runCurrent()
                }
                listening.shown = ShownAyah(recited)
                settle()
                position.jump(index = 9)
                column.show(ColumnRows(listOf(PrintedAyah(recited, page = 9, text = "نص"))))
                settle()
                layOut(assertNotNull(column.list), inSight)
                settle()
                assertEquals(inSight != recited, listening.away)
                following.cancel()
                noticing.cancel()
            }
        }

    /** What moves the pages when «التمرير التلقائي» is tapped would otherwise end the scroll at its first frame. */
    @Test
    fun theAutomaticScrollStartsOnceThePagesStandStill() =
        runTest {
            for (last in 0..2) {
                val pages = StillText().also { it.interrupted = true }
                val scroll = AutoScroll(pages)
                val beside = CompletableDeferred<Unit>()
                val session = ScrollSession(mutableStateOf(false)).also { it.begin() }
                val glide = backgroundScope.launch { scrolling(pages.list).scroll { awaitCancellation() } }
                runCurrent()
                backgroundScope.launch { session.start(scroll) { beside.await() } }
                val ends = listOf({ pages.interrupted = false }, { glide.cancel() }, { beside.complete(Unit) })

                fun end(moves: List<() -> Any>) {
                    moves.forEach { it() }
                    // A scroll that is cancelled ends only as its coroutine runs.
                    runCurrent()
                    Snapshot.sendApplyNotifications()
                    runCurrent()
                }
                end(ends - ends[last])
                assertFalse(scroll.playing, "move $last goes on")
                end(listOf(ends[last]))
                assertTrue(scroll.playing)
            }
        }

    @Test
    fun aSessionClosedBeforeThePagesRestDoesNotStart() =
        runTest {
            val pages = StillText().also { it.interrupted = true }
            val scroll = AutoScroll(pages)
            val session = ScrollSession(mutableStateOf(false)).also { it.begin() }
            backgroundScope.launch { session.start(scroll) {} }
            runCurrent()
            session.end()
            pages.interrupted = false
            Snapshot.sendApplyNotifications()
            runCurrent()
            assertFalse(scroll.playing)
        }

    private inner class StillText : ScrollSurface {
        override val list = LazyListState().also { layOut(it, recited) }
        override var interrupted by mutableStateOf(false)
        override val hasNext = true

        override fun pageHeight(list: LazyListState) = HEIGHT
    }

    /** What moves the [list]; the list itself first waits for a layout, which the host never makes. */
    private fun scrolling(list: LazyListState): ScrollableState {
        val field = LazyListState::class.java.getDeclaredField("scrollableState").apply { isAccessible = true }
        return field.get(list) as ScrollableState
    }

    /** The reader is with the voice, on the page of the [recited] ayah. */
    private fun TestScope.listening(): ReaderListening {
        val state = mutableStateOf(ListeningState(active = true, key = recited, playing = true))
        val controller = ListeningController(TestLibrary(), backgroundScope, createPlayer = { TestPlayer() }) { it }
        val texts = ReaderPages(FakeReaderMushafRepository(), Logger.withTag("test"))
        val listening = ReaderListening(controller, texts, state, mutableStateOf(true), mutableStateOf(false))
        listening.locate(page = 9, shown = true, follow = true)
        listening.located = recited
        return listening
    }

    /** Nothing is measured on the host: the [list] is handed what a layout would have left in it. */
    private fun layOut(
        list: LazyListState,
        vararg ayahs: AyahKey,
    ) {
        val rows = ayahs.mapIndexed { index, ayah -> Row(index, TafsirRow.Ayah.keyOf(ayah)) }
        val field = LazyListState::class.java.getDeclaredField("layoutInfoState").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST") // The type of the measured result is internal to Compose; only this side is read.
        (field.get(list) as MutableState<LazyListLayoutInfo>).value = Layout(rows)
    }

    private class Row(
        override val index: Int,
        override val key: Any,
    ) : LazyListItemInfo {
        override val offset = index * HEIGHT
        override val size = HEIGHT
    }

    private class Layout(
        override val visibleItemsInfo: List<LazyListItemInfo>,
    ) : LazyListLayoutInfo {
        override val viewportStartOffset = 0
        override val viewportEndOffset = 1000
        override val totalItemsCount = visibleItemsInfo.size
    }

    private companion object {
        const val HEIGHT = 100
    }
}
