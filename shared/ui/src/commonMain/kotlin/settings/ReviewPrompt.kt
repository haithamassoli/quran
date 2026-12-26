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
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.wird.WirdCounter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * «قيّم التطبيق», in two ways.
 *
 * - **The row in Settings** opens the app's page in the store, on its review form where the store has one
 *   ([rememberStoreReview]). Google and Apple both ask apps not to put their review prompt behind a button: the
 *   system may show nothing, and the reader who tapped would be left wondering.
 * - **On its own**, the system's review prompt (Play In-App Review, `SKStoreReviewController`), never in the middle
 *   of the recitation: a quiet stretch of reading, the day's wird or the day's memorization earns it, and it waits
 *   for a rest ([ReviewMoments]). The rest is the page once «أتممت وردك اليوم» was read there ([ReviewPromptEffect]),
 *   the end of the memorization, the index, or a screen the reader left the page for ([ReviewRestEffect]). Only for a
 *   reader who has kept coming back: at least [MIN_ACTIVE_DAYS] different days over at least [MIN_DAYS_KNOWN] days,
 *   and never twice within [DAYS_BETWEEN_ASKS]. A reader who opened the store from Settings is not asked again. The
 *   system has its own quota on top of this (Apple: three times a year), so asking here is a request it may ignore.
 */
internal object ReviewPrompt {
    const val MIN_ACTIVE_DAYS = 3
    const val MIN_DAYS_KNOWN = 5
    const val DAYS_BETWEEN_ASKS = 60

    /** How long the reader reads undisturbed before the next rest may ask: never on opening the app. */
    val QUIET_READING = 2.minutes

    /** Longer than «أتممت وردك اليوم، تقبّل الله» stays: the prompt must not cover it. */
    val AFTER_NOTICE = 5.seconds

    /** How long a rest lasts before it asks: passing through is not one. */
    val REST = 2.seconds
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

/**
 * Counts each day the reader comes to the front, and earns the prompt once [calm] has held for
 * [ReviewPrompt.QUIET_READING] or the day's wird is done. Only the wird asks over the page, and only if [calm] still
 * holds once its message is gone; anything else waits for a rest. [calm] is false while the reader is busy with
 * something the prompt would interrupt (memorization, reading aloud, listening, the automatic scroll, the search, a
 * sheet); each time it becomes true the wait starts again.
 */
@Composable
internal fun ReviewPromptEffect(
    calm: Boolean,
    moments: ReviewMoments = koinInject(),
    wird: WirdCounter = koinInject(),
) {
    val prepare by rememberUpdatedState(rememberReviewRequester())
    val owner = LocalLifecycleOwner.current
    // On every return to the front, not once per composition: the reader screen can stay composed for days.
    LaunchedEffect(owner, moments) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { moments.seen() }
    }
    // Also for a wird done while the page moved by itself, or as the reader left it: the next rest asks.
    LaunchedEffect(wird, moments) { wird.finished.collect { moments.earn() } }
    LaunchedEffect(calm, owner, wird, moments) {
        if (!calm) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            launch {
                delay(ReviewPrompt.QUIET_READING)
                moments.earn()
            }
            wird.finished.collectLatest {
                delay(ReviewPrompt.AFTER_NOTICE)
                moments.ask(prepare)
            }
        }
    }
}

/**
 * Asks for a review once [resting] has held for [ReviewPrompt.REST] with the app in front, if a reading earned it.
 * Leaving the front or the rest also cancels a request still waiting on the store.
 */
@Composable
internal fun ReviewRestEffect(
    resting: Boolean,
    moments: ReviewMoments = koinInject(),
) {
    val prepare by rememberUpdatedState(rememberReviewRequester())
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(resting, owner, moments) {
        if (!resting) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(ReviewPrompt.REST)
            moments.ask(prepare)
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
                    Logger.attempt("remember the store visit") {
                        settings.updateReviewPrompt { it.copy(storeOpened = true) }
                    }
                }
            }
        }
    }
}

/**
 * Returns a function that gets the system's review prompt ready and returns what shows it over the app, or `null`
 * when there is none to show. The system decides whether it shows: it may not, and the app never learns which (both
 * platforms keep that private), so nothing follows it. It suspends while the store prepares the prompt, and a caller
 * cancelled meanwhile shows nothing.
 */
@Composable
internal expect fun rememberReviewRequester(): suspend () -> (() -> Unit)?

/**
 * Returns a function that opens the app's page in the store of this platform, on the review form where it can, and
 * calls `opened` once the store is open; never when no app could open it.
 */
@Composable
internal expect fun rememberStoreOpener(): (opened: () -> Unit) -> Unit
