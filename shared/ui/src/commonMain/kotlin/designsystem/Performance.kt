package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable

// The hooks the Android Macrobenchmarks (apps/benchmark) measure the app by. They do no work of their own: on
// iOS they do nothing yet, and on Android they only mark the trace and tell the system when startup is done.

/**
 * Runs [block] inside a trace section called [name], which Macrobenchmark's TraceSectionMetric and Perfetto see.
 * The benchmarks look sections up by name, so keep the names stable. [block] must not suspend: a section begins
 * and ends on the same thread.
 */
internal expect inline fun <T> traceSection(
    name: String,
    block: () -> T,
): T

/**
 * Reports the first screen as fully drawn (Android's time to full display) once [ready]: the reader's first page
 * with its images, or a pack state that will not change by itself. A screen that calls this with `false` holds
 * the report back until it turns `true`. Only the first report counts; later calls cost a check.
 */
@Composable
internal expect fun ReportFullyDrawnWhen(ready: Boolean)
