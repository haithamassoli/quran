package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.downloads.DeleteButton
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_delete
import com.haithamassoli.aywabayan.ui.resources.downloads_downloading
import com.haithamassoli.aywabayan.ui.resources.downloads_open
import com.haithamassoli.aywabayan.ui.resources.listening_download
import com.haithamassoli.aywabayan.ui.resources.listening_download_cancel
import com.haithamassoli.aywabayan.ui.resources.listening_download_complete
import com.haithamassoli.aywabayan.ui.resources.listening_download_failed
import com.haithamassoli.aywabayan.ui.resources.listening_download_hint
import com.haithamassoli.aywabayan.ui.resources.listening_download_progress
import com.haithamassoli.aywabayan.ui.resources.listening_download_remove
import com.haithamassoli.aywabayan.ui.resources.listening_download_rest
import com.haithamassoli.aywabayan.ui.resources.listening_pick_surahs
import com.haithamassoli.aywabayan.ui.resources.listening_remove_confirm
import com.haithamassoli.aywabayan.ui.resources.listening_remove_failed
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A paused download keeps its complete ayahs. Deleting them is a separate, confirmed action. [openDownloads] leads to
 * «إدارة التنزيلات», where the tafsirs' space is managed too. [pick] opens the surahs of a reciter ([SurahPicker]).
 */
@Composable
internal fun ListeningDownloads(
    state: ListeningState,
    controller: ListeningController,
    place: DownloadsPlace,
    title: @Composable () -> Unit,
    openDownloads: () -> Unit,
    pick: (Reciter) -> Unit,
) {
    val query =
        place.searched.field.text
            .toString()
    val order = remember(query, place) { downloadOrder(searchReciters(query), state.reciter, place.opened) }
    val sideways = LocalWindowShape.current.sideways
    MatchesInSight(place.searched, sideways)
    SearchedList(
        head = {
            title()
            if (sideways) {
                ReciterSearch(place.searched.field)
                Spacer(Modifier.height(10.dp))
                AboutDownloads(openDownloads)
            }
        },
    ) {
        LazyColumn(state = place.searched.list, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!sideways) {
                item(key = "about") { AboutDownloads(openDownloads) }
                item(key = "search") { ReciterSearch(place.searched.field) }
            }
            if (order.isEmpty()) noReciter()
            items(order, key = { it.id }) { reciter ->
                DownloadRow(reciter, state.downloads[reciter] ?: DownloadState(), controller) { pick(reciter) }
            }
        }
    }
}

/** What a download keeps, and the way to «إدارة التنزيلات». */
@Composable
private fun AboutDownloads(openDownloads: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.listening_download_hint), style = MaterialTheme.typography.bodyMedium)
        FilledTonalButton(
            onClick = openDownloads,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(Res.string.downloads_open))
        }
    }
}

@Composable
private fun DownloadRow(
    reciter: Reciter,
    status: DownloadState,
    controller: ListeningController,
    pick: () -> Unit,
) {
    var deleting by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .background(AyWaBayanThemeTokens.colors.secondaryGroupedBackground, MaterialTheme.shapes.large)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ReciterTitle(reciter, Modifier.semantics(mergeDescendants = true) {})
        status.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        val waits = !status.active && status.count == 0
        Text(
            downloadNote(reciter, status),
            color = if (waits) AyWaBayanThemeTokens.colors.secondaryText else MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (status.active) {
            LinearWavyProgressIndicator(
                progress = { status.percent / WHOLE },
                // The line above says the same.
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clearAndSetSemantics {},
            )
        }
        DownloadActions(reciter, status, controller, pick) { deleting = true }
    }
    if (deleting) {
        AppDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(Res.string.listening_remove_confirm, reciter.name)) },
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

/**
 * The line under a reciter: how far a download is, what is on the device, or the size of a whole one to come. The
 * surahs are what the reader picks, so they are what is counted; a first surah stopped midway has only ayahs yet.
 */
@Composable
private fun downloadNote(
    reciter: Reciter,
    status: DownloadState,
): String =
    when {
        status.active -> {
            stringResource(Res.string.downloads_downloading, status.percent.toArabicIndicDigits())
        }

        status.complete -> {
            stringResource(Res.string.listening_download_complete)
        }

        status.surahs > 0 -> {
            savedSurahs(status.surahs)
        }

        status.count > 0 -> {
            stringResource(
                Res.string.listening_download_progress,
                status.count.toArabicIndicDigits(),
                TOTAL_AYAHS.toArabicIndicDigits(),
            )
        }

        else -> {
            recitationSizeLabel(reciter.downloadBytes)
        }
    }

@Composable
private fun DownloadActions(
    reciter: Reciter,
    status: DownloadState,
    controller: ListeningController,
    pick: () -> Unit,
    remove: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        // Large text puts the second button under the first; the deletion stays at the end of the row.
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilledTonalButton(onClick = pick, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.listening_pick_surahs))
            }
            if (status.active) {
                TextButton(onClick = { controller.cancelDownload(reciter) }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.listening_download_cancel))
                }
            } else if (!status.complete) {
                val label =
                    if (status.count > 0) Res.string.listening_download_rest else Res.string.listening_download
                TextButton(onClick = { controller.download(reciter) }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(label))
                }
            }
        }
        if (!status.active && status.count > 0) {
            DeleteButton(stringResource(Res.string.downloads_delete, reciter.name), remove)
        }
    }
}

/** What went wrong with the reciter's last download or removal, for the line under its name. */
internal val DownloadState.error: StringResource?
    get() =
        when {
            removalFailed -> Res.string.listening_remove_failed
            failed -> Res.string.listening_download_failed
            else -> null
        }

private const val WHOLE = 100f
