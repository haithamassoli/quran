package io.github.haithamassoli44.quran.data.pack

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class BundledPackFilesTest {
    private val line = byteArrayOf(1)
    private val frame = byteArrayOf(2)
    private val frameNight = byteArrayOf(3)
    private val marker = byteArrayOf(4)
    private val font = byteArrayOf(5)

    private val files =
        BundledPackFiles(
            FakePack(
                bundledManifest = null,
                bundledDatabases = emptyMap(),
                bundledFiles =
                    mapOf(
                        "lines/604/15.png" to line,
                        "ornaments/chapter_header.png" to frame,
                        "ornaments/chapter_header_night.png" to frameNight,
                        "ornaments/verse_marker.png" to marker,
                        "fonts/quran_titles.ttf" to font,
                    ),
            ),
        )

    @Test
    fun lineImagesAreAddressedByPageAndLine() =
        runTest {
            assertContentEquals(line, files.lineImage(page = 604, line = 15))
            // Empty line slots ship no image.
            assertNull(files.lineImage(page = 1, line = 1))
        }

    @Test
    fun lineImagesOutsideTheMushafAreRejected() =
        runTest {
            assertFailsWith<IllegalArgumentException> { files.lineImage(page = 605, line = 1) }
            assertFailsWith<IllegalArgumentException> { files.lineImage(page = 1, line = 16) }
        }

    @Test
    fun nightOrnamentsFallBackToTheDayVariant() =
        runTest {
            assertContentEquals(frame, files.ornament(Ornament.CHAPTER_HEADER, night = false))
            assertContentEquals(frameNight, files.ornament(Ornament.CHAPTER_HEADER, night = true))
            assertContentEquals(marker, files.ornament(Ornament.VERSE_MARKER, night = true))
            assertNull(files.ornament(Ornament.PAGE_MARKER, night = false))
        }

    @Test
    fun fontsAreReadFromTheFontsFolder() =
        runTest {
            assertContentEquals(font, files.font(PackFont.QURAN_TITLES))
            assertNull(files.font(PackFont.HAFS))
        }
}
