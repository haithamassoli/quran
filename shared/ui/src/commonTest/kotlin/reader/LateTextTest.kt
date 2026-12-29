package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.study.PrintedAyah
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.ListeningState
import com.haithamassoli.aywabayan.ui.listening.TestLibrary
import com.haithamassoli.aywabayan.ui.listening.TestPlayer
import com.haithamassoli.aywabayan.ui.study.tafsir.ColumnRows
import com.haithamassoli.aywabayan.ui.testing.FakeReaderMushafRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The vertical text mushaf opens during a recitation, and its text is read only later. Ten ayahs are on each page. */
@OptIn(ExperimentalCoroutinesApi::class)
class LateTextTest {
    private val state = mutableStateOf(ListeningState(active = true, key = AyahKey(2, 65), playing = true))
    private val position = ReaderPosition(ReadingAnchor(page = 6), vertical = true, textPages = true)
    private val column = assertNotNull(position.column)
    private val rows = ColumnRows((1..200).map { PrintedAyah(AyahKey(2, it), pageOf(it), "نص") })

    private fun pageOf(ayah: Int) = ayah / 10 + 1

    /** Twice: the voice writes what it asks the text for, which is taken up in turn. */
    private fun TestScope.settle() =
        repeat(2) {
            Snapshot.sendApplyNotifications()
            runCurrent()
        }

    private fun TestScope.following(pages: RecitedPages = position): ReaderListening {
        val controller = ListeningController(TestLibrary(), backgroundScope, createPlayer = { TestPlayer() }) { it }
        val texts = ReaderPages(FakeReaderMushafRepository(), Logger.withTag("test"))
        val listening = ReaderListening(controller, texts, state, mutableStateOf(true), mutableStateOf(false))
        backgroundScope.launch {
            listening.followVoice(pages, inText = true, follow = true, pageOf = { pageOf(it.ayah) }, onJump = {})
        }
        backgroundScope.launch { listening.showEachAsked(position::showInText) }
        backgroundScope.launch { listening.noticeRests(position) }
        settle()
        return listening
    }

    private fun TestScope.hear(ayah: Int) {
        state.value = state.value.copy(key = AyahKey(2, ayah))
        settle()
    }

    private fun openedAt() = rows.pageOf(assertNotNull(column.list).firstVisibleItemIndex)

    @Test
    fun theTextOpensWhereTheReaderWentWhileItWasRead() =
        runTest {
            val listening = following()
            assertEquals(AyahKey(2, 65), listening.shown?.ayah)
            position.jump(14)
            settle()
            assertTrue(listening.away)
            // The next ayahs come before the text does, and one is on another page.
            hear(66)
            hear(70)
            column.show(rows)
            settle()
            assertEquals(15, openedAt())
            assertNull(listening.shown, "nothing is left that would scroll the text later")
            assertTrue(listening.away)
        }

    @Test
    fun theTopOfTheRecitedPageIsAPlaceOfTheReaderToo() =
        runTest {
            val listening = following()
            position.jump(6)
            settle()
            assertNull(listening.shown)
            column.show(rows)
            assertEquals(rows.firstRow(7), assertNotNull(column.list).firstVisibleItemIndex)
        }

    @Test
    fun theWayBackToTheAyahIsNotTurningAway() =
        runTest {
            val listening = following()
            position.jump(14)
            settle()
            // The screen launches the jump: the request may be taken up before it.
            listening.returnToAyah { _, _ -> }
            settle()
            position.jump(6, AyahKey(2, 65))
            settle()
            assertFalse(listening.away)
            assertEquals(AyahKey(2, 65), listening.shown?.ayah)
            column.show(rows)
            assertEquals(rows.rowOf(AyahKey(2, 65)), assertNotNull(column.list).firstVisibleItemIndex)
        }

    @Test
    fun aJumpOfTheVoiceIsNotTheReaderTurningAway() =
        runTest {
            // What waits in the text notices the jump before the voice has asked for its next ayah.
            val noticed =
                object : RecitedPages by position {
                    override suspend fun rest() {
                        Snapshot.sendApplyNotifications()
                        yield()
                    }
                }
            val listening = following(noticed)
            hear(150)
            assertFalse(listening.away)
            assertEquals(AyahKey(2, 150), listening.shown?.ayah)
            column.show(rows)
            assertEquals(16, openedAt())
        }
}
