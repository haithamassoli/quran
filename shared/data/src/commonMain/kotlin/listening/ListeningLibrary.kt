package com.haithamassoli.aywabayan.data.listening

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.practice.AyahSpan
import com.haithamassoli.aywabayan.core.practice.RecitationAudio
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.practice.recitationUrl
import com.haithamassoli.aywabayan.core.practice.surahUrl
import com.haithamassoli.aywabayan.core.practice.timingUrl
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

/**
 * A stretch of one recording: [source] is a local path or an HTTPS address, played from [start] to [end] in
 * milliseconds, or to the end of the file when [end] is null.
 */
data class RecitationClip(
    val source: String,
    val start: Long = 0,
    val end: Long? = null,
)

interface ListeningLibrary {
    suspend fun restore(): ListeningPreferences

    suspend fun save(preferences: ListeningPreferences)

    /** How many ayahs of this reciter play without a connection. */
    suspend fun downloaded(reciter: String): Int

    /**
     * The reciters with a folder of their own on the device, from one listing. Only they can have downloads, so an
     * inventory counts those alone instead of listing a missing folder for each of the 57 reciters.
     */
    suspend fun reciterFolders(): Set<String>

    /**
     * The bytes the reciter's downloaded recordings take on the device, those of a partial download included: what
     * [remove] frees. The timings and the recent clips are left out, as [remove] keeps them, and so is a file still
     * being written: a cancelled download deletes it as it stops, after the figure would have been taken.
     */
    suspend fun bytes(reciter: String): Long

    suspend fun remove(reciter: String)

    /** [progress] counts ayahs, the same for a reciter with a file per ayah and one with a file per surah. */
    suspend fun download(
        reciter: String,
        progress: suspend (Int) -> Unit,
    )

    /**
     * The ayah, ready to start at once: a file per ayah is fetched to the device first, and a surah file is streamed
     * unless it was downloaded.
     */
    suspend fun clip(
        reciter: String,
        key: AyahKey,
    ): RecitationClip

    /** The ayah without fetching its audio: from the device when it is there, from the network otherwise. */
    suspend fun stream(
        reciter: String,
        key: AyahKey,
    ): RecitationClip
}

/**
 * Persistent downloads are isolated from the bounded recent list. A partial download consists of ordinary
 * playable ayahs or surahs, so resuming after a restart only needs a directory listing, never a second progress
 * database. Each kind of recording keeps its own files: [AyahRecitations] one per ayah, [SurahRecitations] one per
 * surah with its timings.
 */
internal class DiskListeningLibrary(
    private val settings: DataStore<Preferences>,
    private val directory: suspend () -> String,
    fetch: suspend (String) -> ByteArray = ::fetchClip,
    fetchTiming: suspend (String) -> String = ::fetchText,
    fetchSurah: suspend (String, Path) -> Unit = ::fetchFile,
) : ListeningLibrary {
    private val disk = Mutex()
    private val root = suspend { directory().toPath() }
    private val ayahs = AyahRecitations(disk, root, fetch)
    private val surahs = SurahRecitations(disk, root, fetchTiming, fetchSurah)

    override suspend fun restore(): ListeningPreferences =
        try {
            settings.data.first()[LISTENING_PREFERENCES]?.let { Json.decodeFromString<ListeningPreferences>(it) }
                ?: ListeningPreferences()
        } catch (_: SerializationException) {
            ListeningPreferences()
        } catch (_: IOException) {
            ListeningPreferences()
        }

    override suspend fun save(preferences: ListeningPreferences) {
        settings.edit { it[LISTENING_PREFERENCES] = Json.encodeToString(preferences) }
    }

    override suspend fun downloaded(reciter: String): Int =
        withContext(Dispatchers.IO) {
            when (Reciters.require(reciter).audio) {
                is RecitationAudio.PerAyah -> ayahs.downloaded(reciter)
                is RecitationAudio.PerSurah -> surahs.downloaded(reciter)
            }
        }

    // Both kinds keep a reciter's recordings in root/<reciter id>; the other folders (recent clips, timings) match
    // no reciter. Only a missing root means nothing is downloaded: a root that cannot be listed throws, so the store
    // counts every reciter instead.
    override suspend fun reciterFolders(): Set<String> =
        withContext(Dispatchers.IO) {
            val root = root()
            if (!FileSystem.SYSTEM.exists(root)) return@withContext emptySet()
            FileSystem.SYSTEM.list(root).mapTo(mutableSetOf()) { it.name }
        }

    // Measured without the disk lock: a manager screen must not hold up playback while it walks thousands of files.
    // A file that vanishes or is replaced meanwhile only makes the figure a little stale until the next count.
    override suspend fun bytes(reciter: String): Long =
        withContext(Dispatchers.IO) {
            val folder = root() / Reciters.require(reciter).id
            FileSystem.SYSTEM.listOrNull(folder).orEmpty().filterNot { it.inFlight() }.sumOf { file ->
                runCatchingIo { FileSystem.SYSTEM.metadata(file).size } ?: 0L
            }
        }

    /** The timings stay: they are small, and streaming the surahs again needs them. */
    override suspend fun remove(reciter: String) =
        withContext(Dispatchers.IO) {
            disk.withLock { FileSystem.SYSTEM.deleteRecursively(root() / Reciters.require(reciter).id) }
        }

    override suspend fun download(
        reciter: String,
        progress: suspend (Int) -> Unit,
    ) = withContext(Dispatchers.IO) {
        when (val audio = Reciters.require(reciter).audio) {
            is RecitationAudio.PerAyah -> ayahs.download(reciter, progress)
            is RecitationAudio.PerSurah -> surahs.download(reciter, audio, progress)
        }
    }

    override suspend fun clip(
        reciter: String,
        key: AyahKey,
    ) = withContext(Dispatchers.IO) {
        when (val audio = Reciters.require(reciter).audio) {
            is RecitationAudio.PerAyah -> RecitationClip(ayahs.clip(reciter, key, pin = false))
            is RecitationAudio.PerSurah -> surahs.clip(reciter, audio, key)
        }
    }

    override suspend fun stream(
        reciter: String,
        key: AyahKey,
    ): RecitationClip =
        withContext(Dispatchers.IO) {
            when (val audio = Reciters.require(reciter).audio) {
                is RecitationAudio.PerAyah -> ayahs.stream(reciter, key)
                is RecitationAudio.PerSurah -> surahs.clip(reciter, audio, key)
            }
        }
}

/** Where [ListeningPreferences] are kept in the settings file; internal for the backup, which carries them. */
internal val LISTENING_PREFERENCES = stringPreferencesKey("listening")

/** A file a download is still writing ([writeAtomically], [fetchFile]): it is renamed or deleted when it ends. */
private fun Path.inFlight() = name == INCOMING || name.endsWith(PARTIAL_SUFFIX)

private const val INCOMING = "incoming.tmp"
internal const val PARTIAL_SUFFIX = ".part"

/** Writes through a temporary file, so a reader never finds half of one. */
internal fun FileSystem.writeAtomically(
    path: Path,
    bytes: ByteArray,
) {
    createDirectories(path.parent!!)
    val temp = path.parent!! / INCOMING
    try {
        write(temp) { write(bytes) }
        atomicMove(temp, path)
    } finally {
        delete(temp)
    }
}

/** A damaged copy on disk is fetched again rather than failing the ayah. */
internal inline fun <T> runCatchingIo(block: () -> T): T? =
    try {
        block()
    } catch (_: IOException) {
        null
    }
