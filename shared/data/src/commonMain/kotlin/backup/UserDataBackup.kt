package com.haithamassoli.aywabayan.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.backup.Backup
import com.haithamassoli.aywabayan.core.backup.BackupPlatform
import com.haithamassoli.aywabayan.core.backup.BackupReading
import com.haithamassoli.aywabayan.core.backup.DownloadsBackup
import com.haithamassoli.aywabayan.core.backup.decodeBackup
import com.haithamassoli.aywabayan.core.backup.encodeBackup
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import kotlin.time.Clock

/**
 * Moves the reader's data in and out of the app as a backup file ([Backup]), to carry it to another device.
 *
 * An import replaces the data the file carries, as a whole: the database's tables in one transaction, the settings
 * in one edit. What it replaced is kept first, as a backup file of its own in the app's private storage, so the
 * reader can [undo] the import; and a failure part way puts it back, so an import either happens or changes
 * nothing. The device's own state (prompts, tips, open sessions, downloads, reminders) is never touched.
 */
interface UserDataBackup {
    /** The reader's data now, as the text of a backup file: checked as an import would check it. */
    suspend fun export(): String

    /**
     * Replaces the reader's data with [backup], keeping the data it replaces for [undo].
     *
     * @throws BackupFailure when it cannot; the data is then as it was.
     */
    suspend fun restore(backup: Backup)

    /** What [downloads] lists that is not fully on this device: what an import offers to download again. */
    suspend fun missing(downloads: DownloadsBackup): DownloadsBackup

    /** An import can be undone: the data it replaced is kept, also after the app restarted. */
    val canUndo: Flow<Boolean>

    /**
     * Puts back the data the last import replaced, once.
     *
     * @throws BackupFailure when it cannot; the kept data stays for another try.
     */
    suspend fun undo()

    /**
     * Forgets the data the last import replaced: the reader erased theirs from this device.
     *
     * @throws BackupFailure when it cannot.
     */
    suspend fun forgetUndo()
}

/** A backup could not be made, imported or undone. */
class BackupFailure(
    cause: Throwable,
) : Exception(cause)

