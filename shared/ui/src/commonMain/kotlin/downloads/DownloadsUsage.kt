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
import com.haithamassoli.aywabayan.ui.resources.tajweed_mode
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// The space the downloads take, at the head of the downloads screen.

/** What the downloads of each kind take on the device, in bytes. */
internal data class DownloadsUsage(
    val recitations: Long,
    val tafsirs: Long,
    val tajweed: Long,
) {
    val total: Long get() = recitations + tafsirs + tajweed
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
        val kinds =
            listOf(
                Kind(Res.string.downloads_recitations, usage.recitations, scheme.primary),
                Kind(Res.string.downloads_tafsirs, usage.tafsirs, scheme.tertiary),
                Kind(Res.string.tajweed_mode, usage.tajweed, scheme.onSurfaceVariant),
            )
        UsageBar(kinds, usage.total)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // A third each, so a narrow pane wraps them alike instead of squeezing the last one.
            kinds.forEach { Legend(it, Modifier.weight(1f)) }
        }
    }
}

/** One kind of download in the card: its name, what it takes and the colour that stands for it. */
private class Kind(
    val label: StringResource,
    val bytes: Long,
    val color: Color,
)

/** Each kind's part of the total, at least a sliver when it has anything, so a small one is still seen. */
@Composable
private fun UsageBar(
    kinds: List<Kind>,
    total: Long,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        kinds.filter { it.bytes > 0 }.forEach {
            val share = (it.bytes.toFloat() / total).coerceIn(MIN_SHARE, 1f)
            Box(Modifier.weight(share).fillMaxHeight().background(it.color, CircleShape))
        }
    }
}

/**
 * A kind's colour, name and size, the size on a line of its own: a separator between a name and a number in
 * Arabic-Indic digits reads as one more digit («٠»).
 */
@Composable
private fun Legend(
    kind: Kind,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.padding(top = 5.dp).size(10.dp).background(kind.color, CircleShape))
        Column {
            Text(
                stringResource(kind.label),
                style = MaterialTheme.typography.labelMedium,
                color = AyWaBayanThemeTokens.colors.secondaryText,
            )
            Text(
                if (kind.bytes > 0) storageSize(kind.bytes) else stringResource(Res.string.downloads_none),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** A size on the device in Arabic digits, e.g. «١٫٢ ميغابايت». */
@Composable
internal fun storageSize(bytes: Long): String {
    val (amount, unit) = fileSize(bytes)
    return stringResource(unit, amount.arabicNumber())
}

/**
 * [bytes] as a number, with ASCII digits and a dot, and the text of its unit. A few megabytes keep a tenth, so 1.2 MB
 * does not read as 1 MB, and so do gigabytes unless they are whole. Truncated rather than rounded, and in integer
 * arithmetic, so a size reads the same on every platform.
 */
internal fun fileSize(bytes: Long): Pair<String, StringResource> =
    when {
        bytes < MEGABYTE -> "${bytes / KILOBYTE}" to Res.string.study_tafsir_manager_size_kb
        bytes < FEW_MEGABYTES -> tenths(bytes, MEGABYTE) to Res.string.study_tafsir_manager_size_mb
        bytes < GIGABYTE -> "${bytes / MEGABYTE}" to Res.string.study_tafsir_manager_size_mb
        else -> tenths(bytes, GIGABYTE).removeSuffix(".0") to Res.string.downloads_size_gb
    }

private fun tenths(
    bytes: Long,
    unit: Long,
): String = (bytes * TENTHS / unit).let { "${it / TENTHS}.${it % TENTHS}" }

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
private const val KILOBYTE = 1024L
private const val MEGABYTE = 1024 * KILOBYTE
private const val FEW_MEGABYTES = 10 * MEGABYTE
private const val GIGABYTE = 1024 * MEGABYTE

/** The smallest part of the bar a kind with anything on the device takes, so a few megabytes are still seen. */
private const val MIN_SHARE = 0.04f
