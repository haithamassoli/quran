package com.haithamassoli.aywabayan.data.settings

import kotlinx.serialization.Serializable

/** Marks are keyed by surah:ayah:word. No text from the pack is saved. */
@Serializable
data class MemorizationPreferences(
    val introduced: Boolean = false,
    val keepAwake: Boolean = true,
    val tenths: Int = 10,
    val marks: Map<String, WordMark> = emptyMap(),
    val defaultColor: MarkColor = MarkColor.ORANGE,
)

@Serializable
data class WordMark(
    val page: Int,
    val color: MarkColor,
)

@Serializable
enum class MarkColor { ORANGE, BLUE, GREEN, GRAY }
