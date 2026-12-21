package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.settings.ReviewPromptRecord
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.koin.compose.koinInject
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/**
 * «قيّم التطبيق», in two ways.
 *
 * - **The row in Settings** opens the app's page in the store, on its review form where the store has one
 *   ([rememberStoreReview]). Google and Apple both ask apps not to put their review prompt behind a button: the
 *   system may show nothing, and the reader who tapped would be left wondering.
 * - **On its own**, the system's review prompt (Play In-App Review, `SKStoreReviewController`), on the reader after
 *   a quiet stretch of reading ([ReviewPromptEffect]), and only for a reader who has kept coming back: at least
 *   [MIN_ACTIVE_DAYS] different days over at least [MIN_DAYS_KNOWN] days, and never twice within
 *   [DAYS_BETWEEN_ASKS]. A reader who opened the store from Settings is not asked again. The system has its own
 *   quota on top of this (Apple: three times a year), so asking here is a request it may ignore.
 */
internal object ReviewPrompt {
    const val MIN_ACTIVE_DAYS = 5
    const val MIN_DAYS_KNOWN = 7
    const val DAYS_BETWEEN_ASKS = 120

    /** How long the reader reads undisturbed before the prompt may show: never on opening the app. */
    val QUIET_READING = 2.minutes
}

/** The record after the reader opened the reader on [today]: a new day counts once. */
internal fun ReviewPromptRecord.seenOn(today: Long): ReviewPromptRecord {
    val last = lastDay
    // A clock set back counts nothing rather than a day already counted.
    if (last != null && today <= last) return this
    return copy(firstDay = firstDay ?: today, lastDay = today, activeDays = activeDays + 1)
}

/** Whether the app may ask on [today]. */
internal fun ReviewPromptRecord.dueOn(today: Long): Boolean {
    val first = firstDay ?: return false
    // A clock set back after an ask (or a flight across the date line) waits too: the rest is never shortened.
    val rested = askedDay.let { it == null || today - it >= ReviewPrompt.DAYS_BETWEEN_ASKS }
    return !storeOpened &&
        activeDays >= ReviewPrompt.MIN_ACTIVE_DAYS &&
        today - first >= ReviewPrompt.MIN_DAYS_KNOWN &&
        rested
}

private fun today(): Long = Clock.System.todayIn(TimeZone.currentSystemDefault()).toEpochDays()

/**
 * Counts each day the reader comes to the front, and asks for a review once [calm] has held for
 * [ReviewPrompt.QUIET_READING] with the app in front, if [dueOn] says so. [calm] is false while the reader is busy
 * with something the prompt would interrupt (memorization, reading aloud, the search, a sheet); each time it becomes
 * true the wait starts again. Leaving the front or losing [calm] also cancels a request still waiting on the store.
 */
@Composable
internal fun ReviewPromptEffect(
    calm: Boolean,
    settings: SettingsRepository = koinInject(),
) {
    val request by rememberUpdatedState(rememberReviewRequester())
    val owner = LocalLifecycleOwner.current
    // On every return to the front, not once per composition: the reader screen can stay composed for days.
    LaunchedEffect(owner, settings) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            attemptOrNull({ settings.updateReviewPrompt { it.seenOn(today()) } }) { error ->
                Logger.w(error) { "Could not count the day for the review prompt" }
            }
        }
    }
    LaunchedEffect(calm, owner, settings) {
        if (!calm) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(ReviewPrompt.QUIET_READING)
            val day = today()
            var due = false
            val saved =
                attemptOrNull({
                    settings.updateReviewPrompt { record ->
                        // The day counts here too, for a reader who kept the app open past midnight.
                        val seen = record.seenOn(day)
                        due = seen.dueOn(day)
                        if (due) seen.copy(askedDay = day) else seen
                    }
                }) { error -> Logger.w(error) { "Could not save the review prompt record" } } != null
            // Asked only once the day is saved: a failed write must not let the prompt come back at every launch.
            if (saved && due) request()
        }
    }
}

/**
 * Returns what the row «قيّم التطبيق» does: opens the store and remembers that the reader went there, so the app
 * does not ask on its own any more.
 */
@Composable
internal fun rememberStoreReview(settings: SettingsRepository = koinInject()): () -> Unit {
    val open = rememberStoreOpener()
    val scope = rememberCoroutineScope()
    return remember(open, scope, settings) {
        {
            // Only a store that opened counts: a reader who never got there may still be asked later.
            open {
                scope.launch {
                    attemptOrNull({ settings.updateReviewPrompt { it.copy(storeOpened = true) } }) { error ->
                        Logger.w(error) { "Could not remember the store visit" }
                    }
                }
            }
        }
    }
}

/**
 * Returns a function that shows the system's review prompt over the app. The system decides whether it shows: it
 * may not, and the app never learns which (both platforms keep that private), so nothing follows it. It suspends
 * while the store prepares the prompt, and a caller cancelled meanwhile shows nothing.
 */
@Composable
internal expect fun rememberReviewRequester(): suspend () -> Unit

/**
 * Returns a function that opens the app's page in the store of this platform, on the review form where it can, and
 * calls `opened` once the store is open; never when no app could open it.
 */
@Composable
internal expect fun rememberStoreOpener(): (opened: () -> Unit) -> Unit
