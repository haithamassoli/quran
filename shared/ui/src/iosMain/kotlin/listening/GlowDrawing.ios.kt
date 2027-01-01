package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.pack.newBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Picture
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect
import org.jetbrains.skia.impl.use
import kotlin.math.ceil

@Composable
internal actual fun rememberGlowDrawing(): GlowDrawing {
    val scope = rememberCoroutineScope()
    val glow = remember { KeptGlow(scope) }
    DisposableEffect(glow) { onDispose(glow::release) }
    return glow
}

/**
 * Draws the glow as it is until its picture is ready, and from then on the picture; without one, as it is for good.
 *
 * Only the blur itself leaves the main thread. The text must not, as the painting of a text may lay it out again
 * (`textDispatcher` says why): it is painted here into a recording, which holds the finished glyphs and can be replayed
 * on any thread, as Compose does for every frame.
 *
 * @param blurred makes the picture out of the recording, on a background thread.
 */
internal class KeptGlow(
    private val scope: CoroutineScope,
    private val blurred: (Picture, IntSize) -> Bitmap = ::alphaOf,
) : GlowDrawing {
    /** What a picture was made of: for anything else it must not be shown. */
    private data class Source(
        val letters: TextLayoutResult,
        val blur: Float,
    )

    private class Kept(
        val source: Source,
        val bitmap: Bitmap,
    ) {
        val image = bitmap.asComposeImageBitmap()
    }

    private var kept by mutableStateOf<Kept?>(null)
    private var asked: Source? = null
    private var making: Job? = null

    override fun DrawScope.draw(
        letters: TextLayoutResult,
        blur: Float,
        glow: DrawScope.() -> Unit,
    ) {
        val source = Source(letters, blur)
        val edge = edge(blur)
        val picture = kept?.takeIf { it.source == source }
        if (picture != null) {
            drawImage(picture.image, Offset(-edge, -edge), colorFilter = GoldTint)
        } else {
            glow()
            if (asked != source) ask(source, edge, glow)
        }
    }

    /** Right after [glow] was drawn, for which the text was laid out: painted alike again, it is not laid out again. */
    private fun DrawScope.ask(
        source: Source,
        edge: Float,
        glow: DrawScope.() -> Unit,
    ) {
        asked = source
        making?.cancel()
        val letters = source.letters.size
        val area = IntSize(letters.width + 2 * edge.toInt(), letters.height + 2 * edge.toInt())
        if (area.width.toLong() * area.height > LARGEST) return
        val recording = record(area) { translate(edge, edge, glow) }
        // Started at once, so that the recording is closed even if the next one comes before a frame does.
        making = scope.launch(start = CoroutineStart.UNDISPATCHED) { recording.use { keep(source, it, area) } }
    }

    private suspend fun keep(
        source: Source,
        recording: Picture,
        area: IntSize,
    ) {
        // A window that is being resized has other letters in every frame.
        delay(SETTLED_MILLIS)
        var made: Bitmap? = null
        try {
            Logger.attempt("keep the glow of an ayah") {
                withContext(Dispatchers.Default) { made = blurred(recording, area) }
            }
            made?.let { show(Kept(source, it)) }
            made = null
        } finally {
            // Left in the meantime.
            made?.close()
        }
    }

    private fun show(next: Kept?) {
        val last = kept
        kept = next
        // Frames that still show it hold on to its pixels by themselves.
        last?.bitmap?.close()
    }

    /** Skia's native memory waits for the collector otherwise, which does not see it. */
    fun release() {
        making?.cancel()
        show(null)
    }

    private companion object {
        const val SETTLED_MILLIS = 80L

        /** In pixels, a byte each: what an ayah that fills the largest iPad takes. A longer one is drawn as it is. */
        const val LARGEST = 6_000_000L

        /** The picture holds only how strong the glow is at each pixel, as all of it has one colour. */
        val GoldTint = ColorFilter.tint(Gold, BlendMode.SrcIn)

        /** In the radius of the blur: more than the shadow reaches around the letters. */
        const val REACH = 3

        /** Whole, for the picture to fall on the pixels of the screen. */
        fun edge(blur: Float): Float = ceil(blur * REACH)
    }
}

private fun DrawScope.record(
    area: IntSize,
    draw: DrawScope.() -> Unit,
): Picture =
    PictureRecorder().use { recorder ->
        val canvas = recorder.beginRecording(Rect.makeWH(area.width.toFloat(), area.height.toFloat()))
        CanvasDrawScope().draw(this, layoutDirection, canvas.asComposeCanvas(), area.toSize(), draw)
        recorder.finishRecordingAsPicture()
    }

private fun alphaOf(
    recording: Picture,
    area: IntSize,
): Bitmap =
    checkNotNull(
        newBitmap {
            check(allocPixels(ImageInfo.makeA8(area.width, area.height))) { "Cannot allocate the glow of an ayah" }
            erase(0)
            Canvas(this).use { it.drawPicture(recording) }
            true
        },
    )
