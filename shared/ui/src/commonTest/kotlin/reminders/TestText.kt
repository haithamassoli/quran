package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.reminders.ReminderText
import com.haithamassoli.aywabayan.core.reminders.ReminderWords

/** Words that show which prayer, dhikr and wird the planner took, with [label] for all the others. */
internal fun testText(label: String): ReminderText {
    val words = ReminderWords(label, label)
    return ReminderText(
        prayers = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"),
        adhkar = listOf("tasbih", "istighfar", "salawat"),
        duas = listOf("first", "second"),
        am = label,
        pm = label,
        jumuah = label,
        myLocation = label,
        prayer = label,
        now = label,
        before = label,
        iqama = label,
        morning = words,
        evening = words,
        afterPrayer = words,
        night = words,
        friday = words,
        dhikrTitle = label,
        portion = words,
        wirdTitle = label,
        wirdAnd = "%1\$s %2\$s",
    )
}
