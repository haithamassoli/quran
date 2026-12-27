package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.mushaf.FrameKind
import com.haithamassoli.aywabayan.core.mushaf.FramePaint
import com.haithamassoli.aywabayan.core.mushaf.paintFrame
import com.haithamassoli.aywabayan.data.pack.DataPackFiles
import com.haithamassoli.aywabayan.data.pack.Ornament
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * The bitmap of the ornament [name] in [theme], `null` when the pack does not have it. The painted styles repaint
 * the day frames ([paintFrame]), by night too. Call it off the main thread.
 *
 * The frames of a surah's title and of a page number keep half of each side, a quarter of the memory. An upright phone
 * does not draw them with more: those around a number are about a sixth of their size, and a title's is still 1710
 * pixels wide where the lines of text beside it are 1440. They draw cleaner there too: the GPU skips over fewer of the
 * drawing's thin lines. Only a page wider than some 1780 pixels draws a title's frame larger than it is kept here: one
 * across a phone on its side, by about a fifth on a Galaxy S23, or one on the largest upright tablets. Its thin lines
 * are a touch softer for it.
 */
internal suspend fun DataPackFiles.ornamentImage(
    name: Ornament,
    theme: OrnamentTheme,
    decode: (ByteArray) -> ImageBitmap = ::decodeOrnament,
    remake: (ByteArray, (OrnamentPixels) -> OrnamentPixels) -> ImageBitmap = ::remakeOrnament,
): ImageBitmap? {
    val kind = name.frameKind
    val paint = theme.style.paint.takeIf { kind != null }
    val bytes = ornament(name, night = theme.night && paint == null) ?: return null
    return if (kind == null || (paint == null && kind == FrameKind.AYAH)) {
        decode(bytes)
    } else {
        remake(bytes) { pixels ->
            if (paint != null) paintFrame(pixels.argb, pixels.width, kind, paint, theme.night)
            if (kind == FrameKind.AYAH) pixels else pixels.halved()
        }
    }
}

/** The image of [bytes] with its pixels changed by [edit] on the way. */
internal fun remakeOrnament(
    bytes: ByteArray,
    edit: (OrnamentPixels) -> OrnamentPixels,
): ImageBitmap = edit(decodeOrnamentPixels(bytes)).toImageBitmap()

/**
 * The right end of the surah's frame in every style, to choose one by: the flower, the vines and the point where the
 * title's field opens, a third of the frame at half its size. [onImage] gets each as soon as it is painted.
 *
 * They come one after another, all from one decode of the day frame but the pack's own frame by night, which has a
 * drawing of its own. The whole frame for each of six took 30 MB for as long as the choices were on screen, and
 * every core while they came on it.
 */
internal suspend fun DataPackFiles.framePreviews(
    night: Boolean,
    onImage: (OrnamentStyle, ImageBitmap) -> Unit,
) {
    val day = ornament(Ornament.CHAPTER_HEADER, night = false)?.let(::decodePreview) ?: return
    for (style in OrnamentStyle.entries) {
        // Nothing else in here gives way to a theme that changed, or to a reader who left the choice.
        currentCoroutineContext().ensureActive()
        val paint = style.paint
        val shown =
            when {
                paint != null -> {
                    OrnamentPixels(day.argb.copyOf(), day.width)
                        .also { paintFrame(it.argb, it.width, FrameKind.SURAH, paint, night) }
                }

                night -> {
                    ornament(Ornament.CHAPTER_HEADER, night = true)?.let(::decodePreview) ?: continue
                }

                else -> {
                    day
                }
            }
        onImage(style, shown.halved().toImageBitmap())
    }
}

private fun decodePreview(bytes: ByteArray): OrnamentPixels =
    decodeOrnamentPixels(bytes).let { it.rightEnd(columns = it.width / PREVIEW_PART) }

/** [framePreviews] for the light or the dark theme, those that are ready. */
@Composable
internal fun rememberFramePreviews(night: Boolean): Map<OrnamentStyle, ImageBitmap> {
    val files = koinInject<DataPackFiles>()
    val logger = koinInject<Logger>()
    // A map for each theme: the other theme's frames are not shown until these are painted.
    val previews = remember(files, night) { mutableStateMapOf<OrnamentStyle, ImageBitmap>() }
    LaunchedEffect(previews) {
        attemptOrNull({ withContext(Dispatchers.Default) { files.framePreviews(night, previews::set) } }) { e ->
            logger.e(e) { "Could not paint the frames to choose from" }
        }
    }
    return previews
}

/** The ornament [name] alone, for a picture or a preview: the page's cache keeps whole sets, and only one. */
@Composable
internal fun rememberOrnament(
    name: Ornament,
    theme: OrnamentTheme,
): ImageBitmap? {
    val files = koinInject<DataPackFiles>()
    val logger = koinInject<Logger>()
    // Kept with what it was asked for: the state holds the other theme's frame until this one is decoded.
    val loaded by produceState<Triple<Ornament, OrnamentTheme, ImageBitmap?>?>(null, files, name, theme) {
        val image =
            attemptOrNull({ withContext(Dispatchers.Default) { files.ornamentImage(name, theme) } }) { e ->
                logger.e(e) { "Could not load the ornament ${name.fileName}" }
            }
        value = Triple(name, theme, image)
    }
    return loaded?.takeIf { (ofName, ofTheme) -> ofName == name && ofTheme == theme }?.third
}

/** Of the frame's width, one part in so many shows all that repeats in it. */
private const val PREVIEW_PART = 3

/** `null` for the pack's own frames. */
private val OrnamentStyle.paint: FramePaint?
    get() =
        when (this) {
            OrnamentStyle.CLASSIC -> null
            OrnamentStyle.GREEN -> FramePaint.GREEN
            OrnamentStyle.BLUE -> FramePaint.BLUE
            OrnamentStyle.LAPIS -> FramePaint.LAPIS
            OrnamentStyle.PURPLE -> FramePaint.PURPLE
            OrnamentStyle.PINK -> FramePaint.PINK
            OrnamentStyle.RED -> FramePaint.RED
            OrnamentStyle.ONYX -> FramePaint.ONYX
            OrnamentStyle.TURQUOISE -> FramePaint.TURQUOISE
        }

/** `null` for the bookmark symbol: it is no frame, and takes the bookmark's colour as it is drawn. */
private val Ornament.frameKind: FrameKind?
    get() =
        when (this) {
            Ornament.CHAPTER_HEADER -> FrameKind.SURAH
            Ornament.VERSE_MARKER, Ornament.VERSE_MARKER_OUTLINE -> FrameKind.AYAH
            Ornament.PAGE_MARKER, Ornament.QUARTER_MARKER_LEFT, Ornament.QUARTER_MARKER_RIGHT -> FrameKind.PAGE
            Ornament.VERSE_MARKER_BOOKMARK_SYMBOL -> null
        }
