package com.haithamassoli.aywabayan.ui.listening

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import org.koin.mp.KoinPlatform

/**
 * The app's home-screen player widgets. The app module draws them with RemoteViews and registers this in Koin; the
 * shared code tells it what to show. Called on main.
 */
interface RecitationWidgetHost {
    fun show(snapshot: RecitationSnapshot)

    /** Whether the host has the cover of [surah] on disk, given to [showArtwork] with this [design]. */
    fun hasArtwork(
        surah: Int,
        design: Int,
    ): Boolean

    /**
     * The cover of [surah], with [png] already encoded off the main thread for the host to keep on disk, and the number
     * of the [design] it is drawn in.
     */
    fun showArtwork(
        surah: Int,
        artwork: Bitmap,
        png: ByteArray,
        design: Int,
    )
}

internal actual fun widgetSink(): WidgetSink? {
    val host = KoinPlatform.getKoin().getOrNull<RecitationWidgetHost>() ?: return null
    return object : WidgetSink {
        override fun show(snapshot: RecitationSnapshot) = host.show(snapshot)

        override fun hasArtwork(
            surah: Int,
            design: Int,
        ) = host.hasArtwork(surah, design)

        override fun showArtwork(
            surah: Int,
            artwork: WidgetArtwork,
        ) = host.showArtwork(surah, artwork.image.asAndroidBitmap(), artwork.png, artwork.design)
    }
}

internal actual fun widgetFonts(): FontFamily.Resolver =
    createFontFamilyResolver(KoinPlatform.getKoin().get<Context>().applicationContext)
