package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.mutableStateOf
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.hifz.HifzSession
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.ListeningState
import com.haithamassoli.aywabayan.ui.listening.TestLibrary
import com.haithamassoli.aywabayan.ui.listening.TestPlayer
import com.haithamassoli.aywabayan.ui.navigation.AppLink
import com.haithamassoli.aywabayan.ui.navigation.AppShortcut
import com.haithamassoli.aywabayan.ui.navigation.AyahLink
import com.haithamassoli.aywabayan.ui.similar.SimilarTables
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository
import com.haithamassoli.aywabayan.ui.testing.FakeHifzRepository
import com.haithamassoli.aywabayan.ui.testing.FakeReaderMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeReadingHistoryRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSavedAyahRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a link finds open over the page would cover where it leads. */
internal class ReaderShortcutTargetTest : MainDispatcherTest() {
    private val panels =
        ReaderPanels(
            searching = mutableStateOf(false),
            practicing = mutableStateOf(false),
            display = mutableStateOf(false),
            tajweedKey = mutableStateOf(false),
            scrolling = mutableStateOf(false),
            surah = mutableStateOf(null),
            HifzSession(
                open = mutableStateOf(false),
                cursor = mutableStateOf(null),
                correcting = mutableStateOf(null),
                learned = mutableStateOf(null),
                given = mutableStateOf(null),
                before = mutableStateOf(false),
            ),
        )
    private val drawer = DrawerState(DrawerValue.Closed)
    private val wentTo = mutableListOf<Int>()

    private suspend fun TestScope.open(
        link: AppLink,
        target: LinkTarget? = null,
    ) {
        val mushaf = FakeReaderMushafRepository()
        val viewModel =
            ReaderViewModel(
                mushaf,
                FakeBookmarkRepository(),
                FakeSavedAyahRepository(),
                FakeSettingsRepository(),
                FakeReadingHistoryRepository(),
                FakeHifzRepository(),
                SimilarTables(logger),
                logger,
            )
        val controller = ListeningController(TestLibrary(), backgroundScope, createPlayer = { TestPlayer() }) { it }
        val listening =
            ReaderListening(
                controller,
                ReaderPages(mushaf, logger),
                mutableStateOf(ListeningState()),
                mutableStateOf(false),
                mutableStateOf(false),
            )
        val sessions = ReaderSessions(panels.scroll, listening, VoiceFollow({ true }, {}))
        ReaderShortcutTarget(panels, drawer, sessions, { wentTo += it }, { _, _, _ -> }).open(link, target, viewModel)
    }

    @Test
    fun theCardOfASurahDoesNotCoverWhereALinkLeads() =
        runTest {
            val ayah = AyahKey(2, 255)
            // From the index, which stays open under it, and from the page, gone on to its study.
            drawer.snapTo(DrawerValue.Open)
            panels.surah = SurahRequest(surah = 18)
            open(AyahLink(ayah), LinkTarget(page = 42, ayah))
            assertFalse(panels.sheet)
            assertFalse(drawer.isOpen)
            assertEquals(listOf(42), wentTo)

            panels.surah = SurahRequest(surah = 18, page = 293, studied = 293)
            open(AppShortcut.SEARCH)
            assertFalse(panels.sheet)
            assertTrue(panels.searching)
        }
}