internal class LocalUserDataBackup(
    private val database: AyWaBayanDatabase,
    private val settings: DataStore<Preferences>,
    /** The page of an ayah, which a bookmark does not keep and the file must ([MushafRepository.pageOf]). */
    private val pageOf: suspend (AyahKey) -> Int,
    /** What is fully downloaded here ([downloadsOn]): offered again on the next device. */
    private val downloads: suspend () -> DownloadsBackup,
    /** The private folder that keeps the data an import replaced. */
    directory: suspend () -> String,
    private val platform: BackupPlatform,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : UserDataBackup {
    // One at a time: an export during an import would read half of each.
    private val lock = Mutex()

    private val undoFile = UndoFile(directory)

    /** Whether the data an import replaced is kept; `null` until the folder was looked at. */
    private val undoKept = MutableStateFlow<Boolean?>(null)

    override val canUndo: Flow<Boolean> =
        flow {
            if (undoKept.value == null) {
                val kept = runCatchingIo { undoFile.exists() }
                undoKept.compareAndSet(null, kept ?: false)
            }
            emitAll(undoKept.filterNotNull())
        }.distinctUntilChanged()

    override suspend fun export(): String =
        lock.withLock {
            failing {
                val data = deviceData()
                checked(data.toBackup(platform, now(), downloads(), pageOf))
            }
        }

    // Not cancellable once begun: leaving Settings half way must not leave half the data replaced.
    override suspend fun restore(backup: Backup) =
        withContext(NonCancellable) {
            lock.withLock { restoreNow(backup) }
        }

    private suspend fun restoreNow(backup: Backup) =
        failing {
            // The data as it is, in the same format, before anything changes. Without it there is no undo and no
            // way back from a failure, so the import does not start.
            // It replaces the undo of an earlier import only once this one succeeded.
            val before = snapshot()
            undoFile.stage(before)
            try {
                replaceWith(backup)
                undoFile.commit()
            } catch (
                // Room, DataStore and the platform's files throw their own errors, and any of them can leave the
                // data half replaced: it is put back before the error goes on.
                @Suppress("TooGenericExceptionCaught") error: Exception,
            ) {
                if (putBack(before, error)) {
                    undoFile.discard()
                } else {
                    // Still half replaced: what the import replaced becomes the undo, the reader's way back to it.
                    // Left staged if even that fails: the undo reads a staged file too.
                    runCatching { undoFile.commit() }.onFailure(error::addSuppressed)
                    undoKept.value = true
                }
                throw error
            }
            undoKept.value = true
        }

    override suspend fun undo() =
        withContext(NonCancellable) {
            lock.withLock { undoNow() }
        }

    private suspend fun undoNow() =
        failing {
            val text = undoFile.read() ?: return@failing
            val kept = decodeBackup(text) as? BackupReading.Valid ?: error("The kept data does not read back")
            val before = snapshot()
            try {
                replaceWith(kept.backup)
                undoFile.delete()
            } catch (
                // As for an import; the kept data stays in its file either way, for another try.
                @Suppress("TooGenericExceptionCaught") error: Exception,
            ) {
                putBack(before, error)
                throw error
            }
            undoKept.value = false
        }

    override suspend fun forgetUndo() =
        lock.withLock {
            failing {
                undoFile.delete()
                undoKept.value = false
            }
        }

    /** The data as it is now, as text an import or an undo can put back. */
    private suspend fun snapshot(): String {
        val data = deviceData().toBackup(platform, now(), NO_DOWNLOADS, pageOf)
        // A file says nothing of a wird never set, and leaves the device its own. This one has to take an imported one away.
        val wird = data.reading.wird ?: JsonObject(emptyMap())
        return checked(data.copy(reading = data.reading.copy(wird = wird)))
    }

    /** Puts [before] back after [error]; `false`, with the reason added to [error], when even that failed. */
    private suspend fun putBack(
        before: String,
        error: Exception,
    ): Boolean =
        try {
            replaceWith((decodeBackup(before) as BackupReading.Valid).backup)
            true
        } catch (
            // Whatever stopped the first write likely stops this one too; the first error is the one to report.
            @Suppress("TooGenericExceptionCaught") rollback: Exception,
        ) {
            error.addSuppressed(rollback)
            false
        }

    override suspend fun missing(downloads: DownloadsBackup): DownloadsBackup {
        val here = downloads()
        return DownloadsBackup(downloads.tafsirs - here.tafsirs.toSet(), downloads.reciters - here.reciters.toSet())
    }

    private suspend fun deviceData(): DeviceData {
        val dao = database.backupDao()
        // One read transaction, so the tables agree with each other; the settings file read as it is, failing rather
        // than falling back to the defaults the repositories show for a file they cannot read.
        val rows =
            database.withReadTransaction {
                DeviceData(dao.bookmarks(), dao.saved(), dao.annotations(), dao.sessions(), emptyPreferences())
            }
        val preferences = settings.data.first()
        return DeviceData(rows.bookmarks, rows.saved, rows.annotations, rows.sessions, preferences)
    }

    private suspend fun replaceWith(backup: Backup) {
        val rows = backup.toRows()
        val dao = database.backupDao()
        database.withWriteTransaction {
            dao.clearBookmarks()
            dao.clearSaved()
            dao.clearAnnotations()
            dao.clearSessions()
            dao.insertBookmarks(rows.bookmarks)
            dao.insertSaved(rows.saved)
            dao.insertAnnotations(rows.annotations)
            dao.insertSessions(rows.sessions)
        }
        settings.edit { it.applyBackup(backup, now()) }
    }

    private companion object {
        val NO_DOWNLOADS = DownloadsBackup(emptyList(), emptyList())
    }
}

/**
 * The data the last import replaced, kept in the app's private [directory] until an undo or the next import. An
 * import [stage]s the data it is about to replace beside it, and [commit]s it only once the import succeeded, so a
 * failed import leaves the undo of the one before. A staged file still there when no import runs belongs to one
 * that never finished (the app was killed half way, or even putting the data back failed): it holds the data of
 * before that import, so it is the one an undo puts back.
 */
private class UndoFile(
    private val directory: suspend () -> String,
) {
    private var resolved: Path? = null

    private suspend fun path(): Path = resolved ?: "${directory()}/$UNDO_FILE".toPath().also { resolved = it }

    private suspend fun next(): Path = "${path()}$NEXT_SUFFIX".toPath()

    /** The file an undo reads: one left staged, else the committed one; `null` when neither is there. */
    private suspend fun kept(): Path? = listOf(next(), path()).firstOrNull { FileSystem.SYSTEM.exists(it) }

    suspend fun exists(): Boolean = io { kept() != null }

    suspend fun read(): String? = io { kept()?.let { path -> FileSystem.SYSTEM.read(path) { readUtf8() } } }

    /** Whole or not at all: a file cut short by a crash is never taken for the kept data. */
    suspend fun stage(text: String) =
        io {
            val next = next()
            // One left by an import that never finished becomes the undo first, rather than being overwritten.
            if (FileSystem.SYSTEM.exists(next)) FileSystem.SYSTEM.atomicMove(next, path())
            FileSystem.SYSTEM.createDirectories(next.parent!!)
            val partial = "$next.part".toPath()
            FileSystem.SYSTEM.write(partial) { writeUtf8(text) }
            FileSystem.SYSTEM.atomicMove(partial, next)
        }

    suspend fun commit() = io { FileSystem.SYSTEM.atomicMove(next(), path()) }

    suspend fun discard() = io { FileSystem.SYSTEM.delete(next(), mustExist = false) }

    suspend fun delete() =
        io {
            FileSystem.SYSTEM.delete(next(), mustExist = false)
            FileSystem.SYSTEM.delete(path(), mustExist = false)
        }

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    private companion object {
        const val UNDO_FILE = "before-import.json"

        /** The data an import is about to replace, until the import succeeded. */
        const val NEXT_SUFFIX = ".next"
    }
}

/** What is fully on the device, to offer it again on the next one. A folder that cannot be read offers nothing. */
internal suspend fun downloadsOn(
    tafsirs: DownloadedTafsirRepository,
    listening: ListeningLibrary,
): DownloadsBackup {
    val books =
        runCatchingIo {
            tafsirs.onDevice
                .first()
                .filterValues { it == TafsirDownloadState.Downloaded }
                .keys
                .sorted()
        }
    val reciters =
        runCatchingIo {
            listening
                .reciterFolders()
                .filter { Reciters.find(it) != null && listening.downloaded(it).values.sum() >= TOTAL_AYAHS }
                .sorted()
        }
    return DownloadsBackup(books.orEmpty(), reciters.orEmpty())
}

/** [backup] as text, read back the way an import reads it: a file this app writes must open on any other. */
private fun checked(backup: Backup): String {
    val text = encodeBackup(backup)
    val reading = decodeBackup(text)
    check(
        reading is BackupReading.Valid,
    ) { "The export does not read back: ${(reading as BackupReading.Invalid).detail}" }
    return text
}

private suspend fun <T> failing(block: suspend () -> T): T =
    try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (
        // Room, DataStore, okio and the serializer each throw their own errors; the screen shows one failure.
        @Suppress("TooGenericExceptionCaught") error: Exception,
    ) {
        throw BackupFailure(error)
    }

private suspend fun <T> runCatchingIo(block: suspend () -> T): T? =
    try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }

/** The platform a backup made here names as its source. */
internal expect val backupPlatform: BackupPlatform
