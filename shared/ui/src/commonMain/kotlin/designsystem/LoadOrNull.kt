package com.haithamassoli.aywabayan.ui.designsystem

import co.touchlab.kermit.Logger
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs [block] and returns its result, or logs and returns `null` when it throws. Study content and the search are
 * extras on top of the mushaf, so a broken or missing pack degrades the sheet or the search instead of crashing
 * them. Cancellation is rethrown so a closed sheet stops its work.
 */
internal suspend fun <T> Logger.loadOrNull(
    what: String,
    block: suspend () -> T,
): T? =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        w(e) { "Could not load $what" }
        null
    }
