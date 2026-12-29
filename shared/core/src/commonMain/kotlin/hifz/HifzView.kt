package com.haithamassoli.aywabayan.core.hifz

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What the screens of «حفظي» show of a [HifzRecord], worked out in one place for every platform. */
@Serializable
data class HifzView(
    val started: Boolean,
    val today: HifzToday,
    val totals: HifzTotals,
    /** For each page from 1: [HifzPage.code]. */
    val pages: List<Int>,
    /** The memorized share of each juz from 1, and how firm it is. */
    val juzs: List<HifzTotals>,
    /** Where the reader stumbles most, the most frequent first. */
    val spots: List<HifzSpot>,
    val advice: HifzAdvice?,
    /** Days since the last recitation, when the reader has been away for long. */
    val away: Int?,
    val goal: HifzGoalView?,
    val target: HifzTargetView?,
    /** Days with a recitation, of the last thirty. */
    val activeDays: Int,
    /** A juz memorized whole and not tested yet. */
    val juzToTest: Int?,
)

@Serializable
data class HifzToday(
    val mode: HifzDayMode,
    val paused: Boolean,
    val done: Int,
    val total: Int,
    /** Minutes of review left. */
    val minutes: Int,
    val runs: List<HifzRun>,
)

/** Items of the portion that follow each other, as one stretch to recite. */
@Serializable
data class HifzRun(
    val part: HifzPart,
    val reason: HifzReason,
    val count: Int,
    val surah: Int,
    val firstPage: Int,
    val lastPage: Int,
    val firstAyah: Int,
    val lastAyah: Int,
    val done: Boolean,
    val items: List<HifzItem>,
)

/** Pages, rounded from lines; what is known in any way is one of the five strengths. */
@Serializable
data class HifzTotals(
    val known: Int,
    val strong: Int,
    val fair: Int,
    val weak: Int,
    val lost: Int,
    val untested: Int,
    /** In thousandths of the whole they are about: the Quran, or the juz. */
    val share: Int,
    /** How many days a round of it all takes with the reader's time; only of the whole. */
    val roundDays: Int = 0,
)

@Serializable
data class HifzSpot(
    val surah: Int,
    val ayah: Int,
    val times: Int,
    /** The day of the last time. */
    val last: Int,
)

@Serializable
enum class HifzAdviceKind {
    /** The round of everything takes too long with the time there is. */
    @SerialName("round")
    ROUND,

    @SerialName("weak")
    WEAK,

    @SerialName("recent")
    RECENT,
}

/** Why less new memorization would be wise. Only advice: the reader decides. */
@Serializable
data class HifzAdvice(
    val kind: HifzAdviceKind,
    /** The minutes a day the round would need. */
    val minutes: Int,
)

@Serializable
data class HifzGoalView(
    val goal: HifzGoal,
    /** Days until it, 0 on its day; negative once the nights have begun. */
    val daysLeft: Int,
    /** Pages of it not memorized yet. */
    val pagesLeft: Int,
    /** Lines to memorize a day to have them in time; 0 when all is memorized. */
    val linesADay: Int,
    /** Whether the plan's pace is enough. */
    val onTime: Boolean,
    /** The pages of tonight, during the nights. */
    val tonight: List<Int>,
    /** The plan that has them in time after all, when this one does not. The day itself is not the app's to move. */
    val raise: HifzPlan? = null,
)

/** Where [target] stands. */
@Serializable
data class HifzTargetView(
    val target: HifzTarget,
    /** Its pages, and those of them not memorized yet. */
    val pages: Int,
    val pagesLeft: Int,
    /** Days until the last one it may take, today not counted; negative once that is over. */
    val daysLeft: Int?,
    /** The day it is memorized on at the plan's amount; `null` when nothing is memorized a day, or not for years. */
    val end: Int?,
    /** Whether it is memorized in time, or has no time to be memorized in. */
    val onTime: Boolean,
    /** The plan with enough a day for the day chosen; `null` when that is too much, and while it is in time. */
    val raise: HifzPlan? = null,
    /** The plan with the day its amount leads to; `null` when it leads to none, and while it is in time. */
    val move: HifzPlan? = null,
)

/** A page of the map, as one number: ten times the strength, and how long ago it was recited. */
object HifzPage {
    const val UNKNOWN = 0

    fun code(
        strength: HifzStrength,
        age: Int,
    ): Int = (strength.ordinal + 1) * SCALE + age

    /** `null` for a page not memorized. */
    fun strength(code: Int): HifzStrength? = HifzStrength.entries.getOrNull(code / SCALE - 1)

    /** 0 recited lately, 1 some weeks ago, 2 long ago or never. */
    fun age(code: Int): Int = code % SCALE

    private const val SCALE = 10
}
