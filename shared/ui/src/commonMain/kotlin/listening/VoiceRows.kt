package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.listening.Excerpt
import com.haithamassoli.aywabayan.core.practice.Reciter

/** What the rows of the voices show of the recitation, and what they do. [done] closes the list after a choice. */
internal class VoiceRows(
    val state: ListeningState,
    private val controller: ListeningController,
    private val done: () -> Unit,
) {
    fun choose(reciter: Reciter) {
        controller.selectReciter(reciter)
        done()
    }

    fun play(excerpt: Excerpt) {
        controller.playExcerpt(excerpt)
        done()
    }

    fun star(reciter: Reciter) = controller.toggleFavorite(reciter)

    fun star(excerpt: Excerpt) = controller.toggleFavorite(excerpt)

    fun isHeard(reciter: Reciter): Boolean = state.excerpt == null && reciter == state.reciter

    fun isHeard(excerpt: Excerpt): Boolean = excerpt == state.excerpt?.excerpt
}
