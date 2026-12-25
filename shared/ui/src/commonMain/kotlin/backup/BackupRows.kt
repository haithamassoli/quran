package com.haithamassoli.aywabayan.ui.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.backup.BackupPlatform
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.account.AccountRepository
import com.haithamassoli.aywabayan.data.account.AccountState
import com.haithamassoli.aywabayan.ui.bookmarks.formatDate
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.backup_busy
import com.haithamassoli.aywabayan.ui.resources.backup_cancel
import com.haithamassoli.aywabayan.ui.resources.backup_damaged
import com.haithamassoli.aywabayan.ui.resources.backup_done
import com.haithamassoli.aywabayan.ui.resources.backup_export
import com.haithamassoli.aywabayan.ui.resources.backup_export_confirm
import com.haithamassoli.aywabayan.ui.resources.backup_export_failed
import com.haithamassoli.aywabayan.ui.resources.backup_export_summary
import com.haithamassoli.aywabayan.ui.resources.backup_export_warning
import com.haithamassoli.aywabayan.ui.resources.backup_import
import com.haithamassoli.aywabayan.ui.resources.backup_import_bookmarks
import com.haithamassoli.aywabayan.ui.resources.backup_import_confirm
import com.haithamassoli.aywabayan.ui.resources.backup_import_failed
import com.haithamassoli.aywabayan.ui.resources.backup_import_from
import com.haithamassoli.aywabayan.ui.resources.backup_import_highlights
import com.haithamassoli.aywabayan.ui.resources.backup_import_notes
import com.haithamassoli.aywabayan.ui.resources.backup_import_replaces
import com.haithamassoli.aywabayan.ui.resources.backup_import_stars
import com.haithamassoli.aywabayan.ui.resources.backup_import_summary
import com.haithamassoli.aywabayan.ui.resources.backup_import_syncs
import com.haithamassoli.aywabayan.ui.resources.backup_import_title
import com.haithamassoli.aywabayan.ui.resources.backup_imported
import com.haithamassoli.aywabayan.ui.resources.backup_newer_version
import com.haithamassoli.aywabayan.ui.resources.backup_not_a_backup
import com.haithamassoli.aywabayan.ui.resources.backup_open_downloads
import com.haithamassoli.aywabayan.ui.resources.backup_platform_android
import com.haithamassoli.aywabayan.ui.resources.backup_platform_ios
import com.haithamassoli.aywabayan.ui.resources.backup_platform_web
import com.haithamassoli.aywabayan.ui.resources.backup_previous_downloads
import com.haithamassoli.aywabayan.ui.resources.backup_undo
import com.haithamassoli.aywabayan.ui.resources.backup_undo_confirm
import com.haithamassoli.aywabayan.ui.resources.backup_undo_failed
import com.haithamassoli.aywabayan.ui.resources.backup_undo_summary
import com.haithamassoli.aywabayan.ui.resources.backup_undo_text
import com.haithamassoli.aywabayan.ui.resources.backup_undo_title
import com.haithamassoli.aywabayan.ui.resources.backup_undone
import com.haithamassoli.aywabayan.ui.settings.Setting
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * «النسخ الاحتياطي والنقل»: export, import and, after an import, its undo, as rows of Settings with the dialogs they
 * open. Once the data is replaced, [onRestore] opens a new reader: the screens under Settings still show the data
 * of before, and their next save would write it back.
 */
@Composable
internal fun BackupRows(
    onRestore: (AfterRestore) -> Unit,
    viewModel: BackupViewModel = koinViewModel(),
) {
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val step by viewModel.step.collectAsStateWithLifecycle()
    val files = rememberBackupFiles()
    BackupRowList(
        canUndo = canUndo,
        onExport = viewModel::askExport,
        onImport = { viewModel.pickFile(files::pick) },
        onUndo = viewModel::askUndo,
    )
    step?.let { current ->
        BackupDialog(
            step = current,
            onExport = { viewModel.export(files::share) },
            onImport = viewModel::confirmImport,
            onUndo = viewModel::undo,
            onDismiss = viewModel::dismiss,
            onRestore = { next ->
                viewModel.dismiss()
                onRestore(next)
            },
        )
    }
}

@Composable
private fun BackupRowList(
    canUndo: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onUndo: () -> Unit,
) {
    val count = if (canUndo) 3 else 2
    Setting(SettingId.BACKUP_EXPORT) {
        SettingsRow(
            title = stringResource(Res.string.backup_export),
            summary = stringResource(Res.string.backup_export_summary),
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = count),
            onClick = onExport,
        )
    }
    Setting(SettingId.BACKUP_IMPORT) {
        SettingsRow(
            title = stringResource(Res.string.backup_import),
            summary = stringResource(Res.string.backup_import_summary),
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = count),
            onClick = onImport,
        )
    }
    if (canUndo) {
        Setting(SettingId.BACKUP_UNDO) {
            SettingsRow(
                title = stringResource(Res.string.backup_undo),
                summary = stringResource(Res.string.backup_undo_summary),
                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                onClick = onUndo,
            )
        }
    }
}

