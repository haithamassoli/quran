package com.haithamassoli.aywabayan.data.listening

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.practice.recitationUrl
import com.haithamassoli.aywabayan.core.practice.reciterIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath

@Serializable
data class ListeningPreferences(
    val surah: Int = 1,
    val positions: Map<Int, Int> = emptyMap(),
    val reciter: String = "",
    val background: String = "",
    /** In percent of the recorded pace. */
    val speed: Int = 100,
)

interface ListeningLibrary {
    suspend fun restore(): ListeningPreferences

    suspend fun save(preferences: ListeningPreferences)

    suspend fun downloaded(reciter: String): Int

    suspend fun remove(reciter: String)

    suspend fun download(
        reciter: String,
        progress: suspend (Int) -> Unit,
    )

    suspend fun clip(
        reciter: String,
        key: AyahKey,
    ): String
}

/**
 * Persistent downloads are isolated from the bounded recent list. A partial download consists of ordinary
 * playable ayahs, so resuming after a restart only needs a directory listing, never a second progress database.
 */
internal class DiskListeningLibrary(
    private val settings: DataStore<Preferences>,
    private val directory: suspend () -> String,
    private val fetch: suspend (String) -> ByteArray = ::fetchClip,
) : ListeningLibrary {
    private val files = FileSystem.SYSTEM
    private val disk = Mutex()
    private val preferenceKey = stringPreferencesKey("listening")
    private val recent = linkedSetOf<Path>()

    override suspend fun restore(): ListeningPreferences =
        try {
            settings.data.first()[preferenceKey]?.let { Json.decodeFromString<ListeningPreferences>(it) }
                ?: ListeningPreferences()
        } catch (_: SerializationException) {
            ListeningPreferences()
        } catch (_: IOException) {
            ListeningPreferences()
        }

    override suspend fun save(preferences: ListeningPreferences) {
        settings.edit { it[preferenceKey] = Json.encodeToString(preferences) }
    }

    override suspend fun downloaded(reciter: String): Int =
        withContext(Dispatchers.IO) {
            disk.withLock { recordings(reciter).size }
        }

    override suspend fun remove(reciter: String) =
        withContext(Dispatchers.IO) {
            disk.withLock { files.deleteRecursively(folder(reciter)) }
        }

    override suspend fun download(
        reciter: String,
        progress: suspend (Int) -> Unit,
    ) = withContext(Dispatchers.IO) {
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

    /** Fetch outside the disk lock so a full download never blocks playback on a slow connection. */
    override suspend fun clip(
        reciter: String,
        key: AyahKey,
    ) = clip(reciter, key, pin = false)

    private suspend fun clip(
        reciter: String,
        key: AyahKey,
        pin: Boolean,
    ): String =
        withContext(Dispatchers.IO) {
            val target = folder(reciter) / filename(key)
            val cached = target.parent!!.parent!! / "recent" / "$reciter-${filename(key)}"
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
                            write(target, files.read(cached) { readByteArray() })
                            target
                        }

                        else -> {
                            cached.also { remember(it) }
                        }
                    }
                }
            if (existing != null) return@withContext existing.toString()
            val audio = fetch(recitationUrl(reciter, key.surah, key.ayah))
            currentCoroutineContext().ensureActive()
            disk.withLock {
                val path = if (pin) target else cached
                if (!files.exists(path)) write(path, audio)
                if (!pin) remember(path)
                path.toString()
            }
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

    private fun write(
        path: Path,
        audio: ByteArray,
    ) {
        files.createDirectories(path.parent!!)
        val temp = path.parent!! / "incoming.tmp"
        try {
            files.write(temp) { write(audio) }
            files.atomicMove(temp, path)
        } finally {
            files.delete(temp)
        }
    }

    private suspend fun recordings(reciter: String): Set<String> =
        files.listOrNull(folder(reciter)).orEmpty().mapNotNullTo(mutableSetOf()) {
            it.name.takeIf { name -> name.endsWith(".mp3") }
        }

    private suspend fun folder(reciter: String): Path {
        require(reciter in reciterIds())
        return directory().toPath() / reciter
    }

    private companion object {
        const val RECENT_LIMIT = 100
    }
}

private fun filename(key: AyahKey) = "${key.surah}-${key.ayah}.mp3"
