package com.haithamassoli.aywabayan.core.hifz

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Everything the app knows of what a reader memorized: one record, fed by every recitation and test, from which today's
 * portion, the advice and the results are all worked out ([hifzView]). Android, iOS and the web store it as the same
 * JSON ([encodeHifz]) and change it through the same commands ([HifzCommand]), so they cannot disagree.
 *
 * Days are days since 1970-01-01 in the device's own time zone: a plan is about the reader's days, not about instants.
 */
@Serializable
data class HifzRecord(
    val plan: HifzPlan = HifzPlan(),
    /** What is memorized, by [MushafUnit.id], in mushaf order. */
    val units: List<HifzUnit> = emptyList(),
    /** The unit the round of all that is memorized goes on from. */
    val sweep: Int = 0,
    /** The portion of the last day the app was asked for one. Kept so that it does not change while it is recited. */
    val day: HifzDay? = null,
    /** The latest days on which something was recited from memory, oldest first. */
    val active: List<Int> = emptyList(),
    /** Newest first. */
    val tests: List<HifzTest> = emptyList(),
    /** The reader has said where they stand; until then recitations alone fill the record. */
    val started: Boolean = false,
    /** The similar ayahs the reader mixed or told apart, by [HifzPair.id]. */
    val pairs: List<HifzPair> = emptyList(),
    /** The tests the reader put together, the first kept first. */
    val saved: List<HifzSavedTest> = emptyList(),
)

/** How firmly something is memorized, and equally how one recitation of it went. In rising order. */
@Serializable
enum class HifzStrength {
    /** Said to be memorized, never recited to the app. Only a state, never the result of a recitation. */
    @SerialName("untested")
    UNTESTED,

    @SerialName("lost")
    LOST,

    @SerialName("weak")
    WEAK,

    @SerialName("fair")
    FAIR,

    @SerialName("strong")
    STRONG,
}

/** Ayahs [from] to [to] of the unit [id], memorized. */
@Serializable
data class HifzUnit(
    val id: Int,
    val from: Int,
    val to: Int,
    /** The state before [results], which are applied to it in order: a result the reader corrects is worked out again. */
    val base: HifzState = HifzState(),
    val results: List<HifzResult> = emptyList(),
    /** What it was before its latest lesson added ayahs to it, while that lesson can still be corrected to «not learned». */
    val before: HifzUnit? = null,
    /** Which of its ayahs were memorized in the app, and when; read it through [lessons]. */
    val learned: List<HifzLearned> = emptyList(),
) {
    /**
     * Where the unit stands now. Worked out once and not at every read: sorting the units of a portion reads it many
     * times over. No part of what is stored or compared, as it follows from [base] and [results].
     */
    @Transient
    val state: HifzState = results.fold(base, HifzState::after)
}

/** Ayahs [from] to [to] of a unit, memorized in a lesson on [day]. */
@Serializable
data class HifzLearned(
    val day: Int,
    val from: Int,
    val to: Int,
)

@Serializable
data class HifzState(
    /** How far along the early reviews it is; [HIFZ_STEPS] of them, and prior memorization has none left. */
    val step: Int = HIFZ_STEPS,
    /** Days between repairs; 0 when it needs none. */
    val weak: Int = 0,
    val strength: HifzStrength = HifzStrength.UNTESTED,
    /** What the reader said of it when adding it; shown until a recitation tells more. */
    val claim: HifzStrength? = null,
    /** The day it was last recited from memory. */
    val last: Int? = null,
    /** The day it was memorized in the app; `null` for what was memorized before. */
    val since: Int? = null,
    /** Lines that went wrong the last time. */
    val faults: Int = 0,
)

/** One recitation of a unit from memory, or one question of a test about it ([probe]). */
@Serializable
data class HifzResult(
    /** Unix milliseconds. It identifies the recitation, so a corrected result replaces the one it corrects. */
    val at: Long,
    val day: Int,
    val grade: HifzStrength,
    val faults: Int = 0,
    /** The ayahs that went wrong. */
    val ayahs: List<Int> = emptyList(),
    /** One ayah right says little of the unit; one wrong says it needs a look. A probe can only lower a unit. */
    val probe: Boolean = false,
)

@Serializable
enum class HifzPath {
    @SerialName("begin")
    BEGIN,

    @SerialName("continue")
    CONTINUE,

    @SerialName("restore")
    RESTORE,

    @SerialName("maintain")
    MAINTAIN,
}

@Serializable
enum class HifzOrder {
    /** From [HifzPlan.start] towards the end of the Quran. */
    @SerialName("forward")
    FORWARD,

    /** Surah by surah from «الناس» up, each from its first ayah. */
    @SerialName("backward")
    BACKWARD,
}

