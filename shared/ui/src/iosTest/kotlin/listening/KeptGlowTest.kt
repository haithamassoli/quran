package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ImageInfo
import platform.Foundation.NSDate
import platform.Foundation.NSRunLoop
import platform.Foundation.NSThread
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The glow of an ayah once it is kept as a picture, beside the one that is drawn. */
@OptIn(ExperimentalComposeUiApi::class)
internal class KeptGlowTest {
    private val scope = CoroutineScope(Job() + Dispatchers.Main)

    /** How often the glow was drawn itself: into the screen, and once into each recording. */
    private var drawn = 0

    /** A test process has no screen, and Compose sets up its text only with the first one. */
    @BeforeTest
    fun setUpText() = ImageComposeScene(width = 1, height = 1).close()

    @AfterTest
    fun leave() = scope.cancel()

    @Test
    fun thePictureLooksAsTheGlowItWasMadeOf() {
        val kept = KeptGlow(scope)
        val letters = letters("الله نور")
        val before = kept.picture(letters)
        wait()
        val after = kept.picture(letters)
        assertEquals(2, drawn, "drawn once and recorded once")

        val strongest = before.strengths().max()
        assertTrue(strongest > 0.1f, "nothing to compare: $strongest")
        val apart = before.buffer.indices.maxOf { i -> channelsApart(before.buffer[i], after.buffer[i]) }
        assertTrue(apart <= 3, "$apart of 255 apart")
    }

    @Test
    fun anotherTextOrBlurIsNeverShownWithTheLastPicture() {
        val kept = KeptGlow(scope)
        kept.picture(letters("الله نور"))
        wait()
        drawn = 0
        for ((letters, blur) in listOf(letters("قل هو") to BLUR, letters("قل هو") to BLUR / 2)) {
            val expected = KeptGlow(scope).picture(letters, blur).buffer
            drawn = 0
            val shown = kept.picture(letters, blur).buffer
            assertEquals(2, drawn, "drawn and recorded")
            assertTrue(expected.contentEquals(shown))
        }
    }

    @Test
    fun itIsBlurredOffTheMainThread() {
        val onMain = mutableListOf<Boolean>()
        val kept =
            KeptGlow(scope) { _, area ->
                onMain += NSThread.isMainThread
                Bitmap().apply { allocPixels(ImageInfo.makeA8(area.width, area.height)) }
            }
        kept.picture(letters("قل هو"))
        assertEquals(emptyList(), onMain, "not in the frame that asks for it")
        wait()
        assertEquals(listOf(false), onMain)
    }

    @Test
    fun withoutAPictureItIsDrawnAsItIs() {
        var tries = 0
        val kept =
            KeptGlow(scope) { _, _ ->
                tries++
                error("No memory")
            }
        val letters = letters("قل هو")
        val before = kept.picture(letters)
        wait()
        assertTrue(before.buffer.contentEquals(kept.picture(letters).buffer))
        wait()
        assertEquals(1, tries, "not tried again in every frame")
    }

    /** Left, it gives its picture back: what is drawn after that must not need it. */
    @Test
    fun afterTheAyahIsLeftNothingOfThePictureIsUsed() {
        var made: Bitmap? = null
        val kept =
            KeptGlow(scope) { _, area ->
                Bitmap().also {
                    it.allocPixels(ImageInfo.makeA8(area.width, area.height))
                    it.setImmutable()
                    made = it
                }
            }
        val letters = letters("قل هو")
        val before = kept.picture(letters)
        wait()
        assertFalse(before.buffer.contentEquals(kept.picture(letters).buffer), "the empty picture is shown")
        kept.release()
        assertTrue(before.buffer.contentEquals(kept.picture(letters).buffer))
        assertTrue(checkNotNull(made).isClosed)
    }

    private fun letters(text: String): TextLayoutResult =
        TextMeasurer(widgetFonts(), Density(1f), LayoutDirection.Rtl).measure(text, TextStyle(fontSize = 60.sp))

    private fun KeptGlow.picture(
        letters: TextLayoutResult,
        blur: Float = BLUR,
    ): PixelMap {
        val image = Bitmap()
        check(image.allocN32Pixels(letters.size.width + 2 * ROOM, letters.size.height + 2 * ROOM))
        image.erase(0xFF102030.toInt())
        val size =
            letters.size.let {
                androidx.compose.ui.geometry
                    .Size(it.width.toFloat(), it.height.toFloat())
            }
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Rtl, Canvas(image).asComposeCanvas(), size) {
            translate(ROOM.toFloat(), ROOM.toFloat()) {
                draw(letters, blur) {
                    drawn++
                    drawText(letters, FAINT, shadow = Shadow(Gold.copy(alpha = 0.8f), blurRadius = blur))
                }
            }
        }
        return image.asComposeImageBitmap().toPixelMap()
    }

    private fun PixelMap.strengths() = buffer.map { channelsApart(it, buffer[0]) / 255f }

    private fun channelsApart(
        one: Int,
        other: Int,
    ): Int = listOf(0, 8, 16, 24).maxOf { abs((one shr it and 0xFF) - (other shr it and 0xFF)) }

    /** Lets the main thread, which the tests run on, go on with what was asked for. */
    private fun wait() = NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(WAIT_SECONDS))

    private companion object {
        const val BLUR = 16f

        /** More than the glow reaches, so that a picture cut off at its edges shows. */
        const val ROOM = 100
        const val WAIT_SECONDS = 1.0
        val FAINT = Color.White.copy(alpha = 1 / 255f)
    }
}
