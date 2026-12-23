package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.ui.text.font.FontFamily
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.pack.DataPackFiles
import com.haithamassoli.aywabayan.data.pack.Ornament
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class StartupPrewarmTest {
    private val settings = FakeSettingsRepository()
    private val files = RecordingPackFiles()
    private val fontsLoaded = mutableListOf<PackFont>()

    private fun TestScope.scope() =
        CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext.job))

    private fun TestScope.prewarm(): Pair<StartupPrewarm, PackFontCache> {
        val images =
            PackImageCache(
                files = files,
                decodeMask = { FakeImageBitmap("mask") },
                stackMasks = ::fakeStack,
                decodeImage = { FakeImageBitmap("ornament") },
                remakeImage = { _, _ -> FakeImageBitmap("ornament") },
                scope = scope(),
            )
        val fonts =
            PackFontCache(
                files = files,
                loader = { font, _ -> FontFamily.Serif.also { fontsLoaded += font } },
                scope = scope(),
            )
        return StartupPrewarm(images, fonts, settings, Logger.withTag("test")) to fonts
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
