package com.haithamassoli.aywabayan.core.progress

import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.wird.DAYS_IN_WEEK
import com.haithamassoli.aywabayan.core.wird.SECONDS_IN_MINUTE
import com.haithamassoli.aywabayan.core.wird.WirdDay
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.readOn
import com.haithamassoli.aywabayan.core.wird.weekStart
import kotlinx.serialization.Serializable

/** What «النشاط» shows of one day: what was read, in the mushaf or a tafsir, and whether something was recited. */
@Serializable
data class ActiveDay(
    val day: Int,
    /** In the mushaf and the tafsir together. */
    val minutes: Int,
    val pages: Int,
    /** Something was recited from memory. How much is not kept by day. */
    val recited: Boolean,
    /** 0 when nothing was done, up to [MOST_ACTIVE]. */
    val level: Int,
)

/** The days of [weeks] weeks from Saturday on, the last of them the week of [today], up to [today]. */
fun activeDays(
    wird: WirdRecord,
    hifz: HifzRecord,
    weeks: Int,
    today: Int,
): List<ActiveDay> = activeDays(weekStart(today) - (weeks - 1) * DAYS_IN_WEEK..today, wird, hifz)

internal fun activeDays(
    days: IntRange,
    wird: WirdRecord,
    hifz: HifzRecord,
): List<ActiveDay> {
    val recited = hifz.active.toSet()
    return days.map { day ->
        val read = wird.readOn(day)
        val seconds = read.readSeconds + read.tafsirSeconds
        val minutes = seconds / SECONDS_IN_MINUTE
        val level =
            when {
                !read.hasReading -> 0
                minutes >= LONG_READING -> MOST_ACTIVE
                minutes >= SOME_READING -> 2
                else -> 1
            }
        val both = level + if (day in recited) 1 else 0
        ActiveDay(day, minutes, read.allPages, day in recited, both.coerceAtMost(MOST_ACTIVE))
    }
}

/** A surah marked as read elsewhere adds no time and no page, and still is something the reader did. */
internal val WirdDay.hasReading: Boolean
    get() = readSeconds > 0 || tafsirSeconds > 0 || allPages > 0 || surahs.isNotEmpty() || handSurahs.isNotEmpty()

const val MOST_ACTIVE = 3

// Fixed, and not a share of the reader's best day: one long day would turn all the others pale.
private const val SOME_READING = 10
private const val LONG_READING = 30
