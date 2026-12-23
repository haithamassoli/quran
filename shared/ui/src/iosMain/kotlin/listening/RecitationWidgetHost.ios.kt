package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import com.haithamassoli.aywabayan.ui.designsystem.toNSData
import org.koin.mp.KoinPlatform
import platform.Foundation.NSData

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

internal actual fun widgetSink(): WidgetSink? {
    val host = KoinPlatform.getKoin().getOrNull<RecitationWidgetHost>() ?: return null
    return object : WidgetSink {
        override fun show(snapshot: RecitationSnapshot) = host.show(snapshot)

        override fun showArtwork(
            surah: Int,
            artwork: WidgetArtwork,
        ) = host.showArtwork(surah, artwork.png.toNSData())
    }
}

internal actual fun widgetFonts(): FontFamily.Resolver = createFontFamilyResolver()
