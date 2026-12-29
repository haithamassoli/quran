package com.haithamassoli.aywabayan.core.reminders

import com.haithamassoli.aywabayan.core.wird.KAHF_SURAH
import com.haithamassoli.aywabayan.core.wird.MULK_SURAH

// The wirds are reminded of together, once a day. Only a surah can have a time of its own, as some are read at theirs.

/**
 * When the reader is reminded of [surah]; `null` for together with the other wirds.
 *
 * «الكهف» is read on the day of Friday, which is over at its sunset, and the wirds are reminded of after Isha unless the
 * reader says otherwise. «الملك» is read at night, whenever the others are.
 */
fun ReminderSettings.surahTime(surah: Int): ReminderTime? =
    when {
        surah in wirdSurahs -> wirdSurahs[surah]
        surah == KAHF_SURAH -> ReminderTime(FAJR_INDEX)
        surah == MULK_SURAH -> ReminderTime(ISHA_INDEX)
        else -> null
    }

/** When the reader is reminded of the wirds that have no time of their own. */
val ReminderSettings.wirdTime: ReminderTime get() =
    wirdPrayer?.let { ReminderTime(it) } ?: ReminderTime(null, wirdMinute)

private const val FAJR_INDEX = 0
