package com.haithamassoli.aywabayan.ui.reminders

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ReminderSettings(
    val city: String = "Amman",
    val method: String = "auto",
    val hanafi: Boolean = false,
    val liveWidget: Boolean = isAppleHost,
    val prayers: Set<Int> = emptySet(),
    val beforeMinutes: Int = 0,
    val iqamaMinutes: Int = 0,
    val wasilah: Boolean = false,
    val morning: Boolean = false,
    val evening: Boolean = false,
    val afterPrayer: Boolean = false,
    val dailyCount: Int = 0,
    val dailyKinds: Set<String> = dailyClips.toSet(),
    val dua: Boolean = false,
    val night: Boolean = false,
    val friday: Boolean = false,
    val prayerSound: String = "adhan_mishary",
    val reminderSound: String = "spoken",
    val prayerOverSilent: Boolean = false,
    val dhikrOverSilent: Boolean = false,
    val livePrayer: Boolean = false,
) {
    val enabled: Boolean
        get() = prayers.isNotEmpty() || morning || evening || afterPrayer || dailyCount > 0 || dua || night || friday
}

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

/** The adhan is the one event iOS can turn into an alarm. Its companions follow the same switch on Android. */
enum class ReminderKind { ADHAN, AROUND_PRAYER, DHIKR }

/** [overSilent] is the reader's request. How far it goes on a silenced phone depends on the host. */
data class ReminderEvent(
    val atMillis: Long,
    val title: String,
    val body: String,
    val sound: String,
    val kind: ReminderKind = ReminderKind.DHIKR,
    val overSilent: Boolean = false,
)

data class PrayerTime(
    val atMillis: Long,
    val name: String,
    val time: String,
)

data class ReminderDay(
    val startMillis: Long,
    val city: String,
    val prayers: List<PrayerTime>,
    val dhikr: String,
    val dua: String,
    val liveWidget: Boolean,
    val zone: String,
)

internal expect val isAppleHost: Boolean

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
    private var pendingPreview: (() -> Unit)? = null
    internal val cities = locations.mapValues { it.value.name }
    internal val methods = calculationMethods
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
        host?.save(format.encodeToString(value))
        if (first && !allowed.value) requestPermission()
    }

    internal fun preview(kind: ReminderKind) {
        val value = settings.value
        val prayer = kind != ReminderKind.DHIKR
        val clip =
            when {
                prayer -> adhanSound(value.prayerSound, value.prayers.minOrNull() ?: 0)
                value.reminderSound == "spoken" -> spokenClip(dailyClips.first { it in value.dailyKinds })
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
    ): List<ReminderDay> = PrayerPlanner(settings.value).days(nowMillis, count)

    fun events(
        nowMillis: Long,
        days: Int,
        limit: Int = Int.MAX_VALUE,
    ): List<ReminderEvent> = if (enabled) PrayerPlanner(settings.value).events(nowMillis, days, limit) else emptyList()
}

private const val MAX_COUNT = 32
private const val MAX_OFFSET = 30
private const val ISHA_INDEX = 4
private val format = Json { ignoreUnknownKeys = true }

internal fun readSettings(json: String): ReminderSettings =
    try {
        val saved = format.decodeFromString<ReminderSettings>(json)
        require(saved.city in locations && saved.method in calculationMethods)
        require(saved.prayers.all { it in 0..ISHA_INDEX } && saved.dailyCount in 0..MAX_COUNT)
        require(saved.dailyKinds.isNotEmpty() && dailyClips.containsAll(saved.dailyKinds))
        require(saved.beforeMinutes in 0..MAX_OFFSET && saved.iqamaMinutes in 0..MAX_OFFSET)
        saved
    } catch (_: IllegalArgumentException) {
        // A corrupt preference must not schedule alerts for a different city.
        ReminderSettings()
    }
