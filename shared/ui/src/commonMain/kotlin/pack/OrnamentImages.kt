package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * The bitmap of the ornament [name] in [theme], `null` when the pack does not have it. The painted styles repaint
 * the day frames ([paintFrame]), by night too. Call it off the main thread.
 */
internal suspend fun DataPackFiles.ornamentImage(
    name: Ornament,
    theme: OrnamentTheme,
    decode: (ByteArray) -> ImageBitmap = ::decodeOrnament,
    repaint: (ByteArray, (IntArray, Int) -> Unit) -> ImageBitmap = ::repaintOrnament,
): ImageBitmap? {
    val kind = name.frameKind
    val paint = theme.style.paint
    return if (kind == null || paint == null) {
        ornament(name, theme.night)?.let(decode)
    } else {
        ornament(name, night = false)?.let { bytes ->
            repaint(bytes) { pixels, width -> paintFrame(pixels, width, kind, paint, theme.night) }
        }
    }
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

/** `null` for the pack's own frames. */
private val OrnamentStyle.paint: FramePaint?
    get() =
        when (this) {
            OrnamentStyle.CLASSIC -> null
            OrnamentStyle.GREEN -> FramePaint.GREEN
            OrnamentStyle.BLUE -> FramePaint.BLUE
            OrnamentStyle.PURPLE -> FramePaint.PURPLE
            OrnamentStyle.PINK -> FramePaint.PINK
            OrnamentStyle.RED -> FramePaint.RED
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
