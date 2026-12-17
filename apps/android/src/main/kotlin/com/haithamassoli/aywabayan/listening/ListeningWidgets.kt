package com.haithamassoli.aywabayan.listening

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.content.edit
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.listening.ListeningLink
import com.haithamassoli.aywabayan.ui.listening.RecitationCommand
import com.haithamassoli.aywabayan.ui.listening.RecitationRemote
import com.haithamassoli.aywabayan.ui.listening.RecitationSnapshot
import com.haithamassoli.aywabayan.ui.listening.RecitationWidgetHost
import org.koin.core.context.GlobalContext
import java.io.File
import java.io.IOException

/** «غلاف»: the cover with the play button, 2×2. */
internal class CoverWidget : ListeningWidget()

/** «شريط»: the cover, the titles, the progress and the three buttons, 4×2. */
internal class BarWidget : ListeningWidget()

/** «مسرح»: the cover large, the ayah count and the three buttons, 4×4. */
internal class StageWidget : ListeningWidget()

/** Placed, resized or restored by the launcher: draw what is known, live if this process is reciting. */
internal abstract class ListeningWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        GlobalContext.get().get<AndroidListeningWidgets>().refresh()
    }
}

internal const val OPEN_LISTENING = "com.haithamassoli.aywabayan.OPEN_LISTENING"

internal fun Intent.openListeningIfRequested() {
    if (action == OPEN_LISTENING) ListeningLink.open()
}

/**
 * Keeps the three player widgets in step with what the shared listening controller reports;
 * [ListeningWidgetViews] draws them.
 *
 * The launcher keeps a widget's last views after the process ends, and a recitation ends with its process, so what
 * this process did not hear from its own controller is drawn paused: the last snapshot and cover are kept on disk
 * for that, and [refresh] runs at every process start. The widget's play and pause are separate commands, so a stale
 * pause button never starts a recitation (see [RecitationCommand]).
 */
internal class AndroidListeningWidgets(
    private val context: Context,
) : RecitationWidgetHost {
    private val saved = context.getSharedPreferences("listening_widget", Context.MODE_PRIVATE)
    private val coverFile = File(context.filesDir, "listening-widget-cover.png")
    private val views = ListeningWidgetViews(context)

    /** What this process's controller reported: a recitation it plays now. */
    private var live: RecitationSnapshot? = null
    private var cover: WidgetCover? = null

    override fun show(snapshot: RecitationSnapshot) {
        live = snapshot
        save(snapshot)
        render()
    }

    override fun showArtwork(
        surah: Int,
        artwork: Bitmap,
    ) {
        cover = WidgetCover(surah, artwork)
        try {
            coverFile.outputStream().use { artwork.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
            saved.edit { putInt(COVER_SURAH, surah) }
        } catch (_: IOException) {
            // Only a later process start loses it: the cover is drawn again with the next recitation.
        }
        render()
    }

    /** At process start and from the launcher. A widget placed before any recitation asks the controller for one. */
    fun refresh() {
        if (ids().isEmpty()) return
        if (live == null && restore() == null) RecitationRemote.start()
        render()
    }

    private fun ids(): List<Pair<Int, IntArray>> {
        val manager = AppWidgetManager.getInstance(context)
        return listOf(
            R.layout.widget_listening_cover to CoverWidget::class.java,
            R.layout.widget_listening_bar to BarWidget::class.java,
            R.layout.widget_listening_stage to StageWidget::class.java,
        ).map { (layout, provider) -> layout to manager.getAppWidgetIds(ComponentName(context, provider)) }
            .filter { it.second.isNotEmpty() }
    }

    private fun render() {
        val snapshot = live ?: restore()?.copy(playing = false)
        val cover = snapshot?.let { coverOf(it.surah) }
        val manager = AppWidgetManager.getInstance(context)
        for ((layout, ids) in ids()) manager.updateAppWidget(ids, views.of(layout, snapshot, cover))
    }

    /** The cover in memory, or the one on disk after a process start; none if it shows another surah. */
    private fun coverOf(surah: Int): WidgetCover? {
        val known = cover?.takeIf { it.surah == surah }
        if (known != null || saved.getInt(COVER_SURAH, 0) != surah) return known
        return BitmapFactory.decodeFile(coverFile.path)?.let { WidgetCover(surah, it) }?.also { cover = it }
    }

    private fun save(snapshot: RecitationSnapshot) =
        saved.edit {
            putInt(SURAH, snapshot.surah)
            putInt(AYAH, snapshot.ayah)
            putInt(COUNT, snapshot.ayahCount)
            putString(NAME, snapshot.surahName)
            putString(RECITER, snapshot.reciter)
            putBoolean(FAILED, snapshot.failed)
        }

    private fun restore(): RecitationSnapshot? {
        val surah = saved.getInt(SURAH, 0).takeIf { it > 0 } ?: return null
        return RecitationSnapshot(
            surah = surah,
            ayah = saved.getInt(AYAH, 1),
            ayahCount = saved.getInt(COUNT, 1),
            surahName = saved.getString(NAME, null).orEmpty(),
            reciter = saved.getString(RECITER, null).orEmpty(),
            playing = false,
            failed = saved.getBoolean(FAILED, false),
        )
    }

    private companion object {
        const val PNG_QUALITY = 100
        const val SURAH = "surah"
        const val AYAH = "ayah"
        const val COUNT = "count"
        const val NAME = "name"
        const val RECITER = "reciter"
        const val FAILED = "failed"
        const val COVER_SURAH = "cover"
    }
}
