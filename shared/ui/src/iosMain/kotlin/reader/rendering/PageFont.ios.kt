package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntSize
import org.jetbrains.skia.Data
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Picture
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect
import org.jetbrains.skia.impl.use
import org.jetbrains.skia.Canvas as SkiaCanvas

// Skia's objects are closed as soon as they are done with, as the collector does not see what they hold. The typeface goes
// with this object, and a recorded drawing holds on to it by itself.
internal actual class PageFont actual constructor(
    bytes: ByteArray,
) {
    private val typeface =
        Data.makeFromBytes(bytes).use { data ->
            checkNotNull(FontMgr.default.makeFromData(data)) { "Cannot open the font of a page" }
        }

    actual fun write(
        canvas: Canvas,
        size: Float,
        runs: List<TajweedRun>,
    ) = Font(typeface, size).use { glyphs ->
        // As Compose draws its texts.
        glyphs.isSubpixel = true
        canvas.nativeCanvas.write(runs, glyphs)
    }
}

private fun SkiaCanvas.write(
    runs: List<TajweedRun>,
    glyphs: Font,
) = Paint().use { paint ->
    for (run in runs) {
        save()
        translate(run.left, run.baseline)
        // Not `measureTextWidth`: on iOS it takes the text for UTF-16, which it gets in UTF-8.
        val width = glyphs.getWidths(glyphs.getStringGlyphs(run.glyphs)).sum().coerceAtLeast(1f)
        scale((run.right - run.left) / width, 1f)
        // Skia sets one glyph after the other from the left, without kerning. A run is read from the right.
        drawString(run.glyphs.reversed(), 0f, 0f, glyphs, paint)
        restore()
    }
}

/**
 * What writes the words. The screen draws their glyphs as fast as an image of them, which it would keep a second time,
 * and at every size as sharp: on an iPhone 11 both were as smooth, and the image was more work for the main thread.
 */
internal actual fun keepWords(
    area: IntSize,
    write: (Canvas) -> Unit,
): PageWords =
    PictureRecorder().use { recorder ->
        write(recorder.beginRecording(Rect.makeWH(area.width.toFloat(), area.height.toFloat())).asComposeCanvas())
        RecordedWords(recorder.finishRecordingAsPicture())
    }

private class RecordedWords(
    private val picture: Picture,
) : PageWords {
    override fun draw(scope: DrawScope) = scope.drawIntoCanvas { it.nativeCanvas.drawPicture(picture) }

    override fun release() = picture.close()
}
