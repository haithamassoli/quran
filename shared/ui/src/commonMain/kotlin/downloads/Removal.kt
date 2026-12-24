package com.haithamassoli.aywabayan.ui.downloads

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_delete_all_detail
import com.haithamassoli.aywabayan.ui.resources.downloads_delete_all_recitations
import com.haithamassoli.aywabayan.ui.resources.downloads_delete_all_tafsirs
import com.haithamassoli.aywabayan.ui.resources.downloads_delete_recitation_detail
import com.haithamassoli.aywabayan.ui.resources.downloads_delete_tafsir_detail
import com.haithamassoli.aywabayan.ui.resources.downloads_delete_tajweed
import com.haithamassoli.aywabayan.ui.resources.downloads_delete_tajweed_detail
import com.haithamassoli.aywabayan.ui.resources.listening_remove_confirm
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_delete_confirm
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_delete_title
import org.jetbrains.compose.resources.stringResource
import com.haithamassoli.aywabayan.core.practice.Reciter as Voice

/** What the downloads screen deletes, once the reader confirms it: a deleted download has to be fetched again. */
internal sealed interface Removal {
    /**
     * What it would delete is still on the device. It may go meanwhile (a download deleted from the listening
     * sheet): the dialog then closes, as nothing is left to confirm.
     */
    fun pending(downloads: Downloads): Boolean

    data class Reciter(
        val reciter: Voice,
    ) : Removal {
        override fun pending(downloads: Downloads) = downloads.reciters.any { it.reciter == reciter && it.onDevice }
    }

    data class Tafsir(
        val tafsir: DownloadableTafsir,
    ) : Removal {
        override fun pending(downloads: Downloads) =
            downloads.tafsirs.any { (book, state) -> book == tafsir && state.onDevice }
    }

    data object Tajweed : Removal {
        override fun pending(downloads: Downloads) = downloads.tajweed.onDevice
    }

    /** Every download of the [tab]'s kind. */
    data class All(
        val tab: DownloadsTab,
    ) : Removal {
        override fun pending(downloads: Downloads) =
            when (tab) {
                DownloadsTab.RECITATIONS -> downloads.reciters.any { it.onDevice }
                DownloadsTab.TAFSIRS -> downloads.tafsirs.any { it.second.onDevice }
            }
    }
}

@Composable
internal fun RemovalDialog(
    removal: Removal,
    usage: DownloadsUsage,
    pending: Boolean,
    dismiss: () -> Unit,
    confirm: () -> Unit,
) {
    val onDismiss by rememberUpdatedState(dismiss)
    LaunchedEffect(pending) { if (!pending) onDismiss() }
    val colors = AyWaBayanThemeTokens.colors
    AppDialog(
        onDismissRequest = dismiss,
        containerColor = colors.dialogBackground,
        title = { Text(removal.title()) },
        text = { Text(removal.detail(usage)) },
        confirmButton = {
            TextButton(onClick = confirm, shapes = ButtonDefaults.shapes()) {
                Text(
                    stringResource(Res.string.study_tafsir_manager_delete_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.saved_cancel), color = colors.tint)
            }
        },
    )
}

@Composable
private fun Removal.title(): String =
    when (this) {
        is Removal.Reciter -> {
            stringResource(Res.string.listening_remove_confirm, reciter.name)
        }

        is Removal.Tafsir -> {
            stringResource(Res.string.study_tafsir_manager_delete_title, tafsir.nameArabic)
        }

        Removal.Tajweed -> {
            stringResource(Res.string.downloads_delete_tajweed)
        }

        is Removal.All -> {
            stringResource(
                when (tab) {
                    DownloadsTab.RECITATIONS -> Res.string.downloads_delete_all_recitations
                    DownloadsTab.TAFSIRS -> Res.string.downloads_delete_all_tafsirs
                },
            )
        }
    }

/**
 * Deleting everything says how much space it frees; deleting one says only that it has to be fetched again, in the
 * gender of what is deleted: a recitation (تلاوة) or a tafsir (تفسير). The tajweed mushaf says what stays: its pages
 * open without their colours.
 */
@Composable
private fun Removal.detail(usage: DownloadsUsage): String =
    when (this) {
        is Removal.All -> {
            val freed = if (tab == DownloadsTab.RECITATIONS) usage.recitations else usage.tafsirs
            stringResource(Res.string.downloads_delete_all_detail, storageSize(freed))
        }

        is Removal.Reciter -> {
            stringResource(Res.string.downloads_delete_recitation_detail)
        }

        is Removal.Tafsir -> {
            stringResource(Res.string.downloads_delete_tafsir_detail)
        }

        Removal.Tajweed -> {
            stringResource(Res.string.downloads_delete_tajweed_detail)
        }
    }
