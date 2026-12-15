package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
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
    private val fetch: suspend (String) -> ByteArray,
) {
    private val files = FileSystem.SYSTEM
    private val recent = linkedSetOf<Path>()

    suspend fun downloaded(reciter: String): Int = disk.withLock { recordings(reciter).size }

    suspend fun download(
        reciter: String,
        progress: suspend (Int) -> Unit,
    ) {
        val saved = disk.withLock { recordings(reciter) }
        var count = saved.size
        progress(count)
        for (surah in Surahs.all) {
            for (ayah in 1..surah.ayahCount) {
                currentCoroutineContext().ensureActive()
                val key = AyahKey(surah.number, ayah)
                if (filename(key) !in saved) {
                    clip(reciter, key, pin = true)
                    progress(++count)
                }
            }
        }
    }

    /** The ayah's file on the device, fetched first when needed; [pin] keeps it as part of a download. */
    suspend fun clip(
        reciter: String,
        key: AyahKey,
        pin: Boolean,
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
        val audio = fetch(recitationUrl(reciter, key.surah, key.ayah))
        currentCoroutineContext().ensureActive()
        return disk.withLock {
            val path = if (pin) target else cached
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

    private suspend fun recordings(reciter: String): Set<String> =
        files.listOrNull(root() / reciter).orEmpty().mapNotNullTo(mutableSetOf()) {
            it.name.takeIf { name -> name.endsWith(".mp3") }
        }

    private companion object {
        const val RECENT = "recent"
        const val RECENT_LIMIT = 100
    }
}

private fun filename(key: AyahKey) = "${key.surah}-${key.ayah}.mp3"
