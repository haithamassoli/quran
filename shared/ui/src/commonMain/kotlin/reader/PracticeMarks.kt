package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.mutableStateMapOf
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.WordMark

/**
 * The marked words of one page, kept as observable state for drawing, and saved through [write] with the rest of
 * the preferences. The saved map holds the marks of the whole mushaf, keyed by `surah:ayah:word`, so the list of
 * marks can remove one that lies on another page.
 */
internal class PracticeMarks(
    private val page: Int,
    private val words: List<WordRef>,
    initial: Map<String, WordMark>,
    private val read: () -> MemorizationPreferences,
    private val write: (MemorizationPreferences) -> Unit,
) {
    private val colors = mutableStateMapOf<WordRef, MarkColor>()

    init {
        sync(initial)
    }

    fun color(word: WordRef): MarkColor? = colors[word]

    /** The double tap: the default colour on an unmarked word, nothing on a marked one. */
    fun toggle(word: WordRef) {
        if (colors.containsKey(word)) remove(word.toString()) else set(word, read().defaultColor)
    }

    /** A swatch of the word's card: marks the word in [color], or unmarks it when it already has that colour. */
    fun choose(
        word: WordRef,
        color: MarkColor,
    ) {
        if (colors[word] == color) remove(word.toString()) else set(word, color)
    }

    fun set(
        word: WordRef,
        color: MarkColor,
    ) {
        colors[word] = color
        val options = read()
        val book = options.review
        write(
            options.copy(
                marks = options.marks + (word.toString() to WordMark(page, color)),
                review = book.copy(mastered = book.mastered - word.ayah.toString()),
            ),
        )
    }

    /** Removes a mark by its saved key, on this page or another. */
    fun remove(key: String) {
        colors.keys.firstOrNull { it.toString() == key }?.let(colors::remove)
        val options = read()
        write(options.copy(marks = options.marks - key))
    }

    /** Shows the marks saved elsewhere, without saving them again. */
    fun sync(saved: Map<String, WordMark>) {
        colors.clear()
        words.forEach { word -> saved[word.toString()]?.let { colors[word] = it.color } }
    }
}
