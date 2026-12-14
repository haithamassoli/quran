package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.reciterLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_download
import com.haithamassoli.aywabayan.ui.resources.listening_download_cancel
import com.haithamassoli.aywabayan.ui.resources.listening_download_complete
import com.haithamassoli.aywabayan.ui.resources.listening_download_failed
import com.haithamassoli.aywabayan.ui.resources.listening_download_hint
import com.haithamassoli.aywabayan.ui.resources.listening_download_progress
import com.haithamassoli.aywabayan.ui.resources.listening_download_remove
import com.haithamassoli.aywabayan.ui.resources.listening_download_resume
import com.haithamassoli.aywabayan.ui.resources.listening_remove_confirm
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import org.jetbrains.compose.resources.stringResource

/** A paused download keeps its complete ayahs. Deleting them is a separate, confirmed action. */
@Composable
internal fun ListeningDownloads(
    state: ListeningState,
    controller: ListeningController,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.listening_download_hint), style = MaterialTheme.typography.bodyMedium)
        val order = remember(state.reciter) { Reciter.entries.sortedBy { it != state.reciter } }
        order.forEach { reciter ->
            DownloadRow(reciter, state.downloads[reciter] ?: DownloadState(), controller)
        }
    }
}

@Composable
private fun DownloadRow(
    reciter: Reciter,
    status: DownloadState,
    controller: ListeningController,
) {
    val name = stringResource(reciterLabel(reciter.id))
    val complete = status.count == TOTAL_AYAHS
    var deleting by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .background(AyWaBayanThemeTokens.colors.secondaryGroupedBackground, MaterialTheme.shapes.large)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(name, style = MaterialTheme.typography.titleMediumEmphasized)
        if (status.failed) {
            Text(stringResource(Res.string.listening_download_failed), color = MaterialTheme.colorScheme.error)
        }
        if (complete) {
            Text(stringResource(Res.string.listening_download_complete), style = MaterialTheme.typography.bodyMedium)
        } else if (status.active || status.count > 0) {
            LinearProgressIndicator(
                progress = { status.count.toFloat() / TOTAL_AYAHS },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(
                    Res.string.listening_download_progress,
                    status.count.toArabicIndicDigits(),
                    TOTAL_AYAHS.toArabicIndicDigits(),
                ),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        DownloadActions(reciter, status, controller) { deleting = true }
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(Res.string.listening_remove_confirm, name)) },
            dismissButton = {
                TextButton(onClick = { deleting = false }) { Text(stringResource(Res.string.saved_cancel)) }
            },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    controller.removeDownload(reciter)
                }) {
                    Text(stringResource(Res.string.listening_download_remove))
                }
            },
        )
    }
}

@Composable
private fun DownloadActions(
    reciter: Reciter,
    status: DownloadState,
    controller: ListeningController,
    remove: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (status.active) {
            TextButton(onClick = { controller.cancelDownload(reciter) }) {
                Text(stringResource(Res.string.listening_download_cancel))
            }
        } else {
            if (status.count < TOTAL_AYAHS) {
                val label =
                    if (status.count > 0) Res.string.listening_download_resume else Res.string.listening_download
                TextButton(onClick = { controller.download(reciter) }) { Text(stringResource(label)) }
            }
            if (status.count > 0) {
                TextButton(onClick = remove) {
                    Text(stringResource(Res.string.listening_download_remove), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
