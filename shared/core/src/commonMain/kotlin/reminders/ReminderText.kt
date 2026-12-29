package com.haithamassoli.aywabayan.core.reminders

import kotlinx.serialization.Serializable

/** The title of a reminder and what it says under it. */
@Serializable
data class ReminderWords(
    val title: String,
    val body: String,
)

/**
 * The words the planner writes, which each host reads from its own strings. A list of [prayers] goes from Fajr to Isha.
 * `%1$s` stands for the name of the prayer in the templates [prayer] (the title of its reminders), [now], [before] and
 * [iqama], and for the first of two wirds in [wirdAnd], where `%2$s` is the second.
 */
@Serializable
data class ReminderText(
    val prayers: List<String>,
    val adhkar: List<String>,
    val duas: List<String>,
    val am: String,
    val pm: String,
    val jumuah: String,
    /** The place of a phone that is in no city of the list. */
    val myLocation: String,
    val prayer: String,
    val now: String,
    val before: String,
    val iqama: String,
    val morning: ReminderWords,
    val evening: ReminderWords,
    val afterPrayer: ReminderWords,
    val night: ReminderWords,
    val friday: ReminderWords,
    val dhikrTitle: String,
    val portion: ReminderWords,
    val wirdTitle: String,
    val wirdAnd: String,
)
