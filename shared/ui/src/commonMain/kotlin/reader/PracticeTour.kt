package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What the tour asks the reader to do, in order, on the real page. */
internal enum class CoachStep { PEEK, AYAH, MARK, STEP }

/**
 * The first-visit tour of the memorization mode. It moves on only when the reader has done what the current step
 * asks, so they learn each gesture by using it; [finished] remembers that the tour is over.
 */
internal class PracticeTour(
    start: CoachStep?,
    private val moved: (CoachStep?) -> Unit,
    private val finished: () -> Unit,
) {
    /** The step on screen; `null` once the reader finished or skipped the tour. */
    var step by mutableStateOf(start)
        private set

    private fun go(next: CoachStep?) {
        step = next
        moved(next)
    }

    fun learned(done: CoachStep) {
        if (step != done) return
        val next = CoachStep.entries.getOrNull(done.ordinal + 1)
        if (next == null) finish() else go(next)
    }

    fun finish() {
        go(null)
        finished()
    }

    /** Follows the settings: replaying the tour there starts it again here. */
    fun sync(introduced: Boolean) {
        if (introduced) {
            if (step != null) go(null)
        } else if (step == null) {
            go(CoachStep.entries.first())
        }
    }
}
