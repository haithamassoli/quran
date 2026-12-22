package com.haithamassoli.aywabayan.data.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** Marks are keyed by surah:ayah:word. No text from the pack is saved. */
@Serializable
data class MemorizationPreferences(
    val tenths: Int = 10,
    val marks: Map<String, WordMark> = emptyMap(),
    val defaultColor: MarkColor = MarkColor.ORANGE,
    /** The show and hide buttons step a word at a time instead of an ayah. */
    val byWord: Boolean = false,
    val dailyPlan: DailyPlan? = null,
    /** Two canonical ayah references per comparison, plus the reader's optional mnemonic. */
    val comparisons: Map<String, String> = emptyMap(),
    val review: ReviewBook = ReviewBook(),
    val reports: List<PracticeReport> = emptyList(),
    /** The reader has read how recitation works, what it downloads and where the audio stays. */
    val recitationIntroduced: Boolean = false,
    /**
     * Recitation also checks how each word is pronounced (harakat, shadda, makharij, madd and tajweed), with Tilawa's
     * v5 word verifier. Off by default: it misses many of those mistakes and adds notes a memorizer may not want.
     */
    val pronunciation: Boolean = false,
    /** No faint line under a hidden word: together the lines tell how long the ayah is. */
    val hideGuides: Boolean = false,
    /** No marker at the end of an ayah that is still hidden: it tells where the ayah ends, and its number. */
    val hideNumbers: Boolean = false,
    /** «وضع المعلّم»: a take stops at a missed word until the reader goes back to it. */
    val teacher: Boolean = false,
    /**
     * A take keeps the microphone when the phone is locked or another app opens. The reader allows it for this device
     * alone, so unlike the other options it is not part of a backup, the system's included, and only
     * [DeviceConsents.setBackgroundListening] changes it: saving the rest of an exercise leaves it as it is.
     */
    @Transient
    val backgroundListening: Boolean = false,
)

@Serializable
data class WordMark(
    val page: Int,
    val color: MarkColor,
)

@Serializable
enum class MarkColor { ORANGE, BLUE, GREEN, GRAY }
