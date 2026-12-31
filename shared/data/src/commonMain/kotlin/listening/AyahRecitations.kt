package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.recitationUrl
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.FileSystem
import okio.Path

/**
 * Reciters with one file per ayah. A downloaded ayah lives in the reciter's folder; one heard while streaming lives
 * in a shared folder of the [RECENT_LIMIT] last ones, so playback can start an ayah at once without a download.
 * Fetches happen outside the [disk] lock, so a full download never blocks playback on a slow connection.
 */
internal class AyahRecitations(
    private val disk: Mutex,
    private val root: suspend () -> Path,
    private val fetch: suspend (String, (suspend (ArrivingAudio) -> Unit)?) -> ByteArray,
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
        for (ayah in 1..ayahs) {
            currentCoroutineContext().ensureActive()
            // One already in the folder is only looked up.
            clip(reciter, AyahKey(surah, ayah), pin = true)
            progress(SurahProgress(ayah, ayah.toFloat() / ayahs))
        }
    }

    suspend fun remove(
        reciter: String,
        surah: Int,
    ) = disk.withLock {
        for (ayah in 1..ayahCount(surah)) files.delete(root() / reciter / filename(AyahKey(surah, ayah)))
    }

    /**
     * The ayah's file on the device, fetched first when needed; [pin] keeps it as part of a download. [onArriving] is
     * given an ayah that is fetched as soon as it can be heard, with the file it will be in.
     */
    suspend fun clip(
        reciter: String,
        key: AyahKey,
        pin: Boolean,
        onArriving: (suspend (String, ArrivingAudio) -> Unit)? = null,
    ): String {
        val target = root() / reciter / filename(key)
        val cached = root() / RECENT / "$reciter-${filename(key)}"
        val existing =
            disk.withLock {
                when {
                    files.exists(target) -> {
                        target
                    }

                    !files.exists(cached) -> {
                        null
                    }

                    pin -> {
                        // Keep the path stable for a player that may still be opening it.
                        files.writeAtomically(target, files.read(cached) { readByteArray() })
                        target
                    }

                    else -> {
                        cached.also { remember(it) }
                    }
                }
            }
        if (existing != null) return existing.toString()
        val path = if (pin) target else cached
        val hear: (suspend (ArrivingAudio) -> Unit)? = onArriving?.let { tell -> { tell(path.toString(), it) } }
        val audio = fetch(recitationUrl(reciter, key.surah, key.ayah), hear)
        currentCoroutineContext().ensureActive()
        return disk.withLock {
            if (!files.exists(path)) files.writeAtomically(path, audio)
            if (!pin) remember(path)
            path.toString()
        }
    }

    /** The ayah without fetching it: its file when the device has one, its address otherwise. */
    suspend fun stream(
        reciter: String,
        key: AyahKey,
    ): RecitationClip {
        val target = root() / reciter / filename(key)
        val cached = root() / RECENT / "$reciter-${filename(key)}"
        val local =
            disk.withLock {
                when {
                    files.exists(target) -> target
                    files.exists(cached) -> cached.also { remember(it) }
                    else -> null
                }
            }
        return RecitationClip(local?.toString() ?: recitationUrl(reciter, key.surah, key.ayah))
    }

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
