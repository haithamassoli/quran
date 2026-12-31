package com.haithamassoli.aywabayan.data.listening

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.practice.RecitationAudio
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.data.settings.readPreferences
import com.haithamassoli.aywabayan.data.settings.setAsideUnreadable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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
    /** The name of a [com.haithamassoli.aywabayan.core.listening.ListeningShuffle], or empty. */
    val shuffle: String = "",
    /** The ids starred in the lists of the voices, also those this version does not know. */
    val favoriteReciters: Set<String> = emptySet(),
    val favoriteExcerpts: Set<String> = emptySet(),
)

/**
 * A stretch of one recording: [source] is a local path or an HTTPS address, played from [start] to [end] in
 * milliseconds, or to the end of the file when [end] is null. A clip with [arriving] is not in that file yet: it is
 * heard from there, while it comes.
 */
data class RecitationClip(
    val source: String,
    val start: Long = 0,
    val end: Long? = null,
    val arriving: ArrivingAudio? = null,
)

/** How far the download of one surah is. */
data class SurahProgress(
    /** Its ayahs that already play without a connection: all or none of them for a reciter with a file per surah. */
    val ayahs: Int,
    /** From 0 to 1, within a surah file too. */
    val fraction: Float,
)

interface ListeningLibrary {
    suspend fun restore(): ListeningPreferences

    /** Keeps [preferences] but for the starred voices, which stay as they are: the sync may have changed them since. */
    suspend fun save(preferences: ListeningPreferences)

    /** The starred voices as they are kept, whoever changed them last: the reader, the account or an imported file. */
    val favorites: Flow<ListeningFavorites>

    suspend fun updateFavorites(change: (ListeningFavorites) -> ListeningFavorites)

    /** How many ayahs of each surah play without a connection in this voice; a surah with none is left out. */
    suspend fun downloaded(reciter: String): Map<Int, Int>

    /**
     * The reciters with a folder of their own on the device, from one listing. Only they can have downloads, so an
     * inventory counts those alone instead of listing a missing folder for every reciter.
     */
    suspend fun reciterFolders(): Set<String>

    /**
     * The bytes the reciter's downloaded recordings take on the device, those of a partial download included: what
     * [remove] frees. The timings and the recent clips are left out, as [remove] keeps them, and so is what there is
     * of a surah not yet whole: a cancelled download deletes it as it stops, after the figure would have been taken,
     * and one the connection cut is nothing the reader has.
     */
    suspend fun bytes(reciter: String): Long

    suspend fun remove(reciter: String)

    /** Deletes what is on the device of one surah, and leaves the reciter's other surahs. */
    suspend fun remove(
        reciter: String,
        surah: Int,
    )

    /** Fetches what is missing of one surah. A whole recitation is its surahs, one after the other. */
    suspend fun download(
        reciter: String,
        surah: Int,
        progress: suspend (SurahProgress) -> Unit,
    )

