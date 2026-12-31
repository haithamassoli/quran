package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.recitationUrl
import com.haithamassoli.aywabayan.data.network.SideBySide
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.FileSystem
import okio.Path

/**
 * Reciters with one file per ayah. A downloaded ayah lives in the reciter's folder; one heard while streaming lives
 * in a shared folder of the [RECENT_LIMIT] last ones, so playback can start an ayah at once without a download.
 * Fetches happen outside the [disk] lock, and those of a download wait for the one of an ayah to be heard, so a full
 * download never blocks playback on a slow connection.
 */
internal class AyahRecitations(
    private val disk: Mutex,
    private val root: suspend () -> Path,
    private val fetch: suspend (String, (suspend (ArrivingAudio) -> Unit)?) -> ByteArray,
    private val requests: SideBySide = SideBySide(),
) {
    private val files = FileSystem.SYSTEM
    private val recent = linkedSetOf<Path>()

    /** How many ayahs of each surah are in the reciter's folder, from one listing. */
    suspend fun downloaded(reciter: String): Map<Int, Int> =
        disk.withLock {
            files
                .listOrNull(root() / reciter)
                .orEmpty()
                .mapNotNull { keyOf(it.name) }
                .groupingBy { it.surah }
                .eachCount()
        }

    suspend fun download(
        reciter: String,
        surah: Int,
        progress: suspend (SurahProgress) -> Unit,
    ) {
        val ayahs = ayahCount(surah)
        val folder = root() / reciter
        val kept = disk.withLock { files.listOrNull(folder).orEmpty().mapTo(mutableSetOf()) { it.name } }
        val missing = (1..ayahs).map { AyahKey(surah, it) }.filter { filename(it) !in kept }
        var here = ayahs - missing.size

        suspend fun report() = progress(SurahProgress(here, here.toFloat() / ayahs))
        report()
        requests.download(
            items = missing,
            // The copy stays where it is, for a player that may still be opening it.
            find = { key -> disk.withLock { recentOf(reciter, key).takeIf(files::exists)?.let(::read) } },
            fetch = { key -> fetch(recitationUrl(reciter, key.surah, key.ayah), null) },
        ) { key, audio ->
            disk.withLock { files.writeAtomically(folder / filename(key), audio) }
            here++
            report()
        }
    }

    private fun read(path: Path) = files.read(path) { readByteArray() }

    suspend fun remove(
        reciter: String,
        surah: Int,
    ) = disk.withLock {
        for (ayah in 1..ayahCount(surah)) files.delete(root() / reciter / filename(AyahKey(surah, ayah)))
    }

    /**
     * The ayah's file on the device, fetched first when needed. [onArriving] is given an ayah that is fetched as soon
     * as it can be heard, with the file it will be in.
     */
    suspend fun clip(
        reciter: String,
        key: AyahKey,
        onArriving: (suspend (String, ArrivingAudio) -> Unit)? = null,
    ): String {
        local(reciter, key)?.let { return it.toString() }
        val path = recentOf(reciter, key)
        val hear: (suspend (ArrivingAudio) -> Unit)? = onArriving?.let { tell -> { tell(path.toString(), it) } }
        val audio = requests.ahead { fetch(recitationUrl(reciter, key.surah, key.ayah), hear) }
        currentCoroutineContext().ensureActive()
        return disk.withLock {
            if (!files.exists(path)) files.writeAtomically(path, audio)
            remember(path)
            path.toString()
        }
    }

    /** The ayah without fetching it: its file when the device has one, its address otherwise. */
    suspend fun stream(
        reciter: String,
        key: AyahKey,
    ): RecitationClip {
        val source = local(reciter, key)?.toString() ?: recitationUrl(reciter, key.surah, key.ayah)
        return RecitationClip(source)
    }

    /** The ayah's file, downloaded or heard not long ago, when the device has one. */
    private suspend fun local(
        reciter: String,
        key: AyahKey,
    ): Path? {
        val target = root() / reciter / filename(key)
        val cached = recentOf(reciter, key)
        return disk.withLock {
            when {
                files.exists(target) -> target
                files.exists(cached) -> cached.also { remember(it) }
                else -> null
            }
        }
    }

    private suspend fun recentOf(
        reciter: String,
        key: AyahKey,
    ): Path = root() / RECENT / "$reciter-${filename(key)}"

    private fun remember(path: Path) {
        if (recent.isEmpty()) {
            recent += files.list(path.parent!!).sortedBy { files.metadata(it).lastModifiedAtMillis }
        }
        recent.remove(path)
        recent.add(path)
        while (recent.size > RECENT_LIMIT) {
            val oldest = recent.first()
            files.delete(oldest)
            recent.remove(oldest)
        }
    }

    private companion object {
        const val RECENT = "recent"
        const val RECENT_LIMIT = 100
    }
}

private fun filename(key: AyahKey) = "${key.surah}-${key.ayah}$AUDIO_SUFFIX"

/** The ayah a file of a reciter's folder holds, or null for any other file. */
private fun keyOf(name: String): AyahKey? {
    val numbers = name.takeIf { it.endsWith(AUDIO_SUFFIX) }?.removeSuffix(AUDIO_SUFFIX)?.split('-')
    val surah = numbers?.getOrNull(0)?.toIntOrNull() ?: return null
    return numbers.getOrNull(1)?.toIntOrNull()?.let { AyahKey.of(surah, it) }
}

private const val AUDIO_SUFFIX = ".mp3"
