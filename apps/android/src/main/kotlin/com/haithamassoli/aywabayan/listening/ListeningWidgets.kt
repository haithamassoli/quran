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
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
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
import com.haithamassoli.aywabayan.widgets.provider
import com.haithamassoli.aywabayan.widgets.update
import org.koin.core.context.GlobalContext
import java.io.File
import java.io.FileOutputStream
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

internal val PLAYERS = setOf(HomeWidget.LISTENING_COVER, HomeWidget.LISTENING_BAR, HomeWidget.LISTENING_STAGE)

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
 * With no widget placed, the main thread does no more with the disk than to look once whether the cover is there: it is
 * written by [disk], and read back only for a widget to draw.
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

    /** Which cover the disk holds, or will once [disk] has written the newest: the record itself is behind until then. */
    private var stored: CoverRecord? = null

    override fun show(snapshot: RecitationSnapshot) {
        live = snapshot
        save(snapshot)
        render()
    }

    override fun hasArtwork(
        surah: Int,
        design: Int,
    ): Boolean {
        // The first question comes at the process start, before any cover was written.
        val kept = stored ?: coverOnDisk()?.also { stored = it }
        return kept == CoverRecord(surah, design)
    }

    /**
     * Which cover the file holds. None when it is not as long as the one the record tells of: a phone that lost its
     * power may have kept the record without the file, or with the file before it. A record that names no length, from an
     * earlier version of the app, is believed.
     */
    private fun coverOnDisk(): CoverRecord? {
        val bytes = coverFile.length()
        return CoverRecord(saved.getInt(COVER_SURAH, 0), saved.getInt(COVER_DESIGN, 0))
            .takeIf { saved.getLong(COVER_BYTES, bytes) == bytes }
    }

    override fun showArtwork(
        surah: Int,
        artwork: Bitmap,
        png: ByteArray,
        design: Int,
    ) {
        cover = WidgetCover(surah, artwork)
        val record = CoverRecord(surah, design)
        stored = record
        unsaved.set(SavedCover(record, png))
        disk.execute { unsaved.getAndSet(null)?.let(::store) }
        render()
    }

    /**
     * Keeps the cover for a later process start. The surah is recorded only once its file is whole, and forgotten
     * before the file changes, so a crash at any step leaves no cover rather than another surah's: [coverOf] trusts
     * the record.
     */
    private fun store(new: SavedCover) {
        val partial = File(coverFile.path + ".part")
        try {
            saved.edit(commit = true) { remove(COVER_SURAH) }
            FileOutputStream(partial).use {
                it.write(new.png)
                // The record is synced as well, and must not be there before what it tells of.
                it.fd.sync()
            }
            // With [coverOf]'s read: a check that saw the old record must not decode the new file. Only the rename
            // and an in-memory record are held, so the main thread waits no longer than a rename; the record reaches
            // the disk after the file, as a crash needs.
            synchronized(coverLock) {
                if (!partial.renameTo(coverFile)) throw IOException("Could not replace the widget cover")
                saved.edit {
                    putInt(COVER_SURAH, new.record.surah)
                    putInt(COVER_DESIGN, new.record.design)
                    putLong(COVER_BYTES, new.png.size.toLong())
                }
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

    /** The widgets of each kind that is placed. */
    private fun ids(): Map<HomeWidget, IntArray> {
        val manager = AppWidgetManager.getInstance(context)
        return PLAYERS
            .associateWith { manager.getAppWidgetIds(ComponentName(context, it.provider)) }
            .filterValues { it.isNotEmpty() }
    }

    /** What is known already, on the main thread: unlike [refresh] it asks the controller for nothing. */
    fun render() {
        // Before the cover: decoding it from disk is wasted without a widget to draw it.
        val placed = ids()
        if (placed.isEmpty()) return
        val snapshot = live ?: restore()
        val cover = snapshot?.let { coverOf(it.surah) }
        val manager = AppWidgetManager.getInstance(context)
        for ((widget, ids) in placed) {
            val (layout, usual) =
                when (widget) {
                    HomeWidget.LISTENING_COVER -> R.layout.widget_listening_cover to TWO_CELLS
                    HomeWidget.LISTENING_STAGE -> R.layout.widget_listening_stage to STAGE_CELLS
                    else -> R.layout.widget_listening_bar to FOUR_CELLS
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
                if (coverOnDisk()?.surah == surah) BitmapFactory.decodeFile(coverFile.path) else null
            }
        return decoded?.let { WidgetCover(surah, it) }?.also { cover = it }
    }

    private fun save(snapshot: RecitationSnapshot) =
        saved.edit {
            putInt(SURAH, snapshot.surah)
            putInt(AYAH, snapshot.ayah)
            putInt(COUNT, snapshot.ayahCount)
            putFloat(PROGRESS, snapshot.progress)
            putString(NAME, snapshot.surahName)
            putString(RECITER, snapshot.reciter)
            putBoolean(FAILED, snapshot.failed)
            putBoolean(PREVIOUS, snapshot.hasPrevious)
            putBoolean(NEXT, snapshot.hasNext)
        }

    private fun restore(): RecitationSnapshot? {
        val surah = saved.getInt(SURAH, 0).takeIf { it > 0 } ?: return null
        val ayah = saved.getInt(AYAH, 1)
        val count = saved.getInt(COUNT, 1)
        // Versions up to 1.5.0 kept neither the progress nor the steps, and told them from the rest.
        val shuffled = saved.getBoolean(SHUFFLED, false)
        return RecitationSnapshot(
            surah = surah,
            ayah = ayah,
            ayahCount = count,
            progress = saved.getFloat(PROGRESS, if (count <= 1) 1f else (ayah - 1f) / (count - 1)),
            surahName = saved.getString(NAME, null).orEmpty(),
            reciter = saved.getString(RECITER, null).orEmpty(),
            playing = false,
            failed = saved.getBoolean(FAILED, false),
            hasPrevious = saved.getBoolean(PREVIOUS, shuffled || surah > 1),
            hasNext = saved.getBoolean(NEXT, shuffled || surah < TOTAL_SURAHS),
        )
    }

    private class SavedCover(
        val record: CoverRecord,
        val png: ByteArray,
    )

    private data class CoverRecord(
        val surah: Int,
        val design: Int,
    )

    private companion object {
        const val SURAH = "surah"
        const val AYAH = "ayah"
        const val COUNT = "count"
        const val NAME = "name"
        const val RECITER = "reciter"
        const val FAILED = "failed"
        const val PROGRESS = "progress"
        const val PREVIOUS = "previous"
        const val NEXT = "next"
        const val SHUFFLED = "shuffled"
        const val COVER_SURAH = "cover"
        const val COVER_DESIGN = "coverDesign"
        const val COVER_BYTES = "coverBytes"
    }
}
