package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.pauseOn
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.WirdAlert
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/**
 * Tells the widget and the reminder what the record of the wird says of the coming weeks, which they show when the app
 * is not there to ask.
 *
 * It keeps what they were told last. The app comes to the front, and the record changes, far more often than there is
 * something new in it for them, and telling them is not free: forty days are worked out, the widget's go to a file and
 * are drawn, and the reminder's have every notification planned again. Days the platform could not store are told again
 * with the next change or in the next process, as with the other widgets.
 */
internal class WirdDelivery(
    private val wird: WirdRepository,
    private val host: WirdWidgetHost?,
    private val words: WirdWords,
    private val today: () -> Int,
    /** Where the days are worked out, which the main thread should not wait for. */
    private val planning: CoroutineContext,
) {
    private val telling = Mutex()

    /** `null` until something was told in this process: the widget may have been drawn by an older version. */
    private var told: Told? = null

    /** One at a time, each with the record as it is by then: two quick taps would else end on what the first left. */
    suspend fun publish() =
        telling.withLock {
            val record = wird.record.first()
            withContext(Dispatchers.Main.immediate) { tell(record, today()) }
        }

    private suspend fun tell(
        record: WirdRecord,
        day: Int,
    ) {
        val last = told
        val reminds = Reminders.settings.value.wird
        val now =
            last?.takeIf { it.record == record && it.day == day && it.reminds == reminds }
                ?: withContext(planning) {
                    // Nobody reads the alerts of a reminder that is off, and turning it on publishes again.
                    val alerts = if (reminds) words.alerts(record, day) else emptyList()
                    Told(record, day, reminds, words.cards(record, day), alerts)
                }
        if (now.cards != last?.cards) host?.showDays(now.cards)
        told = now
        // Always looked at: the settings may have been saved since with the days they had before.
        val settings = Reminders.settings.value
        val known = settings.knowing(record, now.alerts, day)
        if (known != settings) Reminders.save(known)
    }

    private class Told(
        val record: WirdRecord,
        val day: Int,
        val reminds: Boolean,
        val cards: List<WirdCardDay>,
        val alerts: List<WirdAlert>,
    )
}

/** The settings with what the record says of the coming days, as the planner cannot read it. */
internal fun ReminderSettings.knowing(
    record: WirdRecord,
    alerts: List<WirdAlert>,
    day: Int,
): ReminderSettings {
    val pause = record.pauseOn(day)
    return copy(
        // Without the reminder nobody reads them, and saving plans every notification again.
        wirdDays = if (wird) alerts else emptyList(),
        quietUntil = pause?.let { it.until ?: Int.MAX_VALUE },
    )
}
