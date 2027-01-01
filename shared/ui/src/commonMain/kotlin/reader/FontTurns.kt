package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * The order in which the pages of the tajweed mushaf ask for their fonts.
 *
 * After a jump the page on screen and its neighbours miss their fonts together. Asked for at once they share the line,
 * and the page the reader looks at comes as late as the last of them. So a page waits until none that is wanted before
 * it is still on its way. The page on screen never waits, and one that was turned to stops waiting. A request under way
 * is left alone: what came of it would be lost.
 */
internal class FontTurns {
    /** Each page on its way, by an object of its own: a page tried again is here before its first try has left. */
    private class Waiting(
        val order: () -> Int,
    )

    private val pages = mutableStateListOf<Waiting>()

    /**
     * Runs [load] for a page whose place is [order], 0 for one on screen; it reads snapshot state, so that the page moves
     * up when the reader turns to it. [load] calls the `turn` it is given before it asks the network, and not at all when
     * the font is on the device.
     */
    suspend fun <T> take(
        order: () -> Int,
        load: suspend (turn: suspend () -> Unit) -> T,
    ): T {
        val page = Waiting(order)
        pages += page
        try {
            return load { awaitTurn(page) }
        } finally {
            pages -= page
        }
    }

    private suspend fun awaitTurn(page: Waiting) {
        if (page.order() == 0) return
        // The pages composed together come here one by one, the page on screen not always first.
        delay(GATHERING)
        // A connection that only trickles keeps nobody waiting for good: the pages then share it after all.
        withTimeoutOrNull(PATIENCE) {
            snapshotFlow {
                val place = page.order()
                pages.none { it.order() < place }
            }.first { it }
        }
    }

    private companion object {
        val GATHERING = 50.milliseconds

        /** As long as a font's own request waits for a byte. */
        val PATIENCE = 20.seconds
    }
}
