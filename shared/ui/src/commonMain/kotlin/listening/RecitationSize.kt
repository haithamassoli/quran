package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.ui.designsystem.arabicNumber
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_download_size_gb
import com.haithamassoli.aywabayan.ui.resources.listening_download_size_mb
import org.jetbrains.compose.resources.stringResource

/** A whole recitation's size, as rough as the measure it is: «١٫٢» gigabytes from one up, else whole megabytes. */
internal data class RecitationSize(
    val amount: String,
    val gigabytes: Boolean,
)

internal fun recitationSize(bytes: Long): RecitationSize {
    val megabytes = bytes / BYTES_PER_MB
    if (megabytes < MB_PER_GB) return RecitationSize(megabytes.coerceAtLeast(1).toString(), gigabytes = false)
    val tenths = bytes * TENTHS / (MB_PER_GB * BYTES_PER_MB)
    val amount = if (tenths % TENTHS == 0L) "${tenths / TENTHS}" else "${tenths / TENTHS}.${tenths % TENTHS}"
    return RecitationSize(amount, gigabytes = true)
}

/** What downloading a whole recitation of [bytes] takes, in words. */
@Composable
internal fun recitationSizeLabel(bytes: Long): String {
    val size = recitationSize(bytes)
    val unit = if (size.gigabytes) Res.string.listening_download_size_gb else Res.string.listening_download_size_mb
    return stringResource(unit, size.amount.arabicNumber())
}

private const val BYTES_PER_MB = 1024L * 1024L
private const val MB_PER_GB = 1024L
private const val TENTHS = 10L