    /**
     * The ayah, ready to start at once: a file per ayah is fetched to the device first, and a surah file is streamed
     * unless it was downloaded.
     *
     * A player that need not wait for the whole ayah passes [onArriving]: it is given a file per ayah that has to be
     * fetched as soon as it can be heard. It is called where the caller runs, and the ayah stops arriving when the
     * caller is cancelled. Without it a lost connection is reported sooner, as nothing is heard meanwhile.
     */
    suspend fun clip(
        reciter: String,
        key: AyahKey,
        onArriving: (suspend (RecitationClip) -> Unit)? = null,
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
    fetch: suspend (String, (suspend (ArrivingAudio) -> Unit)?) -> ByteArray = { url, onArriving ->
        fetchClip(url, onArriving = onArriving)
    },
    fetchTiming: suspend (String) -> String = ::fetchText,
    fetchSurah: suspend (String, Path, suspend (Float) -> Unit) -> Unit = ::fetchFile,
) : ListeningLibrary {
    private val disk = Mutex()
    private val root = suspend { directory().toPath() }
    private val ayahs = AyahRecitations(disk, root, fetch)
    private val surahs = SurahRecitations(disk, root, fetchTiming, fetchSurah)

    override suspend fun restore(): ListeningPreferences =
        runCatchingIo { listeningOf(settings.data.first()) } ?: ListeningPreferences()

    override suspend fun save(preferences: ListeningPreferences) {
        settings.edit { it.setListening(preferences.with(favoritesOf(it))) }
    }

    override val favorites: Flow<ListeningFavorites> =
        settings
            .readPreferences()
            // The text also holds the place of the recitation, which moves with every ayah.
            .distinctUntilChanged { old, new -> old[LISTENING_PREFERENCES] == new[LISTENING_PREFERENCES] }
            .map(::favoritesOf)
            .distinctUntilChanged()

    override suspend fun updateFavorites(change: (ListeningFavorites) -> ListeningFavorites) {
        settings.edit { it.setFavorites(change(favoritesOf(it))) }
    }

    override suspend fun downloaded(reciter: String): Map<Int, Int> =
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

    override suspend fun remove(
        reciter: String,
        surah: Int,
    ) = withContext(Dispatchers.IO) {
        when (Reciters.require(reciter).audio) {
            is RecitationAudio.PerAyah -> ayahs.remove(reciter, surah)
            is RecitationAudio.PerSurah -> surahs.remove(reciter, surah)
        }
    }

    override suspend fun download(
        reciter: String,
        surah: Int,
        progress: suspend (SurahProgress) -> Unit,
    ) = withContext(Dispatchers.IO) {
        when (val audio = Reciters.require(reciter).audio) {
            is RecitationAudio.PerAyah -> ayahs.download(reciter, surah, progress)
            is RecitationAudio.PerSurah -> surahs.download(reciter, audio, surah, progress)
        }
    }

    override suspend fun clip(
        reciter: String,
        key: AyahKey,
        onArriving: (suspend (RecitationClip) -> Unit)?,
    ): RecitationClip {
        val caller = currentCoroutineContext().minusKey(Job)
        return withContext(Dispatchers.IO) {
            when (val audio = Reciters.require(reciter).audio) {
                is RecitationAudio.PerAyah -> {
                    val hear: (suspend (String, ArrivingAudio) -> Unit)? =
                        onArriving?.let { tell ->
                            { path, sound -> withContext(caller) { tell(RecitationClip(path, arriving = sound)) } }
                        }
                    RecitationClip(ayahs.clip(reciter, key, pin = false, hear))
                }

                is RecitationAudio.PerSurah -> {
                    surahs.clip(reciter, audio, key)
                }
            }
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
internal val LISTENING_UNREADABLE = stringPreferencesKey("listening_unreadable")

/** The listening choices as saved; `null` when the reader never opened the listening screen or they are damaged. */
internal fun listeningOf(preferences: Preferences): ListeningPreferences? =
    preferences[LISTENING_PREFERENCES]?.let(::readListening)

private fun readListening(text: String): ListeningPreferences? =
    try {
        Json.decodeFromString<ListeningPreferences>(text)
    } catch (_: SerializationException) {
        null
    }

internal fun favoritesOf(preferences: Preferences): ListeningFavorites =
    listeningOf(preferences)?.let { ListeningFavorites(it.favoriteReciters, it.favoriteExcerpts) }
        ?: ListeningFavorites()

internal fun MutablePreferences.setFavorites(favorites: ListeningFavorites) =
    setListening((listeningOf(this) ?: ListeningPreferences()).with(favorites))

private fun ListeningPreferences.with(favorites: ListeningFavorites) =
    copy(favoriteReciters = favorites.reciters, favoriteExcerpts = favorites.excerpts)

private fun MutablePreferences.setListening(preferences: ListeningPreferences) {
    dropUnreadableListening()
    this[LISTENING_PREFERENCES] = Json.encodeToString(preferences)
}

/** Leaves nothing in the place of choices this version cannot read, which are set aside: the stars in them are synced. */
internal fun MutablePreferences.dropUnreadableListening() =
    setAsideUnreadable(LISTENING_PREFERENCES, LISTENING_UNREADABLE) { readListening(it) != null }

/** What a download has not finished ([writeAtomically], [fetchFile]), with the note [fetchFile] keeps beside it. */
private fun Path.inFlight() = name == INCOMING || PARTIAL_SUFFIX in name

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

/** `null` when the disk fails: a damaged copy is fetched again rather than failing the ayah. */
internal inline fun <T> runCatchingIo(block: () -> T): T? =
    try {
        block()
    } catch (_: IOException) {
        null
    }
