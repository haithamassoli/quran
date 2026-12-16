package com.haithamassoli.aywabayan.ui.reminders

/** What the prayer card leads with at a given instant. */
internal enum class MomentKind {
    /** The next adhan, counted down. */
    NEXT,

    /** The adhan has been called; the iqama of the same prayer is counted down. */
    IQAMA,

    /** The adhan has been called this long ago. */
    ELAPSED,
}

/** [millis] is the time left for [MomentKind.NEXT] and [MomentKind.IQAMA], the time passed for [MomentKind.ELAPSED]. */
internal data class PrayerMoment(
    val kind: MomentKind,
    val prayer: PrayerTime,
    val millis: Long,
    val tomorrow: Boolean = false,
)

private const val MINUTE = 60_000L

/**
 * The iqama countdown comes first, then the time since the adhan, each only while the reader asked for it; the
 * elapsed time runs from the iqama when both are on, so the card never jumps back to an adhan already counted down.
 * The prayers are taken in time order across the three days: just after midnight the last adhan is yesterday's Isha,
 * whose iqama may still be ahead, and corrections can put an early Isha before Maghrib.
 */
internal fun prayerMoment(
    nowMillis: Long,
    yesterday: ReminderDay,
    today: ReminderDay,
    tomorrow: ReminderDay,
    settings: ReminderSettings,
): PrayerMoment {
    val prayers =
        (
            yesterday.prayers.map {
                it to false
            } + today.prayers.map { it to false } + tomorrow.prayers.map { it to true }
        ).sortedBy { (prayer, _) -> prayer.atMillis }
    val last = prayers.lastOrNull { (prayer, _) -> prayer.atMillis <= nowMillis }?.first
    val (next, nextTomorrow) = prayers.first { (prayer, _) -> prayer.atMillis > nowMillis }
    val from = last?.let { if (settings.iqamaCountdown) it.iqamaAtMillis else it.atMillis }
    return when {
        last != null && settings.iqamaCountdown && nowMillis < last.iqamaAtMillis -> {
            PrayerMoment(MomentKind.IQAMA, last, last.iqamaAtMillis - nowMillis)
        }

        last != null && from != null && settings.showElapsed && nowMillis < from + settings.elapsedMinutes * MINUTE -> {
            PrayerMoment(MomentKind.ELAPSED, last, nowMillis - last.atMillis)
        }

        else -> {
            PrayerMoment(MomentKind.NEXT, next, next.atMillis - nowMillis, tomorrow = nextTomorrow)
        }
    }
}
