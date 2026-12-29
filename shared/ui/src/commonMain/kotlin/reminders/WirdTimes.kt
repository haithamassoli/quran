package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.wird.KAHF_SURAH
import com.haithamassoli.aywabayan.core.wird.MULK_SURAH
import com.haithamassoli.aywabayan.core.wird.WirdStand

// The wirds are reminded of together, once a day. Only a surah can have a time of its own, as some are read at theirs.

/**
 * When the reader is reminded of [surah]; `null` for together with the other wirds.
 *
 * «الكهف» is read on the day of Friday, which is over at its sunset, and the wirds are reminded of after Isha unless the
 * reader says otherwise. «الملك» is read at night, whenever the others are.
 */
internal fun ReminderSettings.surahTime(surah: Int): ReminderTime? =
    when {
        surah in wirdSurahs -> wirdSurahs[surah]
        surah == KAHF_SURAH -> ReminderTime(FAJR_INDEX)
        surah == MULK_SURAH -> ReminderTime(ISHA_INDEX)
        else -> null
    }

/** When the reader is reminded of the wirds that have no time of their own. */
internal val ReminderSettings.wirdTime: ReminderTime get() =
    wirdPrayer?.let { ReminderTime(it) } ?: ReminderTime(null, wirdMinute)

/**
 * The part of the day one wird is: the number of a surah, or [PLANS] for each of the others, which share a reminder. A
 * notification carries the parts it is about to its answers, as a surah may have been reminded of apart.
 */
internal val WirdStand.part: String get() = surah?.toString() ?: PLANS

/** Several parts as one. */
internal fun joinedParts(parts: List<String>): String = parts.joinToString(BETWEEN)

/** Whether a notification about [part] asks for this wird; one about no part in particular asks for all. */
internal fun WirdStand.isIn(part: String): Boolean = part.isEmpty() || this.part in part.split(BETWEEN)

internal const val PLANS = "plans"
private const val BETWEEN = ","
private const val FAJR_INDEX = 0
