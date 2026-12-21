package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.CardRow
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_open
import com.haithamassoli.aywabayan.ui.resources.downloads_summary
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_remove_circle
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_damaged
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_delete
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_delete_cancel
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_delete_confirm
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_delete_title
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_download
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_downloading
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_error_delete
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_error_download
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_error_invalid
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_error_network
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_error_unavailable
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_not_available
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_queued
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_redownload
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_size_kb
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_size_mb
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The tafsir management screen: all downloadable tafsirs in a scrollable list, each with its name, author,
 * size and its action: download, the download's progress, or delete. The layout mirrors the grouped-card style
 * of the tafsir viewer. Deleting asks first, as a deleted book has to be downloaded again; a failed action is
 * reported in a snackbar.
 */
@Composable
internal fun TafsirManagerContent(
    state: TafsirManagerUiState,
    onDownload: (String) -> Unit,
    onDelete: (String) -> Unit,
    onMessageDismiss: () -> Unit,
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val snackbarHostState = remember { SnackbarHostState() }
    val messageText = state.message?.let { stringResource(it.text) }
    val currentOnMessageDismiss by rememberUpdatedState(onMessageDismiss)
    LaunchedEffect(messageText) {
        if (messageText == null) return@LaunchedEffect
        // Cleared only once the snackbar is gone: clearing it first would restart this effect and dismiss it.
        snackbarHostState.showSnackbar(messageText)
        currentOnMessageDismiss()
    }
    var pendingDelete by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(
        modifier = modifier,
        containerColor = colors.groupedBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(Res.string.study_tafsir_manager_title),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = colors.text,
                    )
                },
                navigationIcon = {
                    CompositionLocalProvider(LocalContentColor provides colors.tint) { BackButton(onClick = onBack) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.quranBars),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(top = 16.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The recitations and the space both kinds take are managed together, in «إدارة التنزيلات».
            item(key = "downloads") { DownloadsLink(onOpenDownloads) }
            item(key = "card") {
                GroupedCard {
                    state.items.forEachIndexed { index, (tafsir, downloadState) ->
                        if (index > 0) CardDivider()
                        TafsirRow(tafsir, downloadState, onDownload, onDelete = { pendingDelete = it })
                    }
                }
            }
        }
    }
    val deleting = pendingDelete?.let { slug -> state.items.firstOrNull { it.first.slug == slug }?.first }
    if (deleting != null) {
        DeleteDialog(
            tafsir = deleting,
            onConfirm = {
                pendingDelete = null
                onDelete(deleting.slug)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun DownloadsLink(onClick: () -> Unit) {
    GroupedCard {
        CardRow(
            icon = painterResource(Res.drawable.ic_download_recitation),
            title = stringResource(Res.string.downloads_open),
            subtitle = stringResource(Res.string.downloads_summary),
            onClick = onClick,
        ) {
            Icon(
                painterResource(Res.drawable.ic_study_chevron),
                contentDescription = null,
                tint = AyWaBayanThemeTokens.colors.tertiaryText,
                modifier = Modifier.mirroredInRtl(),
            )
        }
    }
}

internal val TafsirManagerMessage.text: StringResource
    get() =
        when (this) {
            TafsirManagerMessage.SourceUnavailable -> Res.string.study_tafsir_manager_error_unavailable
            TafsirManagerMessage.Network -> Res.string.study_tafsir_manager_error_network
            TafsirManagerMessage.InvalidFile -> Res.string.study_tafsir_manager_error_invalid
            TafsirManagerMessage.DownloadFailed -> Res.string.study_tafsir_manager_error_download
            TafsirManagerMessage.DeleteFailed -> Res.string.study_tafsir_manager_error_delete
        }

@Composable
private fun DeleteDialog(
    tafsir: DownloadableTafsir,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.groupedBackground,
        title = {
            Text(stringResource(Res.string.study_tafsir_manager_delete_title, tafsir.nameArabic), color = colors.text)
        },
        confirmButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onConfirm) {
                Text(stringResource(Res.string.study_tafsir_manager_delete_confirm), color = colors.redText)
            }
        },
        dismissButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) {
                Text(stringResource(Res.string.study_tafsir_manager_delete_cancel), color = colors.tint)
            }
        },
    )
}

@Composable
private fun TafsirRow(
    tafsir: DownloadableTafsir,
    state: TafsirDownloadState,
    onDownload: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = tafsir.nameArabic,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.text,
            )
            Text(text = tafsir.authorArabic, fontSize = 13.sp, color = colors.secondaryText, maxLines = 2)
            Text(text = sizeLabel(tafsir.sizeBytes), fontSize = 12.sp, color = colors.tertiaryText)
        }
        Spacer(Modifier.width(8.dp))
        TafsirAction(tafsir, state, onDownload, onDelete)
    }
}