@Composable
private fun BackupDialog(
    step: BackupStep,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    /** Leaves Settings once the data is replaced; the dialog closes with it. */
    onRestore: (AfterRestore) -> Unit,
) {
    when (step) {
        BackupStep.ConfirmExport -> {
            Confirm(
                title = stringResource(Res.string.backup_export),
                text = stringResource(Res.string.backup_export_warning),
                confirm = stringResource(Res.string.backup_export_confirm),
                onConfirm = onExport,
                onDismiss = onDismiss,
            )
        }

        BackupStep.Busy -> {
            Busy()
        }

        is BackupStep.ConfirmImport -> {
            Confirm(
                title = stringResource(Res.string.backup_import_title),
                text = importSummary(step),
                confirm = stringResource(Res.string.backup_import_confirm),
                onConfirm = onImport,
                onDismiss = onDismiss,
            )
        }

        is BackupStep.Imported -> {
            Imported(step, onRestore)
        }

        BackupStep.ConfirmUndo -> {
            Confirm(
                title = stringResource(Res.string.backup_undo_title),
                text = stringResource(Res.string.backup_undo_text),
                confirm = stringResource(Res.string.backup_undo_confirm),
                onConfirm = onUndo,
                onDismiss = onDismiss,
            )
        }

        BackupStep.Undone -> {
            Notice(stringResource(Res.string.backup_undone)) { onRestore(AfterRestore.READER) }
        }

        is BackupStep.Message -> {
            Notice(stringResource(step.message.text), onDismiss)
        }
    }
}

@Composable
private fun importSummary(
    preview: BackupStep.ConfirmImport,
    accounts: AccountRepository = koinInject(),
): String {
    val account by accounts.state.collectAsStateWithLifecycle()
    val platform =
        stringResource(
            when (preview.source) {
                BackupPlatform.ANDROID -> Res.string.backup_platform_android
                BackupPlatform.IOS -> Res.string.backup_platform_ios
                BackupPlatform.WEB -> Res.string.backup_platform_web
            },
        )
    return listOfNotNull(
        stringResource(Res.string.backup_import_from, platform, formatDate(preview.date)),
        stringResource(Res.string.backup_import_bookmarks, preview.bookmarks.toArabicIndicDigits()),
        stringResource(Res.string.backup_import_stars, preview.stars.toArabicIndicDigits()),
        stringResource(Res.string.backup_import_notes, preview.notes.toArabicIndicDigits()),
        stringResource(Res.string.backup_import_highlights, preview.highlights.toArabicIndicDigits()),
        "",
        stringResource(Res.string.backup_import_replaces),
        // What the file does not have passes for deleted, and is deleted on the reader's other devices too.
        if (account is AccountState.SignedIn) stringResource(Res.string.backup_import_syncs) else null,
    ).joinToString("\n")
}

@Composable
private fun Confirm(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            TextButton(onClick = onConfirm, shapes = ButtonDefaults.shapes()) { Text(confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.backup_cancel))
            }
        },
    )
}

/** «تم» alone: the step is over, and closing it is all there is to do. */
@Composable
private fun Notice(
    text: String,
    onDismiss: () -> Unit,
) {
    AppDialog(
        onDismissRequest = onDismiss,
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.backup_done))
            }
        },
    )
}

/**
 * The import is done. What the other device had downloaded and this one has not is listed, with the way to the
 * downloads; nothing is fetched until the reader asks there.
 */
@Composable
private fun Imported(
    imported: BackupStep.Imported,
    onDone: (AfterRestore) -> Unit,
) {
    val missing = imported.tafsirs + imported.reciters
    AppDialog(
        onDismissRequest = { onDone(AfterRestore.READER) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(Res.string.backup_imported), style = MaterialTheme.typography.bodyLarge)
                if (missing.isNotEmpty()) {
                    Text(stringResource(Res.string.backup_previous_downloads))
                    Text(missing.joinToString("\n") { "• $it" })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDone(AfterRestore.READER) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.backup_done))
            }
        },
        dismissButton = {
            if (missing.isNotEmpty()) {
                val next =
                    if (imported.tafsirs.isNotEmpty()) {
                        AfterRestore.TAFSIR_DOWNLOADS
                    } else {
                        AfterRestore.RECITATION_DOWNLOADS
                    }
                TextButton(onClick = { onDone(next) }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.backup_open_downloads))
                }
            }
        },
    )
}

/** While the data is written or read: it cannot be stopped half way, so the dialog cannot be dismissed. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Busy() {
    val label = stringResource(Res.string.backup_busy)
    AppDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        confirmButton = {},
        text = { CircularWavyProgressIndicator(Modifier.semantics { contentDescription = label }) },
    )
}

private val BackupMessage.text: StringResource
    get() =
        when (this) {
            BackupMessage.NOT_A_BACKUP -> Res.string.backup_not_a_backup
            BackupMessage.NEWER_VERSION -> Res.string.backup_newer_version
            BackupMessage.DAMAGED -> Res.string.backup_damaged
            BackupMessage.EXPORT_FAILED -> Res.string.backup_export_failed
            BackupMessage.IMPORT_FAILED -> Res.string.backup_import_failed
            BackupMessage.UNDO_FAILED -> Res.string.backup_undo_failed
        }