@Serializable
data class HifzPlan(
    val path: HifzPath = HifzPath.BEGIN,
    /** Minutes of review a day. */
    val minutes: Int = 20,
    /** The days of the week with a portion, 0 for Sunday. */
    val weekdays: Set<Int> = (0 until DAYS_IN_WEEK).toSet(),
    /** Lines to memorize a day; 0 for none. */
    val newLines: Int = 0,
    val order: HifzOrder = HifzOrder.FORWARD,
    /** The page new memorization starts from, going [HifzOrder.FORWARD]. */
    val start: Int = 1,
    /** A round of everything in this many days instead of [minutes], for one who only reviews. */
    val cycle: Int? = null,
    /** How long a page takes the reader, measured from their recitations. */
    val secondsPerPage: Int = 120,
    /** No portions until the reader comes back to it. */
    val paused: Boolean = false,
    /** Nothing new before this day, by the reader's own choice. */
    val newFrom: Int? = null,
    /** No advice before this day. */
    val adviceFrom: Int? = null,
    val goal: HifzGoal? = null,
    /**
     * What the reader set out to memorize. Not a [HifzGoalKind]: a name an older app does not know would make the whole
     * record unreadable to it, and a field is only left out. There is a [goal] or a target, never both.
     */
    val target: HifzTarget? = null,
    /** The counts and scores are hidden, for a reader they trouble. */
    val quiet: Boolean = false,
)

@Serializable
enum class HifzGoalKind {
    @SerialName("exam")
    EXAM,

    @SerialName("taraweeh")
    TARAWEEH,
}

/** Pages [firstPage] to [lastPage] by [day]: a test on it, or the first of [nights] nights that recite them. */
@Serializable
data class HifzGoal(
    val kind: HifzGoalKind,
    val day: Int,
    val firstPage: Int = 1,
    val lastPage: Int = 604,
    val nights: Int = 29,
)

/**
 * Parts of the Quran to memorize, by the day [by] at the latest. Without a day it takes as long as the plan's amount
 * makes it, and there is nothing to be late for.
 */
@Serializable
data class HifzTarget(
    val scope: HifzScope,
    val by: Int? = null,
)

@Serializable
enum class HifzDayMode {
    @SerialName("normal")
    NORMAL,

    /** Five minutes of what matters most. */
    @SerialName("light")
    LIGHT,

    /** Not a day of the plan: nothing unless the reader asks. */
    @SerialName("rest")
    REST,
}

@Serializable
data class HifzDay(
    val day: Int,
    val mode: HifzDayMode = HifzDayMode.NORMAL,
    /** The reader chose [mode], so a change of the plan does not take it back. */
    val chosen: Boolean = false,
    val items: List<HifzItem> = emptyList(),
)

@Serializable
enum class HifzPart {
    /** Tonight's portion of the taraweeh. */
    @SerialName("night")
    NIGHT,

    /** Memorized lately, reviewed at widening gaps. */
    @SerialName("recent")
    RECENT,

    @SerialName("weak")
    WEAK,

    /** The round of everything memorized. */
    @SerialName("round")
    ROUND,

    @SerialName("new")
    NEW,
}

/** Why an item is in the portion; [HifzItem.count] is its number. */
@Serializable
enum class HifzReason {
    /** Memorized [HifzItem.count] days ago. */
    @SerialName("memorized")
    MEMORIZED,

    /** [HifzItem.count] lines went wrong the last time. */
    @SerialName("faults")
    FAULTS,

    /** The reader said it is weak or forgotten. */
    @SerialName("claimed")
    CLAIMED,

    /** Not recited for [HifzItem.count] days. */
    @SerialName("idle")
    IDLE,

    @SerialName("untested")
    UNTESTED,

    /** Night [HifzItem.count] of the taraweeh. */
    @SerialName("night")
    NIGHT,

    /** The next lesson, of [HifzItem.count] lines. */
    @SerialName("lesson")
    LESSON,
}

@Serializable
data class HifzItem(
    val unit: Int,
    val from: Int,
    val to: Int,
    val part: HifzPart,
    val reason: HifzReason,
    val count: Int = 0,
    val done: Boolean = false,
)

@Serializable
enum class HifzTestKind {
    @SerialName("quick")
    QUICK,

    @SerialName("juz")
    JUZ,

    @SerialName("exam")
    EXAM,

    @SerialName("practice")
    PRACTICE,

    @SerialName("placement")
    PLACEMENT,
}

@Serializable
data class HifzTest(
    val at: Long,
    val day: Int,
    val kind: HifzTestKind,
    val firstPage: Int,
    val lastPage: Int,
    val asked: Int,
    val right: Int,
    /** Out of a hundred. */
    val score: Int,
    /** The ayahs that went wrong, `surah:ayah`. */
    val missed: List<String> = emptyList(),
    /** The surah it was about, when it was one alone: a [HifzTestKind.JUZ] to the apps from before there were such. */
    val surah: Int? = null,
    /** What it was called: a test the reader kept, or was offered. */
    val name: String? = null,
    /** The parts it was about, when they were not simply the pages; those are then only what it lies between. */
    val scope: HifzScope? = null,
    /** Of a test about single ayahs, those that were right, `surah:ayah`: they need not be asked again soon. */
    val held: List<String> = emptyList(),
    /** What it asked for; empty in a test from before this was kept, and in one of chosen pairs. */
    val kinds: List<HifzQuestionKind> = emptyList(),
    /** A clock or the reader ended it, and not its number of questions. */
    val open: Boolean = false,
)

/** The days after memorizing on which it is reviewed again, before it joins the round. */
internal val RecentGaps = listOf(1, 2, 4, 7, 14, 30)

/** [HifzState.step] of what has no early review left. */
const val HIFZ_STEPS = 6

/** The page a reader's own grade and the engine's are about: 15 lines. */
internal const val PAGE_LINES = 15

internal const val DAYS_IN_WEEK = 7
