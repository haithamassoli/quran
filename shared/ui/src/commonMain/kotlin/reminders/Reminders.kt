package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.reminders.ReminderDay
import com.haithamassoli.aywabayan.core.reminders.ReminderEvent
import com.haithamassoli.aywabayan.core.reminders.ReminderKind
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.reminders.SPOKEN
import com.haithamassoli.aywabayan.core.reminders.adhanSound
import com.haithamassoli.aywabayan.core.reminders.dailyClips
import com.haithamassoli.aywabayan.core.reminders.isAppleHost
import com.haithamassoli.aywabayan.core.reminders.spokenClip
import com.haithamassoli.aywabayan.core.reminders.writeSettings
import kotlinx.coroutines.flow.MutableStateFlow

interface ReminderHost {
    fun save(json: String)

    /** Deliver [sound] now the way an event of this [kind] would, including on a silenced phone. */
    fun preview(
        sound: String,
        kind: ReminderKind,
        overSilent: Boolean,
    )

    fun requestPermission()

    fun requestExactAlarms()

    /** Ask for the system alarms the adhan needs on iOS. Answer through [AlarmSwitch.report]. */
    fun requestAlarmAccess()

    fun openBackgroundSettings()

    fun incrementTasbih()

    /** Start or end the counter on the Lock Screen. Answer through [LiveActivities.report]. iOS only. */
    fun showTasbih(visible: Boolean)
}

enum class BackgroundAccess { RESTRICTED, OPTIMIZED, AVAILABLE }

/** The iOS major version, for what WidgetKit offers there; 0 on Android. */
internal expect val appleMajorVersion: Int

/** Native hosts own authorization, persistence and OS queues. Settings are mutated on the main thread.
 * Workers read an immutable snapshot for the entire planning window, including on a cold widget launch.
 */
object Reminders {
    private var host: ReminderHost? = null
    val tasbih = TasbihCounter { host?.incrementTasbih() }
    val alarms =
        AlarmSwitch(
            request = { host?.requestAlarmAccess() },
            save = { save(settings.value.copy(prayerOverSilent = it)) },
        )
    val activities = LiveActivities({ settings.value }) { host?.showTasbih(it) }
    val location = DeviceLocator({ settings.value }, ::save)
    private var pendingPreview: (() -> Unit)? = null
    internal val settings = MutableStateFlow(ReminderSettings())
    internal val allowed = MutableStateFlow(false)
    internal val openRequested = MutableStateFlow(false)
    internal val background = MutableStateFlow(BackgroundAccess.OPTIMIZED)
    val exactAllowed = MutableStateFlow(true)

    fun attach(
        host: ReminderHost,
        json: String,
    ) {
        this.host = host
        settings.value = if (json.isBlank()) ReminderSettings() else readSettings(json)
    }

    fun permission(
        allowed: Boolean,
        background: BackgroundAccess,
    ) {
        this.background.value = background
        this.allowed.value = allowed
        if (allowed) pendingPreview?.invoke()
        pendingPreview = null
    }

    internal fun save(value: ReminderSettings) {
        val first = !enabled && value.enabled
        settings.value = value
        host?.save(writeSettings(value))
        if (first && !allowed.value) requestPermission()
    }

    internal fun preview(kind: ReminderKind) {
        val value = settings.value
        val prayer = kind != ReminderKind.DHIKR
        val clip =
            when {
                prayer -> adhanSound(value.prayerSound, value.prayers.minOrNull() ?: 0)
                value.reminderSound == SPOKEN -> spokenClip(dailyClips.first { it in value.dailyKinds })
                else -> value.reminderSound
            }
        val overSilent = if (prayer) value.prayerOverSilent else value.dhikrOverSilent
        val play = { host?.preview(clip, kind, overSilent) ?: Unit }
        if (allowed.value) {
            play()
        } else {
            pendingPreview = play
            requestPermission()
        }
    }

    internal fun requestPermission() {
        host?.requestPermission()
    }

    internal fun requestExactAlarms() {
        host?.requestExactAlarms()
    }

    internal fun openBackgroundSettings() {
        host?.openBackgroundSettings()
    }

    fun open() {
        openRequested.value = true
    }

    internal fun consumeOpen() {
        openRequested.value = false
    }

    internal val isIos: Boolean = isAppleHost

    val enabled: Boolean get() = settings.value.enabled

    fun days(
        nowMillis: Long,
        count: Int,
    ): List<ReminderDay> = prayerPlanner(settings.value).days(nowMillis, count)

    fun events(
        nowMillis: Long,
        days: Int,
        limit: Int = Int.MAX_VALUE,
    ): List<ReminderEvent> = if (enabled) prayerPlanner(settings.value).events(nowMillis, days, limit) else emptyList()
}

/** The day after today alone, for a caller that has planned today. */
fun Reminders.tomorrow(nowMillis: Long): ReminderDay =
    prayerPlanner(settings.value).days(nowMillis, 1, first = 1).single()
