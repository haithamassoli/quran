package com.haithamassoli.aywabayan.ui.designsystem

import kotlinx.coroutines.CompletableDeferred

/**
 * The reader's answer to a screen of the system, such as a file picker, which Android hands to a callback and not to
 * the one who asked. One question waits at a time: a new one answers the one before it with [none].
 */
internal class PendingAnswer<T>(
    private val none: T,
) {
    private var waiting: CompletableDeferred<T>? = null

    /** Opens the screen with [show] and waits for [answer]. */
    suspend fun ask(show: () -> Unit): T {
        answer(none)
        val asked = CompletableDeferred<T>()
        waiting = asked
        show()
        return asked.await()
    }

    fun answer(value: T) {
        waiting?.complete(value)
        waiting = null
    }
}
