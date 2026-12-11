package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable

// Nothing measures the iOS app through these yet; os_signpost intervals would go here.

internal actual inline fun <T> traceSection(
    name: String,
    block: () -> T,
): T = block()

@Composable
internal actual fun ReportFullyDrawnWhen(ready: Boolean) = Unit
