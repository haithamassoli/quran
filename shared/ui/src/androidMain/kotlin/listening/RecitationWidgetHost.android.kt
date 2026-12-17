package com.haithamassoli.aywabayan.ui.listening

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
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

    fun showArtwork(
        surah: Int,
        artwork: Bitmap,
    )
}

internal actual fun widgetSink(): WidgetSink? {
    val host = KoinPlatform.getKoin().getOrNull<RecitationWidgetHost>() ?: return null
    return object : WidgetSink {
        override fun show(snapshot: RecitationSnapshot) = host.show(snapshot)

        override fun showArtwork(
            surah: Int,
            image: ImageBitmap,
        ) = host.showArtwork(surah, image.asAndroidBitmap())
    }
}

internal actual fun widgetFonts(): FontFamily.Resolver =
    createFontFamilyResolver(KoinPlatform.getKoin().get<Context>().applicationContext)
