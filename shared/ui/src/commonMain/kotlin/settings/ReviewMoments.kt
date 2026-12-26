package com.haithamassoli.aywabayan.ui.settings

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.settings.ReviewPromptSettings
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * Keeps the store's review prompt from the reading that earned it to a place where the reader rests. One for the
 * whole app: the reading happens on the reader screen, and the rest is often on another one, when the reader screen
 * is gone. Not saved: a reading of before the app closed is no reason to ask as it opens.
 *
 * @param reciting whether a recitation plays, which goes on under every screen and which the prompt must not cover.
 */
internal class ReviewMoments(
    private val settings: ReviewPromptSettings,
    private val logger: Logger,
    private val reciting: () -> Boolean,
    private val today: () -> Long = ::localToday,
) {
    private var earned = false

    /** The reader read a while, or finished what they set out to do: the next rest may ask. */
    fun earn() {
        earned = true
    }

    /** The app came to the front. */
    suspend fun seen() =
        logger.attempt("count the day for the review prompt") {
            settings.updateReviewPrompt { it.seenOn(today()) }
        }

    /**
     * Asks if a reading earned it and [dueOn] agrees. [prepare] gets the prompt ready and returns what shows it, or
     * `null` when the store has none. The day is saved between the two: a rest cut short while the store still
     * prepares keeps its turn, and a prompt whose day could not be saved is not shown, or it would come back at every
     * rest.
     */
    suspend fun ask(prepare: suspend () -> (() -> Unit)?) {
        if (!earned || reciting()) return
        val day = today()
        // The day counts here too, for a reader who kept the app open past midnight.
        val due =
            attemptOrNull({
                settings.reviewPrompt
                    .first()
                    .seenOn(day)
                    .dueOn(day)
            }) { error ->
                logger.w(error) { "Could not read the review prompt record" }
            }
        val show = if (due == true) prepare() else null
        // Settled either way. A caller cancelled before this line leaves it earned for the next rest.
        earned = false
        if (show == null) return
        logger.attempt("save the day of the review prompt") {
            settings.updateReviewPrompt { it.seenOn(day).copy(askedDay = day) }
            show()
        }
    }
}

private fun localToday(): Long = Clock.System.todayIn(TimeZone.currentSystemDefault()).toEpochDays()
