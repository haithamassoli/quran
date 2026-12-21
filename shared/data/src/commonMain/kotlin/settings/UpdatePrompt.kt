package com.haithamassoli.aywabayan.data.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/**
 * The reader's answer to the last update offer: which version they put off, and when. The rule (how long «لاحقًا»
 * lasts) lives with the prompt in `shared/ui` (`settings/UpdatePrompt.kt`).
 *
 * A version is what the store calls it: the version code on Google Play, the version name on the App Store.
 */
@Serializable
data class UpdatePromptRecord(
    /** The version the reader last put off, `null` if they never did. */
    val laterVersion: String? = null,
    /** When they put it off, in milliseconds since 1970. */
    val laterAt: Long? = null,
)

/** Where [UpdatePromptRecord] is kept. */
interface UpdatePromptSettings {
    val updatePrompt: Flow<UpdatePromptRecord>

    suspend fun updateUpdatePrompt(transform: (UpdatePromptRecord) -> UpdatePromptRecord)
}
