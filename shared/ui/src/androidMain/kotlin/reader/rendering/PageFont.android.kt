package com.haithamassoli.aywabayan.ui.reader.rendering

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Picture
import android.os.Build
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.haithamassoli.aywabayan.ui.designsystem.typefaceFromBytes
import kotlin.math.ceil
import android.graphics.Canvas as AndroidCanvas

internal actual class PageFont actual constructor(
    bytes: ByteArray,
) {
    private val typeface = typefaceFromBytes("qcf4", bytes)
    private val inks = GlyphInks(bytes)

    actual fun write(
        canvas: Canvas,
        size: Float,
        runs: List<TajweedRun>,
    ) {
        // Android sets the glyphs of any other paint as at the whole size below its own, each as wide as whole pixels, and
        // a run ended up to 16 px short of its place. Android 8 takes the whole size even so: the canvas does the rest.
        val wholeSize = ceil(size)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
                typeface = this@PageFont.typeface
                textSize = wholeSize
                fontFeatureSettings = "kern 0"
            }
        for (run in runs) {
            val (left, right) = inks.of(run.glyphs)
            canvas.nativeCanvas.withTranslation(run.left, run.baseline) {
                scale((run.right - run.left) / ((right - left) * wholeSize), size / wholeSize)
                drawText(run.glyphs, -left * wholeSize, 0f, paint)
            }
        }
    }
}

/**
 * An image, which is the least to draw: its glyphs are made before the page is seen. A page wider than the lines of the
 * pack keeps what writes its words instead, and the screen makes their glyphs as it shows them: the image would take
 * more than 14 MB.
 */
internal actual fun keepWords(
    area: IntSize,
    write: (Canvas) -> Unit,
): PageWords =
    if (area.width <= PageGeometry.LINE_IMAGE_WIDTH) PaintedWords(area, write) else RecordedWords(area, write)

private class PaintedWords(
    area: IntSize,
    write: (Canvas) -> Unit,
) : PageWords {
    private val bitmap =
        createBitmap(area.width, area.height).also { write(Canvas(AndroidCanvas(it))) }.movedToGpu()
    private val image = bitmap.asImageBitmap()

    override fun draw(scope: DrawScope) = scope.drawImage(image)

    override fun release() = bitmap.recycle()
}

/**
 * This image in the memory of the GPU alone, which is all that draws it: it would keep a copy of its own beside this
 * one, 9 MB each on a Galaxy S23, and make it in the middle of a swipe. A canvas that draws in software refuses such an
 * image; nothing draws the reader into one, the system's long screenshot of the page list included.
 *
 * Only from Android 10. Some phones with Android 8 crash at such a copy, and up to Android 9 one made before the app's
 * first frame may end it, which is when the page it opens on is painted (Coil and Glide guard against both). The thread
 * that draws would make the copy there, as it does of an image that stays here, so only memory is lost.
 */
private fun Bitmap.movedToGpu(): Bitmap =
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        this
    } else {
        copy(Bitmap.Config.HARDWARE, false)?.also { recycle() } ?: this
    }

private class RecordedWords(
    area: IntSize,
    write: (Canvas) -> Unit,
) : PageWords {
    private val picture =
        Picture().apply {
            write(Canvas(beginRecording(area.width, area.height)))
            endRecording()
        }

    override fun draw(scope: DrawScope) = scope.drawIntoCanvas { it.nativeCanvas.drawPicture(picture) }

    // The collector takes it: it is small.
    override fun release() = Unit
}
