package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import com.haithamassoli.aywabayan.ui.testing.boxFont
import com.haithamassoli.aywabayan.ui.testing.page10Line3
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A page's words are drawn with Skia itself on iOS, not through Compose, which leaves their places to this app. */
internal class TajweedPictureIosTest {
    @Test
    fun aRunReachesFromItsLeftToItsRightAndIsReadFromTheRight() {
        // At 100 px to the em the two words are 100 and 50 px wide, and this run is half as wide again.
        val run = TajweedRun("\uFC41\uFC42", left = 20f, right = 245f, baseline = 90f)
        val words = keepWords(IntSize(300, 100)) { font().write(it, size = 100f, listOf(run)) }
        val pixels = drawn(IntSize(300, 100)) { words.draw(this) }

        fun ink(y: Int) = (0 until pixels.width).filter { pixels[it, y].alpha > 0.5f }.let { it.first()..it.last() }
        assertEquals(20..244, ink(y = 80))
        assertEquals(95..244, ink(y = 30), "the first word, which is the higher one")
    }

    /** As the kaf that opens an ayah, whose top would stand over the number before it. */
    @Test
    fun aLetterThatReachesOutOfItsRunStaysWithinTheWords() {
        val runs =
            listOf("\uFC43\uFC42" to 90f, "\uFC42\uFC43" to 40f).map { (glyphs, baseline) ->
                TajweedRun(glyphs, left = 20f, right = 245f, baseline)
            }
        val words = keepWords(IntSize(300, 100)) { font().write(it, size = 50f, runs) }
        val pixels = drawn(IntSize(300, 100)) { words.draw(this) }

        fun ink(y: Int) = (0 until pixels.width).filter { pixels[it, y].alpha > 0.5f }.let { it.first()..it.last() }
        assertEquals(20..244, ink(y = 85), "at the right end")
        assertEquals(20..244, ink(y = 35), "at the left end")
    }

    /** As on a phone that was just turned: whole letters at their places, until there are words made for that size. */
    @Test
    fun wordsMadeForAnotherSizeLookAsThoseOfTheNewOneWill() {
        val glyphs = List(15) { if (it == 2) listOf("\uFC41\uFC42\uFC41", "\uFC42\uFC41") else emptyList() }
        val halfWindow = PageGeometry.portrait(width = 540, height = 900)
        val (moved, made) =
            listOf(PageGeometry.portrait(width = 540, height = 1170), halfWindow).map { geometry ->
                val picture = TajweedPicture(page10Line3(), glyphs, font(), geometry)
                drawn(halfWindow.imageArea) { picture.draw(this, halfWindow) }.buffer
            }
        assertTrue(made.any { it != 0 })
        assertContentEquals(made, moved)
    }

    private fun font() = PageFont(boxFont())

    private fun drawn(
        size: IntSize,
        draw: DrawScope.() -> Unit,
    ): PixelMap {
        val image = Bitmap()
        check(image.allocN32Pixels(size.width, size.height))
        image.erase(0)
        val canvas = Canvas(image).asComposeCanvas()
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Rtl, canvas, size.toSize(), draw)
        return image.asComposeImageBitmap().toPixelMap()
    }
}
