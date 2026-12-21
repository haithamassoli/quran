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
    val rested = askedDay.let { it == null || today - it >= ReviewPrompt.DAYS_BETWEEN_ASKS || today < it }
    return !storeOpened &&
        activeDays >= ReviewPrompt.MIN_ACTIVE_DAYS &&
        today - first >= ReviewPrompt.MIN_DAYS_KNOWN &&
        rested
}

private fun today(): Long = Clock.System.todayIn(TimeZone.currentSystemDefault()).toEpochDays()

/**
 * Counts the day the reader is opened, and asks for a review once [calm] has held for [ReviewPrompt.QUIET_READING]
 * with the app in front, if [dueOn] says so. [calm] is false while the reader is busy with something the prompt
 * would interrupt (memorization, reading aloud, the search, a sheet); each time it becomes true the wait starts again.
 */
@Composable
internal fun ReviewPromptEffect(
    calm: Boolean,
    settings: SettingsRepository = koinInject(),
) {
    val request by rememberUpdatedState(rememberReviewRequester())
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(settings) {
        attemptOrNull({ settings.updateReviewPrompt { it.seenOn(today()) } }) { error ->
            Logger.w(error) { "Could not count the day for the review prompt" }
        }
    }
    LaunchedEffect(calm, owner, settings) {
        if (!calm) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(ReviewPrompt.QUIET_READING)
            val day = today()
            var ask = false
            attemptOrNull({
                settings.updateReviewPrompt { record ->
                    ask = record.dueOn(day)
                    if (ask) record.copy(askedDay = day) else record
                }
            }) { error -> Logger.w(error) { "Could not read the review prompt record" } }
            // Asked only once the day is saved: a failed write must not let the prompt come back at every launch.
            if (ask) request()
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
            open()
            scope.launch {
                attemptOrNull({ settings.updateReviewPrompt { it.copy(storeOpened = true) } }) { error ->
                    Logger.w(error) { "Could not remember the store visit" }
                }
            }
        }
    }
}

/**
 * Returns a function that shows the system's review prompt over the app. The system decides whether it shows: it
 * may not, and the app never learns which (both platforms keep that private), so nothing follows it.
 */
@Composable
internal expect fun rememberReviewRequester(): () -> Unit

/** Returns a function that opens the app's page in the store of this platform, on the review form where it can. */
@Composable
internal expect fun rememberStoreOpener(): () -> Unit
