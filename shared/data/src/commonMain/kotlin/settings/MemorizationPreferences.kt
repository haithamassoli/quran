package com.haithamassoli.aywabayan.data.settings

import com.haithamassoli.aywabayan.core.practice.CheckGroup
import com.haithamassoli.aywabayan.core.practice.CheckLevel
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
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
    /** The reader has read that a take is recorded until its review closes, which [recitationIntroduced] came before. */
    val recordingIntroduced: Boolean = false,
    /** What [checks] was before it had groups: all or nothing. Read through [checkGroups] alone. */
    val pronunciation: Boolean = false,
    /**
     * What recitation checks besides the words, with Tilawa's v5 word verifier, by [CheckGroup.id]; `null` until the
     * reader chooses. Nothing by default: the verifier misses many of those mistakes and adds notes a memorizer may
     * not want. Names rather than the enum: one a later version drops must not cost the reader the other options.
     */
    val checks: Set<String>? = null,
    /** The latest result of each page of the mushaf («خريطة الحفظ»). */
    val pages: Map<Int, PageResult> = emptyMap(),
    /** No faint line under a hidden word: together the lines tell how long the ayah is. */
    val hideGuides: Boolean = false,
    /** No marker at the end of an ayah that is still hidden: it tells where the ayah ends, and its number. */
    val hideNumbers: Boolean = false,
    /** «وضع المعلّم»: a take stops at a missed word until the reader goes back to it. */
    val teacher: Boolean = false,
    /** The device vibrates at a mistake in the words, and where «وضع المعلّم» stops. */
    val vibration: Boolean = true,
    /**
     * A take keeps the microphone when the phone is locked or another app opens. The reader allows it for this device
     * alone, so unlike the other options it is not part of a backup, the system's included, and only
     * [DeviceConsents.setBackgroundListening] changes it: saving the rest of an exercise leaves it as it is.
     */
    @Transient
    val backgroundListening: Boolean = false,
) {
    val checkGroups: Set<CheckGroup>
        get() = checks?.let(CheckGroup::of) ?: if (pronunciation) CheckLevel.STRICT.groups else CheckLevel.EASY.groups

    fun checking(groups: Set<CheckGroup>) =
        copy(checks = groups.mapTo(LinkedHashSet()) { it.id }, pronunciation = groups.isNotEmpty())
}

@Serializable
data class WordMark(
    val page: Int,
    val color: MarkColor,
)

@Serializable
enum class MarkColor { ORANGE, BLUE, GREEN, GRAY }

/** Whether this version can read the stored practice options. */
internal fun readsAsPractice(text: String): Boolean =
    try {
        practiceJson.decodeFromString<MemorizationPreferences>(text)
        true
    } catch (_: SerializationException) {
        false
    }
