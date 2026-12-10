package com.haithamassoli.aywabayan.ui.designsystem

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.runtime.Composable
import androidx.tracing.trace

internal actual inline fun <T> traceSection(
    name: String,
    block: () -> T,
): T = trace(name, block)

@Composable
internal actual fun ReportFullyDrawnWhen(ready: Boolean) {
    ReportDrawnWhen { ready }
}
