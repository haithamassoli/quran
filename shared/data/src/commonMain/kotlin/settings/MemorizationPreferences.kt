package com.haithamassoli.aywabayan.data.settings

import kotlinx.serialization.Serializable

/** Marks are keyed by surah:ayah:word. No text from the pack is saved. */
@Serializable
data class MemorizationPreferences(
    val tenths: Int = 10,
    val marks: Map<String, WordMark> = emptyMap(),
    val defaultColor: MarkColor = MarkColor.ORANGE,
    /** The show and hide buttons step a word at a time instead of an ayah. */
    val byWord: Boolean = false,
    /** Two canonical ayah references per comparison, plus the reader's optional mnemonic. */
    val comparisons: Map<String, String> = emptyMap(),
)

@Serializable
data class WordMark(
    val page: Int,
    val color: MarkColor,
)

@Serializable
enum class MarkColor { ORANGE, BLUE, GREEN, GRAY }
