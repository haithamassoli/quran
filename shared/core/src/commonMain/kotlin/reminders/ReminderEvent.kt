package com.haithamassoli.aywabayan.core.reminders

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The adhan is the one event iOS can turn into an alarm. Its companions follow the same switch on Android. The portion
 * never rings on a silenced phone, and neither does the wird.
 */
@Serializable
enum class ReminderKind {
    @SerialName("adhan")
    ADHAN,

    @SerialName("around_prayer")
    AROUND_PRAYER,

    @SerialName("dhikr")
    DHIKR,

    @SerialName("portion")
    PORTION,

    @SerialName("wird")
    WIRD,
}

/** [overSilent] is the reader's request. How far it goes on a silenced phone depends on the host. */
@Serializable
data class ReminderEvent(
    val atMillis: Long,
    val title: String,
    val body: String,
    val sound: String,
    val kind: ReminderKind = ReminderKind.DHIKR,
    val overSilent: Boolean = false,
    /** The day a [ReminderKind.WIRD] is about, which an answer given after midnight still means. */
    val wirdDay: Int = 0,
    /** The wirds a [ReminderKind.WIRD] is about, and its answers with it. */
    val wirdPart: String = "",
    /** What the reader can answer from the notification itself, in the order of its buttons. */
    val answers: List<WirdAnswer> = emptyList(),
) {
    /** The app link a tap opens, an id of `AppShortcut` in the apps; `null` for the settings of the reminders. */
    val link: String?
        get() =
            when (kind) {
                ReminderKind.PORTION -> "daily"
                ReminderKind.WIRD -> "wird"
                else -> null
            }
}

@Serializable
data class PrayerTime(
    val atMillis: Long,
    val name: String,
    val time: String,
    val iqamaTime: String,
)

@Serializable
data class ReminderDay(
    val startMillis: Long,
    val city: String,
    val prayers: List<PrayerTime>,
    val dhikr: String,
    val dua: String,
    val liveWidget: Boolean,
    val zone: String,
)

/** The prayers a Lock Screen counts down to. */
data class LivePrayers(
    val city: String,
    val prayers: List<PrayerTime>,
)

/** An answer a notification offers. [id] is what the platform hands back with it, and its name in JSON. */
@Serializable
enum class WirdAnswer(
    val id: String,
) {
    /** «قرأت من مصحفي»: the rest of the day's portion was read from a printed mushaf. */
    @SerialName("wird.read")
    READ("wird.read"),

    /** «إيقاف مؤقت», for three days. */
    @SerialName("wird.pause")
    PAUSE("wird.pause"),

    /** «أسبوع», after a pause. */
    @SerialName("wird.week")
    WEEK("wird.week"),

    /** «تراجع», after any of them. */
    @SerialName("wird.undo")
    UNDO("wird.undo"),
    ;

    companion object {
        fun of(id: String): WirdAnswer? = entries.firstOrNull { it.id == id }
    }
}
