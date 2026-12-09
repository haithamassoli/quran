package io.github.haithamassoli44.quran.ui.pack

import androidx.compose.ui.text.font.FontFamily
import io.github.haithamassoli44.quran.data.pack.DataPackFiles
import io.github.haithamassoli44.quran.data.pack.Ornament
import io.github.haithamassoli44.quran.data.pack.PackFont
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class PackFontCacheTest {
    private val files = FontFiles()
    private val loaded = mutableListOf<PackFont>()
    private var failLoads = false

    private fun TestScope.cache() =
        PackFontCache(
            files = files,
            loader = { font, _ ->
                check(!failLoads) { "Corrupt font" }
                loaded += font
                FontFamily.Serif
            },
            scope =
                CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext.job)),
        )

    @Test
    fun loadsAFontOnceAndRemembersIt() =
        runTest {
            val cache = cache()
            assertNull(cache.loaded(PackFont.QURAN_NUMBERS))

            val family = cache.family(PackFont.QURAN_NUMBERS)
            assertSame(family, cache.family(PackFont.QURAN_NUMBERS))
            assertSame(family, cache.loaded(PackFont.QURAN_NUMBERS))
            assertEquals(listOf(PackFont.QURAN_NUMBERS), loaded)
        }

    @Test
    fun aMissingFontIsNull() =
        runTest {
            assertNull(cache().family(PackFont.HAFS))
        }

    @Test
    fun aFailedLoadIsRetried() =
        runTest {
            val cache = cache()
            failLoads = true
            assertFailsWith<IllegalStateException> { cache.family(PackFont.QURAN_TITLES) }

            failLoads = false
            assertSame(FontFamily.Serif, cache.family(PackFont.QURAN_TITLES))
        }
}

/** A pack that has every font but Hafs. */
private class FontFiles : DataPackFiles {
    override suspend fun lineImage(
        page: Int,
        line: Int,
    ): ByteArray? = null

    override suspend fun ornament(
        name: Ornament,
        night: Boolean,
    ): ByteArray? = null

    override suspend fun font(font: PackFont): ByteArray? = if (font == PackFont.HAFS) null else byteArrayOf(1)
}
