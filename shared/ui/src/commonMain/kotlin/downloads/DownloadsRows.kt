package com.haithamassoli.aywabayan.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.InitialTile
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.error
import com.haithamassoli.aywabayan.ui.listening.recitationSize
import com.haithamassoli.aywabayan.ui.listening.reciterInitial
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_cancel
import com.haithamassoli.aywabayan.ui.resources.downloads_complete
import com.haithamassoli.aywabayan.ui.resources.downloads_delete
import com.haithamassoli.aywabayan.ui.resources.downloads_download
import com.haithamassoli.aywabayan.ui.resources.downloads_downloading
import com.haithamassoli.aywabayan.ui.resources.downloads_partial
import com.haithamassoli.aywabayan.ui.resources.downloads_paused
import com.haithamassoli.aywabayan.ui.resources.downloads_resume
import com.haithamassoli.aywabayan.ui.resources.downloads_waiting
import com.haithamassoli.aywabayan.ui.resources.ic_delete
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.listening_download_size_gb
import com.haithamassoli.aywabayan.ui.resources.listening_download_size_mb
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_damaged
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_not_available
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// The rows of the downloads screen: a reciter or a book, what it takes, and what can be done with it.

@Composable
internal fun ReciterRow(
    item: ReciterDownload,
    index: Int,
    count: Int,
    actions: DownloadActions,
    modifier: Modifier = Modifier,
) {
    val name = item.reciter.name
    val status = item.status
    val percent = (status.count * PERCENT / TOTAL_AYAHS).coerceIn(0, PERCENT)
    SegmentedListItem(
        modifier = modifier,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { InitialTile(reciterInitial(name), selected = item.complete) },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(reciterNote(item, percent))
                status.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                if (status.active) {
                    LinearWavyProgressIndicator(
                        progress = { status.count.toFloat() / TOTAL_AYAHS },
                        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                    )
                }
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    status.active -> {
                        ActionButton(Res.drawable.ic_study_close, stringResource(Res.string.downloads_cancel, name)) {
                            actions.cancelReciter(item.reciter)
                        }
                    }

                    status.count == 0 -> {
                        DownloadButton(stringResource(Res.string.downloads_download, name)) {
                            actions.downloadReciter(item.reciter)
                        }
                    }

                    else -> {
                        if (!item.complete) {
                            DownloadButton(stringResource(Res.string.downloads_resume, name)) {
                                actions.downloadReciter(item.reciter)
                            }
                        }
                        DeleteButton(stringResource(Res.string.downloads_delete, name)) {
                            actions.removeReciter(item.reciter)
                        }
                    }
                }
            }
        },
    ) {
        Text(
            name,
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The second line of a reciter: its size and whether it plays offline, how far its download got, or the size of a
 * download to come.
 */
@Composable
private fun reciterNote(
    item: ReciterDownload,
    percent: Int,
): String {
    val status = item.status
    val digits = percent.toArabicIndicDigits()
    return when {
        status.active -> {
            stringResource(Res.string.downloads_downloading, digits)
        }

        item.complete -> {
            stringResource(Res.string.downloads_complete, storageSize(item.bytes))
        }

        status.count > 0 -> {
            stringResource(
                Res.string.downloads_partial,
                storageSize(item.bytes),
                stringResource(Res.string.downloads_paused, digits),
            )
        }

        else -> {
            val size = recitationSize(item.reciter.downloadBytes)
            val unit =
                if (size.gigabytes) Res.string.listening_download_size_gb else Res.string.listening_download_size_mb
            stringResource(unit, size.amount.arabicNumber())
        }
    }
}

@Composable
internal fun TafsirRow(
    book: DownloadableTafsir,
    state: TafsirDownloadState,
    bytes: Long,
    index: Int,
    count: Int,
    actions: DownloadActions,
    modifier: Modifier = Modifier,
) {
    val name = book.nameArabic
    SegmentedListItem(
        modifier = modifier,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { BookTile(installed = state == TafsirDownloadState.Downloaded) },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(book.authorArabic, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    tafsirNote(book, state, bytes),
                    color =
                        if (state == TafsirDownloadState.Damaged) {
                            MaterialTheme.colorScheme.error
                        } else {
                            AyWaBayanThemeTokens.colors.secondaryText
                        },
                )
            }
        },
        trailingContent = { TafsirActions(book, state, actions) },
    ) {
        Text(
            name,
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The end of a book's row: download, its progress, or delete. A damaged book offers both: downloading it again
 * replaces the file, deleting it frees the space.
 */
@Composable
private fun TafsirActions(
    book: DownloadableTafsir,
    state: TafsirDownloadState,
    actions: DownloadActions,
) {
    val name = book.nameArabic
    Row(verticalAlignment = Alignment.CenterVertically) {
        when (state) {
            TafsirDownloadState.Unavailable -> {}

            TafsirDownloadState.NotDownloaded -> {
                DownloadButton(stringResource(Res.string.downloads_download, name)) {
                    actions.downloadTafsir(book.slug)
                }
            }

            // No button while it runs: the repository cannot stop a book midway, and a second tap must not
            // ask for it twice.
            TafsirDownloadState.Queued -> {
                Busy { LoadingIndicator(Modifier.size(28.dp)) }
            }

            is TafsirDownloadState.Downloading -> {
                Busy {
                    CircularProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 3.dp,
                    )
                }
            }

            TafsirDownloadState.Downloaded -> {
                DeleteButton(stringResource(Res.string.downloads_delete, name)) {
                    actions.removeTafsir(book)
                }
            }

            TafsirDownloadState.Damaged -> {
                DownloadButton(stringResource(Res.string.downloads_download, name)) {
                    actions.downloadTafsir(book.slug)
                }
                DeleteButton(stringResource(Res.string.downloads_delete, name)) {
                    actions.removeTafsir(book)
                }
            }
        }
    }
}

/** The last line of a book: its size and whether it reads offline, how far its download got, or its size. */
@Composable
private fun tafsirNote(
    book: DownloadableTafsir,
    state: TafsirDownloadState,
    bytes: Long,
): String =
    when (state) {
        TafsirDownloadState.Downloaded -> {
            stringResource(Res.string.downloads_complete, storageSize(bytes))
        }

        TafsirDownloadState.Damaged -> {
            stringResource(Res.string.study_tafsir_manager_damaged)
        }

        TafsirDownloadState.Queued -> {
            stringResource(Res.string.downloads_waiting)
        }

        is TafsirDownloadState.Downloading -> {
            val percent = (state.progress * PERCENT).toInt().coerceIn(0, PERCENT)
            stringResource(Res.string.downloads_downloading, percent.toArabicIndicDigits())
        }

        TafsirDownloadState.NotDownloaded -> {
            storageSize(book.sizeBytes)
        }

        TafsirDownloadState.Unavailable -> {
            stringResource(Res.string.study_tafsir_manager_not_available)
        }
    }

/** The tafsir's counterpart of a reciter's letter: a book, filled once it is on the device. */
@Composable
private fun BookTile(installed: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(44.dp)
            .clearAndSetSemantics {}
            .background(
                if (installed) scheme.primary else scheme.surfaceVariant,
                if (installed) RoundedCornerShape(14.dp) else CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(Res.drawable.ic_menu_book),
            contentDescription = null,
            tint = if (installed) scheme.onPrimary else scheme.onSurface,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** The one filled button of a row: what the row is for when nothing of it is on the device yet. */
@Composable
private fun DownloadButton(
    description: String,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Icon(painterResource(Res.drawable.ic_download_recitation), contentDescription = description)
    }
}

@Composable
private fun DeleteButton(
    description: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Icon(
            painterResource(Res.drawable.ic_delete),
            contentDescription = description,
            tint = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun ActionButton(
    icon: DrawableResource,
    description: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Icon(painterResource(icon), contentDescription = description)
    }
}

/** An indicator in the place of a row's button, the size of one; the row's second line says the same in words. */
@Composable
private fun Busy(indicator: @Composable () -> Unit) {
    Box(Modifier.size(48.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) { indicator() }
}