/**
 * The end of a row: a download or delete button, the download's progress, or why the book cannot be installed.
 * Queued and Downloading have no button, so repeated taps cannot request the same book twice. A damaged book
 * says so and offers both: downloading it again replaces the file, deleting it frees the space.
 */
@Composable
private fun TafsirAction(
    tafsir: DownloadableTafsir,
    state: TafsirDownloadState,
    onDownload: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    when (state) {
        TafsirDownloadState.Unavailable -> {
            Text(
                text = stringResource(Res.string.study_tafsir_manager_not_available),
                fontSize = 12.sp,
                color = colors.tertiaryText,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }

        TafsirDownloadState.NotDownloaded -> {
            DownloadButton(stringResource(Res.string.study_tafsir_manager_download, tafsir.nameArabic)) {
                onDownload(tafsir.slug)
            }
        }

        TafsirDownloadState.Queued -> {
            ProgressSlot(stringResource(Res.string.study_tafsir_manager_queued, tafsir.nameArabic)) {
                LoadingIndicator(modifier = Modifier.size(24.dp), color = colors.tint)
            }
        }

        is TafsirDownloadState.Downloading -> {
            ProgressSlot(stringResource(Res.string.study_tafsir_manager_downloading, tafsir.nameArabic)) {
                CircularProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.size(24.dp),
                    color = colors.tint,
                    strokeWidth = 2.dp,
                )
            }
        }

        TafsirDownloadState.Downloaded -> {
            DeleteButton(tafsir, onDelete)
        }

        TafsirDownloadState.Damaged -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.study_tafsir_manager_damaged),
                    fontSize = 12.sp,
                    color = colors.redText,
                )
                DownloadButton(stringResource(Res.string.study_tafsir_manager_redownload, tafsir.nameArabic)) {
                    onDownload(tafsir.slug)
                }
                DeleteButton(tafsir, onDelete)
            }
        }
    }
}

@Composable
private fun DownloadButton(
    description: String,
    onClick: () -> Unit,
) {
    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onClick) {
        Icon(
            painter = painterResource(Res.drawable.ic_add),
            contentDescription = description,
            tint = AyWaBayanThemeTokens.colors.tint,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun DeleteButton(
    tafsir: DownloadableTafsir,
    onDelete: (String) -> Unit,
) {
    IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onDelete(tafsir.slug) }) {
        Icon(
            painter = painterResource(Res.drawable.ic_remove_circle),
            contentDescription = stringResource(Res.string.study_tafsir_manager_delete, tafsir.nameArabic),
            tint = AyWaBayanThemeTokens.colors.redText,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** A progress indicator in the place of the row's button, named for screen readers. */
@Composable
private fun ProgressSlot(
    description: String,
    indicator: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier.size(48.dp).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        indicator()
    }
}

/** [bytes] as a size label in Arabic digits, e.g. «١٫٢ ميغابايت». */
@Composable
private fun sizeLabel(bytes: Long): String {
    val size = fileSize(bytes)
    val amount = size.amount.withArabicIndicDigits().replace('.', ARABIC_DECIMAL_SEPARATOR)
    val unit =
        when (size.unit) {
            FileSize.SizeUnit.KB -> Res.string.study_tafsir_manager_size_kb
            FileSize.SizeUnit.MB -> Res.string.study_tafsir_manager_size_mb
        }
    return stringResource(unit, amount)
}

/** A file size split into its number, with ASCII digits and a dot, and its unit; see [fileSize]. */
internal data class FileSize(
    val amount: String,
    val unit: SizeUnit,
) {
    enum class SizeUnit { KB, MB }
}

private const val BYTES_PER_KB = 1024L
private const val BYTES_PER_MB = BYTES_PER_KB * BYTES_PER_KB

/** Below this many megabytes a size keeps one decimal, so 1.2 MB does not read as 1 MB. */
private const val DECIMAL_BELOW_MB = 10L
private const val TENTHS_PER_UNIT = 10L
private const val ARABIC_DECIMAL_SEPARATOR = '٫'

/**
 * [bytes] in kilobytes under one megabyte, else in megabytes: with one decimal under [DECIMAL_BELOW_MB], whole
 * from there. Truncated rather than rounded, and in integer arithmetic, so a size reads the same on every
 * platform.
 */
internal fun fileSize(bytes: Long): FileSize =
    when {
        bytes < BYTES_PER_MB -> {
            FileSize((bytes / BYTES_PER_KB).toString(), FileSize.SizeUnit.KB)
        }

        bytes < DECIMAL_BELOW_MB * BYTES_PER_MB -> {
            val tenths = bytes * TENTHS_PER_UNIT / BYTES_PER_MB
            FileSize("${tenths / TENTHS_PER_UNIT}.${tenths % TENTHS_PER_UNIT}", FileSize.SizeUnit.MB)
        }

        else -> {
            FileSize((bytes / BYTES_PER_MB).toString(), FileSize.SizeUnit.MB)
        }
    }
