package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.practice.AyahSpan
import com.haithamassoli.aywabayan.core.practice.RecitationAudio
import com.haithamassoli.aywabayan.core.practice.surahUrl
import com.haithamassoli.aywabayan.core.practice.timingUrl
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.FileSystem
import okio.Path

/**
 * Reciters with one file per surah, cut at each ayah by Wahy's timings. A surah file plays offline only with its
 * timings, which are kept apart from it in `timing/`: they are small, and streaming needs them too, so removing a
 * download keeps them. A surah counts as downloaded once both are on the device.
 */
internal class SurahRecitations(
    private val disk: Mutex,
    private val root: suspend () -> Path,
    private val fetchTiming: suspend (String) -> String,
    private val fetchSurah: suspend (String, Path) -> Unit,
) {
    private val files = FileSystem.SYSTEM
    private val timings = mutableMapOf<Pair<String, Int>, List<AyahSpan>>()

    /** Counted in ayahs, like a download of a reciter with a file per ayah. */
    suspend fun downloaded(reciter: String): Int = disk.withLock { saved(reciter).sumOf(::ayahCount) }

    /** The timings come first: a surah file on the device always has them beside it. */
    suspend fun download(
        reciter: String,
        audio: RecitationAudio.PerSurah,
        progress: suspend (Int) -> Unit,
    ) {
        val saved = disk.withLock { saved(reciter) }
        var count = saved.sumOf(::ayahCount)
        progress(count)
        for (surah in Surahs.all) {
            if (surah.number in saved) continue
            currentCoroutineContext().ensureActive()
            spans(reciter, audio, surah.number)
            fetchSurah(surahUrl(audio, surah.number), root() / reciter / "${surah.number}.mp3")
            count += surah.ayahCount
            progress(count)
        }
    }

    /** The ayah's stretch of its surah: from the downloaded file, or streamed. */
    suspend fun clip(
        reciter: String,
        audio: RecitationAudio.PerSurah,
        key: AyahKey,
    ): RecitationClip {
        val span = spans(reciter, audio, key.surah)[key.ayah - 1]
        val file = root() / reciter / "${key.surah}.mp3"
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
        val path = root() / TIMING / reciter / "$surah.json"
        val saved = disk.withLock { if (files.exists(path)) files.read(path) { readUtf8() } else null }
        val spans =
            saved?.let { runCatchingIo { parseTiming(audio.timing, it, ayahs) } }
                ?: fetchTiming(timingUrl(audio, surah)).let { text ->
                    parseTiming(audio.timing, text, ayahs).also {
                        disk.withLock { files.writeAtomically(path, text.encodeToByteArray()) }
                    }
                }
        disk.withLock {
            timings[reciter to surah] = spans
            while (timings.size > TIMINGS_IN_MEMORY) timings.remove(timings.keys.first())
        }
        return spans
    }

    /** The surahs whose file and timings are both on the device. Call it holding [disk]. */
    private suspend fun saved(reciter: String): Set<Int> {
        val timed = files.listOrNull(root() / TIMING / reciter).orEmpty().mapTo(mutableSetOf()) { it.name }
        return files.listOrNull(root() / reciter).orEmpty().mapNotNullTo(mutableSetOf()) { file ->
            file.name
                .takeIf { it.endsWith(".mp3") }
                ?.removeSuffix(".mp3")
                ?.toIntOrNull()
                ?.takeIf { "$it.json" in timed }
        }
    }

    private companion object {
        const val TIMING = "timing"
        const val TIMINGS_IN_MEMORY = 4
    }
}

private fun ayahCount(surah: Int) = Surahs.all[surah - 1].ayahCount
