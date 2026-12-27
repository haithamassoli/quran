package com.haithamassoli.aywabayan.ui.designsystem

import co.touchlab.kermit.Logger
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs [block] and returns its result, or logs and returns `null` when it throws. Study content and the search are
 * extras on top of the mushaf, so a broken or missing pack degrades the sheet or the search instead of crashing
 * them. Cancellation is rethrown so a closed sheet stops its work.
 */
internal suspend fun <T> Logger.loadOrNull(
    what: String,
    block: suspend () -> T,
): T? = attemptOrNull(block) { e -> w(e) { "Could not load $what" } }

/** Runs [block], logging a failure: a write that cannot be made must not stop what comes after it. */
internal suspend fun Logger.attempt(
    what: String,
    block: suspend () -> Unit,
) {
    attemptOrNull(block) { e -> w(e) { "Could not $what" } }
}

/**
 * A failed read or write can be recoverable, but cancellation must still stop the caller. Each feature
 * decides what to report in [onFailure], including which details are safe to log.
 */
internal suspend fun <T> attemptOrNull(
    block: suspend () -> T,
    onFailure: suspend (Exception) -> Unit,
): T? =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // The failure of a load that was left meanwhile comes before its cancellation, and is nobody's answer any more.
        currentCoroutineContext().ensureActive()
        onFailure(e)
        null
    }
