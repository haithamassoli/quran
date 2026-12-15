package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_hidden_feedback
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_last_hidden
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_marked_feedback
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_next_feedback
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_peeked
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_shown
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_unmarked_feedback
import org.jetbrains.compose.resources.StringResource

/** A word of the memorization card: [ayah] and its place in it. */
internal data class WordKey(
    val ayah: Int,
    val index: Int,
)

/**
 * The memorization lesson's sample, in miniature of «وضع الحفظ»: which words show and why, and the line that says
 * what the last tap did. Kept in memory only; the tour saves no marks.
 */
@Stable
internal class MemorizeCard {
    /** The word shown for a moment; the lesson clears it after two seconds. */
    var peek by mutableStateOf<WordKey?>(null)
        private set
    var marked by mutableStateOf(emptySet<WordKey>())
        private set

    /** Ayahs opened by their number. */
    var pinned by mutableStateOf(emptySet<Int>())
        private set

    /** How many ayahs ＋ has shown, from the first of [AYAHS]. */
    var revealed by mutableIntStateOf(0)
        private set
    var feedback by mutableStateOf<StringResource?>(null)
        private set

    fun isOpen(ayah: Int): Boolean = ayah in pinned || AYAHS.indexOf(ayah) < revealed

    fun isShown(word: WordKey): Boolean = isOpen(word.ayah) || peek == word

    /** A peek is drawn in the tint colour; a word that is open anyway is not a peek. */
    fun isPeeking(word: WordKey): Boolean = peek == word && !isOpen(word.ayah)

    fun peek(word: WordKey) {
        peek = word
        feedback = Res.string.tour_memorize_peeked
    }

    fun endPeek() {
        peek = null
    }

    fun toggleMark(word: WordKey) {
        val was = word in marked
        marked = if (was) marked - word else marked + word
        feedback = if (was) Res.string.tour_memorize_unmarked_feedback else Res.string.tour_memorize_marked_feedback
    }

    fun togglePin(ayah: Int) {
        val was = ayah in pinned
        pinned = if (was) pinned - ayah else pinned + ayah
        feedback = if (was) Res.string.tour_memorize_hidden_feedback else Res.string.tour_memorize_shown
    }

    fun showNext() {
        revealed = (revealed + 1).coerceAtMost(AYAHS.size)
        feedback = Res.string.tour_memorize_next_feedback
    }

    /** − hides the last shown ayah and closes the pinned ones, so the card is hidden again after enough taps. */
    fun hideLast() {
        revealed = (revealed - 1).coerceAtLeast(0)
        pinned = emptySet()
        feedback = Res.string.tour_memorize_last_hidden
    }

    companion object {
        /** The hidden ayahs of Al-Fatiha, after the basmala that stays shown. */
        val AYAHS = listOf(2, 3, 4)
    }
}
