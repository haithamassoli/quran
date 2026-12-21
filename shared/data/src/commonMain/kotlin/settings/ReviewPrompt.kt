package com.haithamassoli.aywabayan.data.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/**
 * What the app remembers to decide when to show the store's own review prompt: the days the reader opened the
 * reader, and when the app last asked. Days are local calendar days, counted from 1970-01-01, so a reader who
 * travels across time zones counts a day at most twice.
 *
 * The rule itself (how many days, how long apart) lives with the prompt in `shared/ui` (`settings/ReviewPrompt.kt`);
 * this is only what it needs to read back on the next launch.
 */
@Serializable
data class ReviewPromptRecord(
    /** The first day the reader was seen, `null` before the first launch that recorded one. */
    val firstDay: Long? = null,
    /** The last day the reader was seen, so a second launch on the same day does not count again. */
    val lastDay: Long? = null,
    /** How many different days the reader opened the reader. */
    val activeDays: Int = 0,
    /** The day the app last asked, `null` if it never did. */
    val askedDay: Long? = null,
    /** The reader opened the store from «قيّم التطبيق»: the app does not ask on its own any more. */
    val storeOpened: Boolean = false,
)

/** Where [ReviewPromptRecord] is kept. */
interface ReviewPromptSettings {
    val reviewPrompt: Flow<ReviewPromptRecord>

    /** Changes the record in one transaction: two launches on the same day must not both count it. */
    suspend fun updateReviewPrompt(transform: (ReviewPromptRecord) -> ReviewPromptRecord)
}
