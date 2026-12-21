package com.haithamassoli.aywabayan.ui.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.backup.Backup
import com.haithamassoli.aywabayan.core.backup.BackupPlatform
import com.haithamassoli.aywabayan.core.backup.BackupProblem
import com.haithamassoli.aywabayan.core.backup.BackupReading
import com.haithamassoli.aywabayan.core.backup.backupFileName
import com.haithamassoli.aywabayan.core.backup.decodeBackup
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.data.backup.UserDataBackup
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * «النسخ الاحتياطي والنقل»: exports the reader's data to a file they carry to another device, imports such a
 * file after showing what it holds, and undoes the last import. Each step is a [BackupStep] the rows show as a
 * dialog; one runs at a time.
 */
internal class BackupViewModel(
    private val backup: UserDataBackup,
    private val listening: ListeningController,
    logger: Logger,
    private val zone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : ViewModel() {
    private val logger = logger.withTag("Backup")
    private val mutableStep = MutableStateFlow<BackupStep?>(null)

    /** The dialog to show, `null` for none. */
    val step: StateFlow<BackupStep?> = mutableStep.asStateFlow()

    /** «التراجع عن الاستيراد» is offered: the data the last import replaced is kept. */
    val canUndo: StateFlow<Boolean> = backup.canUndo.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)

    /** The file to import, read and checked, while the reader confirms it. */
    private var pending: Backup? = null

    fun askExport() {
        mutableStep.value = BackupStep.ConfirmExport
    }

    /** Writes the file and hands it to [share], the system's share sheet. */
    fun export(share: suspend (ByteArray, String) -> Unit) =
        run(onFailure = BackupStep.Message(BackupMessage.EXPORT_FAILED)) {
            val text = backup.export()
            val day =
                Clock.System
                    .now()
                    .toLocalDateTime(zone())
                    .date
            val bytes = text.encodeToByteArray()
            // No app could open it again.
            check(bytes.size <= MAX_BACKUP_BYTES) { "The backup is ${bytes.size} bytes" }
            share(bytes, backupFileName(day.toString()))
            null
        }

    /** Lets the reader choose a file with [pick], and shows what it holds or why it cannot be imported. */
    fun pickFile(pick: suspend () -> ByteArray?) {
        if (mutableStep.value != null) return
        viewModelScope.launch {
            // No busy dialog under the system's picker: only once a file is chosen.
            val bytes =
                try {
                    pick() ?: return@launch
                } catch (error: CancellationException) {
                    throw error
                } catch (
                    // The platforms' pickers and providers throw their own errors (a SecurityException, an
                    // IOException, a file too large); for the reader each is a file that cannot be imported.
                    @Suppress("TooGenericExceptionCaught") error: Exception,
                ) {
                    if (error !is BackupFileTooLarge) logger.e(error) { "Could not read the chosen file" }
                    mutableStep.value = BackupStep.Message(BackupMessage.NOT_A_BACKUP)
                    return@launch
                }
            run(onFailure = BackupStep.Message(BackupMessage.NOT_A_BACKUP)) {
                when (val reading = withContext(Dispatchers.Default) { decodeBackup(bytes) }) {
                    is BackupReading.Invalid -> {
                        logger.i { "Not imported: ${reading.problem} ${reading.detail}" }
                        BackupStep.Message(reading.problem.message)
                    }

                    is BackupReading.Valid -> {
                        pending = reading.backup
                        reading.backup.preview()
                    }
                }
            }
        }
    }

    fun confirmImport() {
        val file = pending ?: return
        run(onFailure = BackupStep.Message(BackupMessage.IMPORT_FAILED)) {
            backup.restore(file)
            pending = null
            listening.reload()
            val missing = backup.missing(file.downloads)
            BackupStep.Imported(
                tafsirs = missing.tafsirs.mapNotNull { DownloadableTafsirs.find(it)?.nameArabic },
                reciters = missing.reciters.mapNotNull { Reciters.find(it)?.name },
            )
        }
    }

    fun askUndo() {
        mutableStep.value = BackupStep.ConfirmUndo
    }

    fun undo() =
        run(onFailure = BackupStep.Message(BackupMessage.UNDO_FAILED)) {
            backup.undo()
            listening.reload()
            BackupStep.Undone
        }

    fun dismiss() {
        pending = null
        mutableStep.value = null
    }

    private fun Backup.preview(): BackupStep.ConfirmImport {
        val date = Instant.fromEpochMilliseconds(exportedAt).toLocalDateTime(zone()).date
        return BackupStep.ConfirmImport(
            source = source,
            date = date,
            bookmarks = bookmarks.size,
            stars = saved.count { it.note == null },
            notes = saved.count { it.note != null },
            highlights = annotations.size,
        )
    }

    /** Runs [work] with the busy step showing, then shows what it returns, or [onFailure] when it fails. */
    private fun run(
        onFailure: BackupStep,
        work: suspend () -> BackupStep?,
    ) {
        if (mutableStep.value == BackupStep.Busy) return
        mutableStep.value = BackupStep.Busy
        viewModelScope.launch {
            mutableStep.value =
                try {
                    work()
                } catch (error: CancellationException) {
                    throw error
                } catch (
                    // A BackupFailure from the data, or the platform's own error from the share sheet: either way
                    // the step failed and the reader is told so.
                    @Suppress("TooGenericExceptionCaught") error: Exception,
                ) {
                    logger.e(error) { "Backup step failed" }
                    onFailure
                }
        }
    }
}

/** What «النسخ الاحتياطي والنقل» shows over Settings. */
internal sealed interface BackupStep {
    data object ConfirmExport : BackupStep

    /** Writing, reading or replacing the data: nothing else can start meanwhile. */
    data object Busy : BackupStep

    data class ConfirmImport(
        val source: BackupPlatform,
        val date: kotlinx.datetime.LocalDate,
        val bookmarks: Int,
        val stars: Int,
        val notes: Int,
        val highlights: Int,
    ) : BackupStep

    /** The import is done; [tafsirs] and [reciters] were downloaded on the other device and are not here. */
    data class Imported(
        val tafsirs: List<String>,
        val reciters: List<String>,
    ) : BackupStep

    data object ConfirmUndo : BackupStep

    data object Undone : BackupStep

    data class Message(
        val message: BackupMessage,
    ) : BackupStep
}

internal enum class BackupMessage {
    NOT_A_BACKUP,
    NEWER_VERSION,
    DAMAGED,
    EXPORT_FAILED,
    IMPORT_FAILED,
    UNDO_FAILED,
}

private val BackupProblem.message: BackupMessage
    get() =
        when (this) {
            BackupProblem.NOT_JSON, BackupProblem.NOT_A_BACKUP -> BackupMessage.NOT_A_BACKUP
            BackupProblem.NEWER_VERSION -> BackupMessage.NEWER_VERSION
            BackupProblem.DAMAGED -> BackupMessage.DAMAGED
        }
