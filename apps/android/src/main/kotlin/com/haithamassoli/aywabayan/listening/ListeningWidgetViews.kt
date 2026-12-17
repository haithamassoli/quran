package com.haithamassoli.aywabayan.listening

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.haithamassoli.aywabayan.MainActivity
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.listening.RecitationCommand
import com.haithamassoli.aywabayan.ui.listening.RecitationSnapshot
import com.haithamassoli.aywabayan.ui.listening.recitationCommandIntent

/**
 * The RemoteViews of the three player widgets. Before any recitation ([RecitationSnapshot] null) they invite the
 * reader to listen, over the app icon's green.
 */
internal class ListeningWidgetViews(
    private val context: Context,
) {
    fun of(
        layout: Int,
        snapshot: RecitationSnapshot?,
        cover: WidgetCover?,
    ) = RemoteViews(context.packageName, layout).apply {
        setOnClickPendingIntent(R.id.listening_panel, openLink())
        if (cover != null) {
            setImageViewBitmap(
                R.id.listening_artwork,
                if (layout == R.layout.widget_listening_cover) cover.image else cover.rounded,
            )
        } else {
            setImageViewResource(R.id.listening_artwork, R.drawable.widget_listening_placeholder)
        }
        if (layout != R.layout.widget_listening_cover) {
            // Before Android 12 the launcher does not clip a widget to its corners, and the backdrop would show square.
            val glass = cover != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            setViewVisibility(R.id.listening_backdrop, if (glass) View.VISIBLE else View.GONE)
            if (glass) setImageViewBitmap(R.id.listening_backdrop, cover.blurred)
        }
        texts(layout, snapshot)
        buttons(layout, snapshot)
    }

    private fun RemoteViews.texts(
        layout: Int,
        snapshot: RecitationSnapshot?,
    ) {
        setTextViewText(R.id.listening_title, title(layout, snapshot))
        setTextViewText(
            R.id.listening_reciter,
            when {
                snapshot == null -> context.getString(R.string.app_name)
                snapshot.failed -> context.getString(R.string.widget_listening_failed)
                else -> snapshot.reciter
            },
        )
        if (layout == R.layout.widget_listening_cover) return
        setProgressBar(
            R.id.listening_progress,
            PROGRESS_STEPS,
            ((snapshot?.progress ?: 0f) * PROGRESS_STEPS).toInt(),
            false,
        )
        if (layout == R.layout.widget_listening_stage) {
            setTextViewText(
                R.id.listening_ayah,
                snapshot?.let { context.getString(R.string.widget_listening_ayah, it.ayah.toArabicIndicDigits()) },
            )
            setTextViewText(
                R.id.listening_count,
                snapshot?.let {
                    context.getString(
                        R.string.widget_listening_count,
                        it.ayahCount.toArabicIndicDigits(),
                    )
                },
            )
        }
    }

    /**
     * «غلاف» shows the surah in its cover's calligraphy, so its title is the ayah alone; «مسرح» counts the ayahs
     * under its title, which names the surah alone.
     */
    private fun title(
        layout: Int,
        snapshot: RecitationSnapshot?,
    ): String {
        if (snapshot == null) return context.getString(R.string.widget_listening_idle)
        val ayah = context.getString(R.string.widget_listening_ayah, snapshot.ayah.toArabicIndicDigits())
        return when (layout) {
            R.layout.widget_listening_cover -> ayah
            R.layout.widget_listening_stage -> snapshot.surahName
            else -> context.getString(R.string.widget_listening_title, snapshot.surahName, ayah)
        }
    }

    private fun RemoteViews.buttons(
        layout: Int,
        snapshot: RecitationSnapshot?,
    ) {
        val playing = snapshot?.playing == true
        setImageViewResource(
            R.id.listening_toggle,
            if (playing) R.drawable.widget_listening_pause else R.drawable.widget_listening_play,
        )
        setContentDescription(
            R.id.listening_toggle,
            context.getString(if (playing) R.string.widget_listening_pause else R.string.widget_listening_play),
        )
        setOnClickPendingIntent(
            R.id.listening_toggle,
            recitationCommandIntent(context, if (playing) RecitationCommand.PAUSE else RecitationCommand.PLAY),
        )
        if (layout == R.layout.widget_listening_cover) return
        step(R.id.listening_previous, RecitationCommand.PREVIOUS, snapshot?.hasPrevious ?: true)
        step(R.id.listening_next, RecitationCommand.NEXT, snapshot?.hasNext ?: true)
    }

    /**
     * Al-Fatihah has no surah before it and An-Nas none after it: the button stays, its icon dimmed and inert.
     * `setImageAlpha`, not `setAlpha`: RemoteViews may call View.setAlpha only from Android 12, and an older
     * launcher would reject the whole widget.
     */
    private fun RemoteViews.step(
        id: Int,
        command: RecitationCommand,
        enabled: Boolean,
    ) {
        setOnClickPendingIntent(id, recitationCommandIntent(context, command))
        setBoolean(id, "setEnabled", enabled)
        setInt(id, "setImageAlpha", if (enabled) OPAQUE else DISABLED_ALPHA)
    }

    private fun openLink(): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .setAction(OPEN_LISTENING)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )

    private companion object {
        const val PROGRESS_STEPS = 1000
        const val OPAQUE = 255
        const val DISABLED_ALPHA = 89
    }
}

/** A surah's cover as each widget draws it: whole for «غلاف», rounded in a card, and blurred behind the card. */
internal class WidgetCover(
    val surah: Int,
    val image: Bitmap,
) {
    val rounded: Bitmap by lazy { image.rounded(CORNER_FRACTION * image.width) }

    /**
     * Shrunk to a few pixels and scaled up again with filtering, which the launcher's ImageView continues: a blur
     * of the surah's colours, as a glass card over its cover, with no blur the launcher would have to run.
     */
    val blurred: Bitmap by lazy { image.scale(BLUR_PIXELS, BLUR_PIXELS).scale(BLURRED_PIXELS, BLURRED_PIXELS) }

    private companion object {
        /** The corners of the cover in a card: 16dp of a cover about 200dp across, as the listening screen rounds it. */
        const val CORNER_FRACTION = 0.08f
        const val BLUR_PIXELS = 6
        const val BLURRED_PIXELS = 48
    }
}

private fun Bitmap.rounded(radius: Float): Bitmap {
    val output = createBitmap(width, height)
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(this@rounded, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
    Canvas(output).drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint)
    return output
}
