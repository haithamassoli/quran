package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.ui.text.font.FontFamily
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.pack.DataPackFiles
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.data.pack.Ornament
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.reader.ReaderPages
import com.haithamassoli.aywabayan.ui.testing.FakeDataPack
import com.haithamassoli.aywabayan.ui.testing.FakeReaderMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class StartupPrewarmTest : MainDispatcherTest() {
    private val settings = FakeSettingsRepository()
    private val files = RecordingPackFiles()
    private val fontsLoaded = mutableListOf<PackFont>()
    private val pages = ReaderPages(FakeReaderMushafRepository(), logger)
    private lateinit var images: PackImageCache

    private fun TestScope.prewarm(
        pack: DataPack = FakeDataPack(),
        settings: SettingsRepository = this@StartupPrewarmTest.settings,
    ): Pair<StartupPrewarm, PackFontCache> {
        images =
            PackImageCache(
                files = files,
                decodeMask = { FakeImageBitmap("mask") },
                stackMasks = ::fakeStack,
                decodeImage = { FakeImageBitmap("ornament") },
                remakeImage = { _, _ -> FakeImageBitmap("ornament") },
                scope = supervisedScope(),
            )
        val fonts =
            PackFontCache(
                files = files,
                loader = { font, _ -> FontFamily.Serif.also { fontsLoaded += font } },
                scope = supervisedScope(),
            )
        return StartupPrewarm(images, fonts, pages, pack, settings, logger, supervisedScope()) to fonts
    }

    @Test
    fun loadsTheLastPageTheThemeOrnamentsAndTheNumbersFont() =
        runTest {
            settings.lastPageState.value = 42
            val (prewarm, fonts) = prewarm()

            prewarm.prewarm(OrnamentTheme(night = true, OrnamentStyle.CLASSIC))

            assertEquals(setOf(42), files.pages)
            assertEquals(setOf(true), files.ornamentThemes)
            assertEquals(listOf(PackFont.QURAN_NUMBERS), fontsLoaded)
            assertNotNull(fonts.loaded(PackFont.QURAN_NUMBERS), "the reader gets the font in its first frame")
        }

    /** All that [com.haithamassoli.aywabayan.ui.reader.MushafPager] asks for in its first frame, without waiting. */
    @Test
    fun anEverydayStartHasThePageReadyBeforeThereIsAScreen() =
        runTest {
            settings.tourCompleted.value = true
            settings.lastPageState.value = 42
            settings.setThemeMode(ThemeMode.DARK)
            val (prewarm, fonts) = prewarm()

            prewarm.begin(systemDark = false).join()

            assertNotNull(pages.cached(42))
            assertNotNull(images.decodedLineMasks(42))
            assertNotNull(images.begunOrnaments(OrnamentTheme(night = true, OrnamentStyle.Default)))
            assertNotNull(fonts.loaded(PackFont.QURAN_NUMBERS))
        }

    /** The reader shows no page before it has them, and the store has them at hand only once they were read. */
    @Test
    fun aStartReadsTheMemorizationOptionsAsWell() =
        runTest {
            var reads = 0
            val counting =
                object : SettingsRepository by settings {
                    override val memorization = settings.memorization.onStart { reads++ }
                }

            prewarm(settings = counting).first.begin(systemDark = false).join()

            assertEquals(1, reads)
        }

    @Test
    fun theFramesFollowTheSystemWhereTheReaderDoes() =
        runTest {
            settings.tourCompleted.value = true
            settings.setThemeMode(ThemeMode.SYSTEM)

            prewarm().first.begin(systemDark = true).join()

            assertNotNull(images.begunOrnaments(OrnamentTheme(night = true, OrnamentStyle.Default)))
        }

    @Test
    fun aStartOnTheTourOrTheListeningScreenLoadsNoPage() =
        runTest {
            prewarm().first.begin(systemDark = false).join()
            settings.tourCompleted.value = true
            settings.listeningOpen.value = true
            prewarm().first.begin(systemDark = false).join()

            assertTrue(files.pages.isEmpty() && files.ornamentThemes.isEmpty())
        }

    /** The copy takes seconds, in which the theme may change: the screen, which knows it, loads the page then. */
    @Test
    fun aStartThatHasToCopyThePackLoadsNoPage() =
        runTest {
            settings.tourCompleted.value = true
            val copying = FakeDataPack(listOf(DataPackState.Installing(progress = 0f)))

            prewarm(copying).first.begin(systemDark = false).join()

            assertEquals(1, copying.installCalls, "the copy begins with the start")
            assertTrue(files.pages.isEmpty() && files.ornamentThemes.isEmpty())
        }

    @Test
    fun startsOnPageOneBeforeAnyPageWasRead() =
        runTest {
            prewarm().first.prewarm(OrnamentTheme(night = false, OrnamentStyle.CLASSIC))

            assertEquals(setOf(1), files.pages)
            assertEquals(setOf(false), files.ornamentThemes)
        }

    @Test
    fun loadsOnlyTheHafsFontInTheModesOfText() =
        runTest {
            for (mode in listOf(PageMode.TAFSIR, PageMode.TEXT)) {
                settings.pageMode.value = mode
                fontsLoaded.clear()

                prewarm().first.prewarm(OrnamentTheme(night = false, OrnamentStyle.CLASSIC))

                assertTrue(files.pages.isEmpty() && files.ornamentThemes.isEmpty(), "$mode")
                assertEquals(listOf(PackFont.HAFS), fontsLoaded, "$mode")
            }
        }

    @Test
    fun aMissingPackLoadsNothingAndDoesNotThrow() =
        runTest {
            files.missing = true
            prewarm().first.prewarm(OrnamentTheme(night = false, OrnamentStyle.CLASSIC))
            assertTrue(fontsLoaded.isEmpty())
        }
}

/** Records what was read; serves placeholder bytes, or nothing when [missing]. */
private class RecordingPackFiles : DataPackFiles {
    val pages = mutableSetOf<Int>()
    val ornamentThemes = mutableSetOf<Boolean>()
    var missing = false

    override suspend fun lineImage(
        page: Int,
        line: Int,
    ): ByteArray? {
        pages += page
        return if (missing) null else byteArrayOf(1)
    }

    override suspend fun ornament(
        name: Ornament,
        night: Boolean,
    ): ByteArray? {
        ornamentThemes += night
        return if (missing) null else byteArrayOf(1)
    }

    override suspend fun font(font: PackFont): ByteArray? = if (missing) null else byteArrayOf(1)
}
