package com.haithamassoli.aywabayan.ui.reader

/** What the review says of the take before anything else. */
internal enum class TakeOutcome {
    NOTES,

    /** No note on a word, but the reader went on in the twin of a place: not all went well. */
    SLIPS,

    /** The reader said of every note that it is none. Not [CLEAN]: the engine did note something. */
    NONE_LEFT,
    UNHEARD,

    /** No note stands, and whether the reader mixed similar places is not known yet. */
    PENDING,
    CLEAN,
}

/**
 * @param notes the notes that still stand.
 * @param noted the engine noted something, whatever the reader dismissed since.
 * @param slips `null` until they are known.
 * @param heard some of the take was recognized, and not all of it withdrawn.
 */
internal fun takeOutcome(
    notes: Int,
    noted: Boolean,
    slips: Int?,
    heard: Boolean,
): TakeOutcome =
    when {
        notes > 0 -> TakeOutcome.NOTES
        !noted && !heard -> TakeOutcome.UNHEARD
        slips == null -> TakeOutcome.PENDING
        slips > 0 -> TakeOutcome.SLIPS
        noted -> TakeOutcome.NONE_LEFT
        else -> TakeOutcome.CLEAN
    }
