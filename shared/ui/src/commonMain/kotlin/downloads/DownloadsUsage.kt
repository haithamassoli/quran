package com.haithamassoli.aywabayan.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.ui.designsystem.arabicNumber
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asPlain
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_none
import com.haithamassoli.aywabayan.ui.resources.downloads_nothing
import com.haithamassoli.aywabayan.ui.resources.downloads_recitations
import com.haithamassoli.aywabayan.ui.resources.downloads_size_and_download
import com.haithamassoli.aywabayan.ui.resources.downloads_size_gb
import com.haithamassoli.aywabayan.ui.resources.downloads_tafsirs
import com.haithamassoli.aywabayan.ui.resources.downloads_used
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_size_kb
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_size_mb
import com.haithamassoli.aywabayan.ui.study.tafsir.FileSize
import com.haithamassoli.aywabayan.ui.study.tafsir.fileSize
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// The space the downloads take, at the head of the downloads screen.

/** What the downloads of each kind take on the device, in bytes. */
internal data class DownloadsUsage(
    val recitations: Long,
    val tafsirs: Long,
) {
    val total: Long get() = recitations + tafsirs
}

/** How much the downloads take: the total, a bar split by kind, and each kind's share under it. */
@Composable
internal fun UsageCard(usage: DownloadsUsage) {
    val colors = AyWaBayanThemeTokens.colors
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(colors.secondaryGroupedBackground)
            .padding(20.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(Res.string.downloads_used),
            style = MaterialTheme.typography.labelLarge,
            color = colors.secondaryText,
        )
        if (usage.total == 0L) {
            Text(stringResource(Res.string.downloads_nothing), style = MaterialTheme.typography.bodyLarge)
            return@Column
        }
        Text(storageSize(usage.total), style = MaterialTheme.typography.headlineMediumEmphasized.asPlain())
        UsageBar(usage, scheme.primary, scheme.tertiary)
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            // Half each, so a narrow pane wraps both alike instead of squeezing the second one.
            Legend(scheme.primary, Res.string.downloads_recitations, usage.recitations, Modifier.weight(1f))
            Legend(scheme.tertiary, Res.string.downloads_tafsirs, usage.tafsirs, Modifier.weight(1f))
        }
    }
}

/** Each kind's part of the total, at least a sliver when it has anything, so a small one is still seen. */
@Composable
private fun UsageBar(
    usage: DownloadsUsage,
    recitations: Color,
    tafsirs: Color,
) {
    val share = (usage.recitations.toFloat() / usage.total).coerceIn(0f, 1f)
    Row(
        Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (usage.recitations > 0) {
            Box(Modifier.weight(share.coerceAtLeast(MIN_SHARE)).fillMaxHeight().background(recitations, CircleShape))
        }
        if (usage.tafsirs > 0) {
            Box(Modifier.weight((1 - share).coerceAtLeast(MIN_SHARE)).fillMaxHeight().background(tafsirs, CircleShape))
        }
    }
}

/**
 * A kind's colour, name and size, the size on a line of its own: a separator between a name and a number in
 * Arabic-Indic digits reads as one more digit («٠»).
 */
@Composable
private fun Legend(
    color: Color,
    label: StringResource,
    bytes: Long,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.padding(top = 5.dp).size(10.dp).background(color, CircleShape))
        Column {
            Text(
                stringResource(label),
                style = MaterialTheme.typography.labelMedium,
                color = AyWaBayanThemeTokens.colors.secondaryText,
            )
            Text(
                if (bytes > 0) storageSize(bytes) else stringResource(Res.string.downloads_none),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/**
 * A size on the device in Arabic digits, e.g. «١٫٢ ميغابايت»: kilobytes or megabytes ([fileSize]), gigabytes with a
 * tenth from one gigabyte up.
 */
@Composable
internal fun storageSize(bytes: Long): String {
    if (bytes >= BYTES_PER_GB) {
        val tenths = bytes * TENTHS / BYTES_PER_GB
        val amount = if (tenths % TENTHS == 0L) "${tenths / TENTHS}" else "${tenths / TENTHS}.${tenths % TENTHS}"
        return stringResource(Res.string.downloads_size_gb, amount.arabicNumber())
    }
    val size = fileSize(bytes)
    val unit =
        when (size.unit) {
            FileSize.SizeUnit.KB -> Res.string.study_tafsir_manager_size_kb
            FileSize.SizeUnit.MB -> Res.string.study_tafsir_manager_size_mb
        }
    return stringResource(unit, size.amount.arabicNumber())
}

/**
 * What a book that is not on the device costs. Its download is named only when it is far larger than the space the
 * book takes: البحر المحيط comes as 180 MB, of which 33 stay.
 */
@Composable
internal fun bookSize(book: DownloadableTafsir): String {
    val size = storageSize(book.sizeBytes)
    val download = book.quranpedia?.downloadBytes ?: 0L
    if (download < book.sizeBytes * 2) return size
    return stringResource(Res.string.downloads_size_and_download, size, storageSize(download))
}

internal const val PERCENT = 100
private const val TENTHS = 10L
private const val BYTES_PER_GB = 1024L * 1024L * 1024L

/** The smallest part of the bar a kind with anything on the device takes, so a few megabytes are still seen. */
private const val MIN_SHARE = 0.04f
