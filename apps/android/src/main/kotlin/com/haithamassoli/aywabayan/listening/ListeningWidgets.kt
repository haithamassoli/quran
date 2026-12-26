package com.haithamassoli.aywabayan.listening

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.core.content.edit
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.listening.ListeningLink
import com.haithamassoli.aywabayan.ui.listening.RecitationCommand
import com.haithamassoli.aywabayan.ui.listening.RecitationRemote
import com.haithamassoli.aywabayan.ui.listening.RecitationSnapshot
import com.haithamassoli.aywabayan.ui.listening.RecitationWidgetHost
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import com.haithamassoli.aywabayan.widgets.FOUR_CELLS
import com.haithamassoli.aywabayan.widgets.STAGE_CELLS
import com.haithamassoli.aywabayan.widgets.TWO_CELLS
import com.haithamassoli.aywabayan.widgets.update
import org.koin.core.context.GlobalContext
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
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
 *
 * Nothing here touches the disk on the main thread when no widget is placed: the cover is written by [disk], and
 * read back only for a widget to draw.
 */
internal class AndroidListeningWidgets(
    private val context: Context,
) : RecitationWidgetHost {
    private val saved = context.getSharedPreferences("listening_widget", Context.MODE_PRIVATE)
    private val coverFile = File(context.filesDir, "listening-widget-cover.png")
    private val views = ListeningWidgetViews(context)

    /** One thread, so the covers reach the disk in the order they were drawn; named for traces. */
    private val disk = Executors.newSingleThreadExecutor { Thread(it, "widget-cover-disk") }

    /**
     * The newest cover still to write. Each [showArtwork] replaces it and queues a write, and a write takes it, so
     * covers drawn faster than the disk keeps up skip straight to the last one instead of all being written.
     */
    private val unsaved = AtomicReference<SavedCover?>()

    /** Pairs the cover's file with its surah record between the disk thread and [coverOf]. */
    private val coverLock = Any()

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
        png: ByteArray,
    ) {
        cover = WidgetCover(surah, artwork)
        unsaved.set(SavedCover(surah, png))
        disk.execute { unsaved.getAndSet(null)?.let { store(it.surah, it.png) } }
        render()
    }

    /**
     * Keeps the cover for a later process start. The surah is recorded only once its file is whole, and forgotten
     * before the file changes, so a crash at any step leaves no cover rather than another surah's: [coverOf] trusts
     * the record.
     */
    private fun store(
        surah: Int,
        png: ByteArray,
    ) {
        val partial = File(coverFile.path + ".part")
        try {
            saved.edit(commit = true) { remove(COVER_SURAH) }
            partial.writeBytes(png)
            // With [coverOf]'s read: a check that saw the old record must not decode the new file. Only the rename
            // and an in-memory record are held, so the main thread waits no longer than a rename; the record reaches
            // the disk after the file, as a crash needs.
            synchronized(coverLock) {
                if (!partial.renameTo(coverFile)) throw IOException("Could not replace the widget cover")
                saved.edit { putInt(COVER_SURAH, surah) }
            }
        } catch (_: IOException) {
            // Only a later process start loses it: the cover is drawn again with the next recitation.
            partial.delete()
        }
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

    /** What is known already, on the main thread: unlike [refresh] it asks the controller for nothing. */
    fun render() {
        // Before the cover: decoding it from disk is wasted without a widget to draw it.
        val placed = ids()
        if (placed.isEmpty()) return
        val snapshot = live ?: restore()
        val cover = snapshot?.let { coverOf(it.surah) }
        val manager = AppWidgetManager.getInstance(context)
        for ((layout, ids) in placed) {
            val (widget, usual) =
                when (layout) {
                    R.layout.widget_listening_cover -> HomeWidget.LISTENING_COVER to TWO_CELLS
                    R.layout.widget_listening_stage -> HomeWidget.LISTENING_STAGE to STAGE_CELLS
                    else -> HomeWidget.LISTENING_BAR to FOUR_CELLS
                }
            val western = WidgetLooks.western(widget)
            manager.update(ids, usual) { views.of(layout, it, snapshot, cover, western) }
        }
    }

    /** The cover in memory, or the one on disk after a process start; none if it shows another surah. */
    private fun coverOf(surah: Int): WidgetCover? {
        cover?.takeIf { it.surah == surah }?.let { return it }
        val decoded =
            synchronized(coverLock) {
                if (saved.getInt(COVER_SURAH, 0) == surah) BitmapFactory.decodeFile(coverFile.path) else null
            }
        return decoded?.let { WidgetCover(surah, it) }?.also { cover = it }
    }

    private fun save(snapshot: RecitationSnapshot) =
        saved.edit {
            putInt(SURAH, snapshot.surah)
            putInt(AYAH, snapshot.ayah)
            putInt(COUNT, snapshot.ayahCount)
            putString(NAME, snapshot.surahName)
            putString(RECITER, snapshot.reciter)
            putBoolean(FAILED, snapshot.failed)
            putBoolean(SHUFFLED, snapshot.shuffled)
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
            shuffled = saved.getBoolean(SHUFFLED, false),
        )
    }

    private class SavedCover(
        val surah: Int,
        val png: ByteArray,
    )

    private companion object {
        const val SURAH = "surah"
        const val AYAH = "ayah"
        const val COUNT = "count"
        const val NAME = "name"
        const val RECITER = "reciter"
        const val FAILED = "failed"
        const val SHUFFLED = "shuffled"
        const val COVER_SURAH = "cover"
    }
}
