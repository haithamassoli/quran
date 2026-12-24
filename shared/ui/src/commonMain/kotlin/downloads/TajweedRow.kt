package com.haithamassoli.aywabayan.ui.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.listening.error
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_cancel
import com.haithamassoli.aywabayan.ui.resources.downloads_delete
import com.haithamassoli.aywabayan.ui.resources.downloads_delete_tajweed_failed
import com.haithamassoli.aywabayan.ui.resources.downloads_download
import com.haithamassoli.aywabayan.ui.resources.downloads_downloading
import com.haithamassoli.aywabayan.ui.resources.downloads_partial
import com.haithamassoli.aywabayan.ui.resources.downloads_paused
import com.haithamassoli.aywabayan.ui.resources.downloads_resume
import com.haithamassoli.aywabayan.ui.resources.downloads_tajweed_changed
import com.haithamassoli.aywabayan.ui.resources.downloads_tajweed_complete
import com.haithamassoli.aywabayan.ui.resources.downloads_tajweed_note
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.listening_download_failed
import com.haithamassoli.aywabayan.ui.resources.tajweed_mode
import org.jetbrains.compose.resources.stringResource

/**
 * The whole tajweed mushaf, on a row of its own: over the tabs of the downloads screen, as it is one thing and not a
 * list, and in the key of its colours, where a reader who looks for them finds it.
 */
@Composable
internal fun TajweedRow(
    status: TajweedStatus,
    actions: TajweedActions,
    modifier: Modifier = Modifier,
    colors: ListItemColors = settingsItemColors(),
) {
    val name = stringResource(Res.string.tajweed_mode)
    SegmentedListItem(
        modifier = modifier,
        shapes = ListItemDefaults.segmentedShapes(0, 1),
        colors = colors,
        verticalAlignment = Alignment.CenterVertically,
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tajweedNote(status))
                val error =
                    when {
                        status.removalFailed -> Res.string.downloads_delete_tajweed_failed
                        status.failed -> Res.string.listening_download_failed
                        else -> null
                    }
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                if (status.saved.changed > 0 && !status.active) {
                    Text(stringResource(Res.string.downloads_tajweed_changed))
                }
                if (status.active) {
                    LinearWavyProgressIndicator(
                        progress = { status.saved.pages.toFloat() / Mushaf.PAGE_COUNT },
                        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                    )
                }
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (status.active) {
                    ActionButton(
                        Res.drawable.ic_study_close,
                        stringResource(Res.string.downloads_cancel, name),
                        actions.cancel,
                    )
                } else {
                    if (!status.complete) {
                        val label = if (status.onDevice) Res.string.downloads_resume else Res.string.downloads_download
                        DownloadButton(stringResource(label, name), actions.download)
                    }
                    if (status.onDevice) {
                        actions.remove?.let { DeleteButton(stringResource(Res.string.downloads_delete, name), it) }
                    }
                }
            }
        },
    ) {
        Text(name, style = MaterialTheme.typography.titleMediumEmphasized)
    }
}

/** The second line of the tajweed mushaf: what its download gives and costs, how far it got, or what it takes. */
@Composable
private fun tajweedNote(status: TajweedStatus): String {
    val percent = (status.saved.pages * PERCENT / Mushaf.PAGE_COUNT).coerceIn(0, PERCENT).toArabicIndicDigits()
    val size = storageSize(status.saved.bytes)
    return when {
        status.active -> {
            stringResource(Res.string.downloads_downloading, percent)
        }

        status.complete || status.onlyChangedLeft -> {
            stringResource(Res.string.downloads_tajweed_complete, size)
        }

        status.onDevice -> {
            stringResource(
                Res.string.downloads_partial,
                size,
                stringResource(Res.string.downloads_paused, percent),
            )
        }

        else -> {
            stringResource(Res.string.downloads_tajweed_note, storageSize(TAJWEED_BYTES))
        }
    }
}
