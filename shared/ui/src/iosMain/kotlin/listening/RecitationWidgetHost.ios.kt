package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import com.haithamassoli.aywabayan.ui.study.share.encodeToPng
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.koin.mp.KoinPlatform
import platform.Foundation.NSData
import platform.Foundation.create

/**
 * The app's home-screen player widgets. The Swift app implements this, hands it to `initKoin`, and writes what it
 * is told to the App Group, where the widget extension reads it without loading this framework. Called on main.
 */
interface RecitationWidgetHost {
    fun show(snapshot: RecitationSnapshot)

    /** The cover of [surah] as a PNG. */
    fun showArtwork(
        surah: Int,
        png: NSData,
    )
}

@OptIn(ExperimentalForeignApi::class)
internal actual fun widgetSink(): WidgetSink? {
    val host = KoinPlatform.getKoin().getOrNull<RecitationWidgetHost>() ?: return null
    return object : WidgetSink {
        override fun show(snapshot: RecitationSnapshot) = host.show(snapshot)

        override fun showArtwork(
            surah: Int,
            image: ImageBitmap,
        ) {
            val png = image.encodeToPng()
            host.showArtwork(surah, png.usePinned { NSData.create(it.addressOf(0), png.size.toULong()) })
        }
    }
}

internal actual fun widgetFonts(): FontFamily.Resolver = createFontFamilyResolver()
