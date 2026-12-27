package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.car_downloads
import com.haithamassoli.aywabayan.ui.resources.car_none_downloaded
import com.haithamassoli.aywabayan.ui.resources.car_reciters
import com.haithamassoli.aywabayan.ui.resources.car_resume
import com.haithamassoli.aywabayan.ui.resources.car_resume_detail
import com.haithamassoli.aywabayan.ui.resources.listening_download_complete
import com.haithamassoli.aywabayan.ui.resources.listening_now
import com.haithamassoli.aywabayan.ui.resources.listening_stopped_at
import com.haithamassoli.aywabayan.ui.resources.listening_surahs_title
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.mp.KoinPlatform

/**
 * Android Auto's and CarPlay's way into the recitation, beside the widgets' [RecitationRemote]: the lists of
 * [CarFolder] and the rows to play. A car may open the app's lists before any screen of the app was shown, in a
 * process that just started: every call waits for the controller to restore where the reader left off.
 *
 * Call from the main thread.
 */
object CarListening {
    private val controller get() = KoinPlatform.getKoin().get<ListeningController>()
    private var labels: CarLabels? = null

    /** The rows of [folder]; none for an identifier that names no folder. */
    suspend fun items(folder: String): List<CarItem> {
        val controller = controller
        val state = controller.state.first { it.ready }
        return carItems(folder, state, controller.rememberedAyahs(), labels())
    }

    /** The row [id] names, or null if none does. */
    suspend fun item(id: String): CarItem? = CarChoice.of(id)?.let { item(it) }

    internal suspend fun item(choice: CarChoice): CarItem {
        val controller = controller
        val state = controller.state.first { it.ready }
        return carItem(choice, state, controller.rememberedAyahs(), labels())
    }

    /** Recites what the row [id] names. False when it names nothing, and nothing changes. */
    suspend fun choose(id: String): Boolean {
        val choice = CarChoice.of(id) ?: return false
        play(choice)
        return true
    }

    /**
     * Recites what a spoken request names, see [carSearch]: «شغّل سورة يس على آي وبيان» said to the Assistant, which
     * hands it to the app rather than to a car's session. False when it names nothing, and nothing changes.
     */
    suspend fun playSpoken(query: String): Boolean {
        val choice = carSearch(query) ?: return false
        play(choice)
        return true
    }

    /** The row a spoken request names, see [carSearch], without playing it. */
    internal suspend fun search(query: String): CarItem? = carSearch(query)?.let { item(it) }

    /** The surahs, then the voices, whose names hold [query]: what a car shows for words typed into its search. */
    internal suspend fun searchItems(query: String): List<CarItem> = carMatches(query).map { item(it) }

    /** What CarPlay says in place of a folder with no rows: the downloads, before any. */
    suspend fun emptyText(folder: String): String? =
        if (folder == CarFolder.DOWNLOADS) getString(Res.string.car_none_downloaded) else null

    internal suspend fun play(choice: CarChoice) {
        val controller = controller
        controller.state.first { it.ready }
        controller.choose(choice)
    }

    /**
     * Calls [onChange] whenever the lists would read differently: another surah or voice, the voice starting or
     * stopping, a download completed or removed. Not at each ayah, which would redraw a car's list every few
     * seconds. Cancel the returned watch when the car disconnects.
     */
    fun watch(onChange: () -> Unit): CarWatch =
        controller.watch(
            { state ->
                val offline = state.downloads.filterValues { it.complete }.keys
                listOf(state.ready, state.key.surah, state.reciter, state.excerpt?.excerpt, state.playing, offline)
            },
        ) { onChange() }

    private suspend fun labels(): CarLabels =
        labels ?: run {
            val ayahs =
                Surahs.all.map { it.ayahCount }.distinct().associateWith {
                    getString(ayahsWords.of(it), it.toArabicIndicDigits())
                }
            val resumeDetail = getString(Res.string.car_resume_detail)
            val now = getString(Res.string.listening_now)
            val stoppedAt = getString(Res.string.listening_stopped_at)
            CarLabels(
                surahs = getString(Res.string.listening_surahs_title),
                reciters = getString(Res.string.car_reciters),
                downloads = getString(Res.string.car_downloads),
                resume = getString(Res.string.car_resume),
                offline = getString(Res.string.listening_download_complete),
                resumeDetail = { surah, ayah, reciter -> resumeDetail.formatted(surah, ayah, reciter) },
                now = { now.formatted(it) },
                stoppedAt = { stoppedAt.formatted(it) },
                ayahs = { ayahs.getValue(it) },
            ).also { labels = it }
        }
}

/** A running [CarListening.watch] or [CarFailures.watch]. */
class CarWatch internal constructor(
    private val job: Job,
) {
    fun cancel() = job.cancel()
}

/** Calls [onChange] with what [read] takes from the state each time that changes, and not with what it is now. */
internal fun <T> ListeningController.watch(
    read: (ListeningState) -> T,
    onChange: (T) -> Unit,
): CarWatch =
    CarWatch(
        MainScope().launch {
            state
                .map { read(it) }
                .distinctUntilChanged()
                .drop(1)
                .collect { onChange(it) }
        },
    )

internal fun ListeningController.choose(choice: CarChoice) {
    val current = state.value
    when (choice) {
        CarChoice.Resume -> play()
        is CarChoice.Surah -> choose(Reciters.forSurah(choice.number, current.reciter), choice.number)
        is CarChoice.Voice -> chooseVoice(choice.reciter)
    }
}

/** Fills the positional arguments («%1$s») of a resource string read without them. */
private fun String.formatted(vararg args: String): String =
    args.foldIndexed(this) { index, text, arg -> text.replace("%${index + 1}\$s", arg) }
