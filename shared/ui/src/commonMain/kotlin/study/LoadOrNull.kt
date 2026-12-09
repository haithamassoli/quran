package io.github.haithamassoli44.quran.ui.study

import co.touchlab.kermit.Logger
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs [block] and returns its result, or logs and returns `null` when it throws. Study content is optional
 * extra information on top of the mushaf, so a broken or missing pack degrades the sheet instead of crashing it.
 * Cancellation is rethrown so a closed sheet stops its work.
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
