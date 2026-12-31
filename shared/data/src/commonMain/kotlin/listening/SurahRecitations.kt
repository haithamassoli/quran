package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.practice.AyahSpan
import com.haithamassoli.aywabayan.core.practice.RecitationAudio
import com.haithamassoli.aywabayan.core.practice.surahUrl
import com.haithamassoli.aywabayan.core.practice.timedAyahs
import com.haithamassoli.aywabayan.core.practice.timingUrl
import com.haithamassoli.aywabayan.data.study.discardDownload
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.FileSystem
import okio.Path
import kotlin.math.absoluteValue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Reciters with one file per surah, cut at each ayah by its timings. A surah file plays offline only with its
 * timings, which are kept apart from it in `timing/`: they are small, and streaming needs them too, so removing a
 * download keeps them. A surah counts as downloaded once both are on the device.
 *
 * What there is of a surah whose download was cut waits beside them to be gone on with ([fetchFile]). It goes with a
 * deletion, and [KEPT] after its last byte arrived.
 */
internal class SurahRecitations(
    private val disk: Mutex,
    private val root: suspend () -> Path,
    private val fetchTiming: suspend (String) -> String,
    private val fetchSurah: suspend (String, Path, suspend (Float) -> Unit) -> Unit,
) {
    private val files = FileSystem.SYSTEM
    private val timings = mutableMapOf<Pair<String, Int>, List<AyahSpan>>()

    /** One download at a time for each surah file: two would write into the same partial file. */
    private val writers = mutableMapOf<Path, Mutex>()

    /** Counted in ayahs, like a download of a reciter with a file per ayah. */
    suspend fun downloaded(reciter: String): Map<Int, Int> = disk.withLock { saved(reciter).associateWith(::ayahCount) }

    /** The timings come first: a surah file on the device always has them beside it. */
    suspend fun download(
        reciter: String,
        audio: RecitationAudio.PerSurah,
        surah: Int,
        progress: suspend (SurahProgress) -> Unit,
    ) {
        val file = file(reciter, surah)
        spans(reciter, audio, surah)
        disk.withLock { writers.getOrPut(file) { Mutex() } }.withLock {
            if (!disk.withLock { files.exists(file) }) {
                fetchSurah(surahUrl(audio, surah), file) { progress(SurahProgress(0, it)) }
            }
        }
        progress(SurahProgress(ayahCount(surah), 1f))
    }

    /** The timings stay, as they do when the whole recitation is removed. */
    suspend fun remove(
        reciter: String,
        surah: Int,
    ) = disk.withLock {
        val file = file(reciter, surah)
        files.delete(file)
        discardDownload(partialOf(file))
    }

    /** The ayah's stretch of its surah: from the downloaded file, or streamed. */
    suspend fun clip(
        reciter: String,
        audio: RecitationAudio.PerSurah,
        key: AyahKey,
    ): RecitationClip {
        val span = spans(reciter, audio, key.surah)[key.ayah - 1]
        val file = file(reciter, key.surah)
        val local = disk.withLock { file.takeIf { files.exists(it) } }
        return RecitationClip(local?.toString() ?: surahUrl(audio, key.surah), span.start, span.end)
    }

    /** The timings of one surah file: kept in memory for the surahs in use, on disk for good, else fetched. */
    private suspend fun spans(
        reciter: String,
        audio: RecitationAudio.PerSurah,
        surah: Int,
    ): List<AyahSpan> {
        disk.withLock { timings[reciter to surah] }?.let { return it }
        val ayahs = ayahCount(surah)
        val openings = timedAyahs(audio, surah) ?: (1..ayahs).toList()

        fun parse(text: String) = parseTiming(audio.timing, text, ayahs, openings)
        val path = root() / TIMING / reciter / "$surah.json"
        val saved = disk.withLock { if (files.exists(path)) files.read(path) { readUtf8() } else null }
        val spans =
            saved?.let { runCatchingIo { parse(it) } }
                ?: fetchTiming(timingUrl(audio, surah)).let { text ->
                    parse(text).also {
                        disk.withLock { files.writeAtomically(path, text.encodeToByteArray()) }
                    }
                }
        disk.withLock {
            timings[reciter to surah] = spans
            while (timings.size > TIMINGS_IN_MEMORY) timings.remove(timings.keys.first())
        }
        return spans
    }

    private suspend fun file(
        reciter: String,
        surah: Int,
    ) = root() / reciter / "$surah.mp3"

    /**
     * The surahs whose file and timings are both on the device. Call it holding [disk].
     *
     * It also clears away the partial files nobody came back for: every launch and every download counts first, and
     * the listing is at hand.
     */
    private suspend fun saved(reciter: String): Set<Int> {
        val timed = files.listOrNull(root() / TIMING / reciter).orEmpty().mapTo(mutableSetOf()) { it.name }
        val present = files.listOrNull(root() / reciter).orEmpty()
        present.filter { it.name.endsWith(PARTIAL_SUFFIX) && it.isForgotten() }.forEach(::discardDownload)
        return present.mapNotNullTo(mutableSetOf()) { file ->
            file.name
                .takeIf { it.endsWith(".mp3") }
                ?.removeSuffix(".mp3")
                ?.toIntOrNull()
                ?.takeIf { "$it.json" in timed }
        }
    }

    /** In either direction: a clock set back must not keep it for years. */
    private fun Path.isForgotten(): Boolean {
        val written = runCatchingIo { files.metadata(this).lastModifiedAtMillis } ?: return false
        return (Clock.System.now().toEpochMilliseconds() - written).absoluteValue > KEPT.inWholeMilliseconds
    }

    private companion object {
        val KEPT = 7.days
        const val TIMING = "timing"
        const val TIMINGS_IN_MEMORY = 4
    }
}

internal fun ayahCount(surah: Int) = Surahs.all[surah - 1].ayahCount
