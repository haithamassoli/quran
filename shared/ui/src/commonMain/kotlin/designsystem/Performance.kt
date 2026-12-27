package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

// The hooks the Android Macrobenchmarks (apps/benchmark) measure the app by. On iOS they mark nothing yet, and on
// Android they only mark the trace and tell the system when startup is done. The one thing the app itself does by them
// is to hold back work until the first screen is there ([awaitFullyDrawn]).

/**
 * Runs [block] inside a trace section called [name], which Macrobenchmark's TraceSectionMetric and Perfetto see.
 * The benchmarks look sections up by name, so keep the names stable. [block] must not suspend: a section begins
 * and ends on the same thread.
 */
internal expect inline fun <T> traceSection(
    name: String,
    block: () -> T,
): T

/** Tells the system that the first screen is fully drawn once [ready]. */
@Composable
internal expect fun ReportToSystemWhen(ready: Boolean)

/**
 * Reports the first screen as fully drawn (Android's time to full display) once [ready]: the reader's first page
 * with its images, or a pack state that will not change by itself. A screen that calls this with `false` holds
 * the report back until it turns `true`. Only the first report counts; later calls cost a check.
 */
@Composable
internal fun ReportFullyDrawnWhen(ready: Boolean) {
    ReportToSystemWhen(ready)
    LaunchedEffect(ready) {
        if (!ready || fullyDrawn.value) return@LaunchedEffect
        // The next frame begins once this one, which draws the screen, is on its way.
        withFrameNanos {}
        fullyDrawn.value = true
    }
}

/**
 * Returns once the first screen is fully drawn, at once in a process that drew it before. For what the reader does not
 * wait for, which would otherwise take the main thread from the page they do wait for. [atMost]: a start may lead to a
 * screen that never reports, such as the tour, or to a page that cannot be read.
 */
internal suspend fun awaitFullyDrawn(atMost: Duration = MOST_WAITED) {
    withTimeoutOrNull(atMost) { fullyDrawn.first { it } }
}

private val fullyDrawn = MutableStateFlow(false)

private val MOST_WAITED = 2.seconds
