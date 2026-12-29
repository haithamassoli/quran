package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.pack.PackFontCache
import com.haithamassoli.aywabayan.ui.pack.PackImageCache
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Heard
import com.haithamassoli.aywabayan.ui.similar.SimilarTables
import com.haithamassoli.aywabayan.ui.testing.ComposedContent
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository
import com.haithamassoli.aywabayan.ui.testing.FakeDataPackFiles
import com.haithamassoli.aywabayan.ui.testing.FakeHifzRepository
import com.haithamassoli.aywabayan.ui.testing.FakeReaderMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeReadingHistoryRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSavedAyahRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import com.haithamassoli.aywabayan.ui.testing.window
import kotlinx.coroutines.test.runTest
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * What must not compose the pages of the mushaf again. Three of them are composed at a time, and while their pager is
 * skipped they are too: it stands for them here, where nothing is measured ([ComposedContent]).
 *
 * The pages scroll vertically and stand beside the panel of the memorization, two things the reader never shows
 * together, because the host can compose them: a list that waits to be measured, and no margin that asks for the
 * window's insets.
 */
internal class PagesInModeTest : MainDispatcherTest() {
    private val hifz = FakeHifzRepository()
    private val similar = SimilarTables(logger)
    private val viewModel =
        ReaderViewModel(
            FakeReaderMushafRepository(),
            FakeBookmarkRepository(),
            FakeSavedAyahRepository(),
            FakeSettingsRepository(),
            FakeReadingHistoryRepository(),
            hifz,
            similar,
            logger,
        )
    private val koin =
        koinApplication {
            val files = FakeDataPackFiles()
            modules(
                module {
                    single<Logger> { this@PagesInModeTest.logger }
                    single<HifzRepository> { hifz }
                    single { similar }
                    single { PackImageCache(files) }
                    single { PackFontCache(files, { font, _ -> error("The pack has no $font") }) }
                },
            )
        }

    private val position = ReaderPosition(ReadingAnchor(9), vertical = true)
    private val practice = Memorization(page = 10, words = emptyList(), MemorizationPreferences(), save = {})
    private var bars by mutableStateOf(true)
    private var moving by mutableStateOf(false)
    private val voice = VoiceFollow({ true }, {})
    private val reciter = FakeReciter()

    private fun hear(
        word: Int,
        ayah: AyahKey = AyahKey(surah = 2, ayah = 62),
    ) {
        reciter.emit(Heard(ayah.surah, ayah.ayah, word))
        voice.located(WordRef(ayah, word), page = 10)
    }

    @Test
    fun theBarsLeaveThePagesAlone() =
        runTest {
            val ran = ComposedContent(this) { Reader() }.ranDuring { bars = false }
            assertContains(ran, "Bars")
            assertFalse("PagesInMode" in ran, "$ran")
        }

    @Test
    fun whatThePagerIsGivenStaysTheSameFromOneRunToTheNext() =
        runTest {
            val ran = ComposedContent(this) { Reader() }.ranDuring { moving = true }
            assertContains(ran, "PagesInMode")
            assertFalse("MushafPager" in ran, "$ran")
        }

    @Test
    fun onlyANewAyahOfTheVoiceReachesThePages() =
        runTest {
            voice.request()
            voice.start(reciter)
            reciter.emit(RecitationEvent.Listening)
            hear(word = 18)
            val reader = ComposedContent(this) { Reader() }
            assertEquals(emptyList(), reader.ranDuring { hear(word = 19) })
            // Its ayah is highlighted, which the pages are told.
            assertContains(reader.ranDuring { hear(word = 1, AyahKey(surah = 2, ayah = 63)) }, "MushafPager")
        }

    /** Runs again with the bars, as the reader does: it shows them over the pages. */
    @Composable
    private fun Reader() =
        KoinIsolatedContext(koin) {
            CompositionLocalProvider(LocalWindowShape provides window(width = 780, height = 360)) {
                Bars(shown = bars)
                PagesInMode(
                    position,
                    ReaderMode.PRACTICE,
                    practice,
                    longPressed = null,
                    recited = { voice.selection },
                    repeated = { null },
                    followed = voice.following,
                    moving = moving,
                    barsVisible = { bars },
                    onTap = {},
                    onOpenTafsirPicker = {},
                    onOpenSimilar = null,
                    onOpenSurah = { _, _ -> },
                    viewModel = viewModel,
                )
            }
        }

    @Composable
    private fun Bars(shown: Boolean) {
        if (shown) Spacer(Modifier)
    }
}
