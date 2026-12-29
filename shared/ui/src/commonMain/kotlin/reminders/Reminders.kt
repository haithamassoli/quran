package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.ui.navigation.AppShortcut
import com.haithamassoli.aywabayan.ui.wird.WirdAnswer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * What the reader chose. [adjustments] and [iqama] hold one value per prayer, Fajr to Isha: minutes added to the
 * calculated time, and minutes from the adhan to the iqama.
 */
@Serializable
data class ReminderSettings(
    val city: String = "Amman",
    val device: DevicePlace? = null,
    val method: String = AUTO_METHOD,
    val customFajr: Double = DEFAULT_FAJR_ANGLE,
    val customIsha: Double = DEFAULT_ISHA_ANGLE,
    val hanafi: Boolean = false,
    val adjustments: List<Int> = NO_ADJUSTMENTS,
    val iqama: List<Int> = DEFAULT_IQAMA,
    val jumuah: Boolean = true,
    val liveWidget: Boolean = isAppleHost,
    val prayers: Set<Int> = emptySet(),
    val beforeMinutes: Int = 0,
    val iqamaAlert: Boolean = false,
    val morning: Boolean = false,
    val evening: Boolean = false,
    val afterPrayer: Boolean = false,
    val dailyCount: Int = 0,
    val dailyKinds: Set<String> = dailyClips.toSet(),
    val night: Boolean = false,
    val friday: Boolean = false,
    val prayerSound: String = BY_PRAYER,
    val reminderSound: String = SPOKEN,
    val prayerOverSilent: Boolean = false,
    val dhikrOverSilent: Boolean = false,
    val livePrayer: Boolean = false,
    /** The reminder for the portion of «حفظي»: some time after [portionPrayer], or at [portionMinute] of the day. */
    val portion: Boolean = false,
    val portionPrayer: Int? = 0,
    val portionMinute: Int = DEFAULT_PORTION,
    /** What the record of memorization last said ([PortionReminderEffect]), as the planner cannot read it. */
    val portionDays: Set<Int> = (0..SATURDAY).toSet(),
    val portionDoneDay: Int? = null,
    /** The reminder for «وردي», set as the one above. */
    val wird: Boolean = false,
    val wirdPrayer: Int? = ISHA_INDEX,
    val wirdMinute: Int = DEFAULT_WIRD,
    /** The surahs whose time the reader chose, by their number: see [surahTime]. */
    val wirdSurahs: Map<Int, ReminderTime?> = emptyMap(),
    /** What each of the coming days asks for: a day that asks for nothing, or has it all, is not among them. */
    val wirdDays: List<WirdAlert> = emptyList(),
    /** Both portions are paused before this day, by the reader's own choice. */
    val quietUntil: Int? = null,
) {
    val enabled: Boolean
        get() =
            prayers.isNotEmpty() || morning || evening || afterPrayer || dailyCount > 0 || night || friday ||
                portion || wird
}

/** Some time after [prayer], or at the [minute] of the day without one. */
@Serializable
data class ReminderTime(
    val prayer: Int?,
    val minute: Int = 0,
)

/** What the reminder of «وردي» says of one [part] of it on [day], days since 1970-01-01. */
@Serializable
data class WirdAlert(
    val day: Int,
    val body: String,
    /** Part of it is read from a mushaf, so the reader may have read it from a printed one. */
    val mushaf: Boolean = true,
    /** The wirds it is about ([WirdStand.part]). Empty for all of the day, as versions that knew no parts saved it. */
    val part: String = "",
)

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

/**
 * The adhan is the one event iOS can turn into an alarm. Its companions follow the same switch on Android. The portion
 * never rings on a silenced phone, and neither does the wird.
 */
enum class ReminderKind { ADHAN, AROUND_PRAYER, DHIKR, PORTION, WIRD }

/** [overSilent] is the reader's request. How far it goes on a silenced phone depends on the host. */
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
    /** The app link a tap opens; `null` for the settings of the reminders. */
    val link: String?
        get() =
            when (kind) {
                ReminderKind.PORTION -> AppShortcut.DAILY.id
                ReminderKind.WIRD -> AppShortcut.WIRD.id
                else -> null
            }
}

data class PrayerTime(
    val atMillis: Long,
    val name: String,
    val time: String,
    val iqamaTime: String,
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
        host?.save(format.encodeToString(value))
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
    ): List<ReminderDay> = PrayerPlanner(settings.value).days(nowMillis, count)

    fun events(
        nowMillis: Long,
        days: Int,
        limit: Int = Int.MAX_VALUE,
    ): List<ReminderEvent> = if (enabled) PrayerPlanner(settings.value).events(nowMillis, days, limit) else emptyList()
}

/** The day after today alone, for a caller that has planned today. */
fun Reminders.tomorrow(nowMillis: Long): ReminderDay =
    PrayerPlanner(settings.value).days(nowMillis, 1, first = 1).single()

private const val MAX_COUNT = 32
private const val MAX_OFFSET = 30
internal const val ISHA_INDEX = 4
private const val PRAYER_COUNT = 5
private const val DEFAULT_FAJR_ANGLE = 18.0
private const val DEFAULT_ISHA_ANGLE = 17.0
private const val DEFAULT_PORTION = 20 * 60
private const val DEFAULT_WIRD = 21 * 60
private const val MINUTES_PER_DAY = 24 * 60

/** The last weekday, counted from Sunday as the plan of «حفظي» counts them. */
private const val SATURDAY = 6

/** Minutes a calculated time may be moved either way. */
internal const val MAX_ADJUSTMENT = 30

/** Minutes from the adhan to the iqama. */
internal const val MAX_IQAMA = 60
internal val NO_ADJUSTMENTS = List(PRAYER_COUNT) { 0 }

// Common mosque practice: a longer wait at Fajr, a short one at Maghrib.
internal val DEFAULT_IQAMA = listOf(20, 15, 15, 5, 15)
private val format = Json { ignoreUnknownKeys = true }

internal fun readSettings(json: String): ReminderSettings =
    try {
        val saved = format.decodeFromString<ReminderSettings>(json).migrated(format.parseToJsonElement(json).jsonObject)
        require(saved.city in locations || (saved.city == DEVICE_CITY && saved.device?.valid() == true))
        require(
            saved.method in methodKeys && saved.customFajr in MIN_ANGLE..MAX_ANGLE &&
                saved.customIsha in MIN_ANGLE..MAX_ANGLE,
        )
        require(saved.prayers.all { it in 0..ISHA_INDEX } && saved.dailyCount in 0..MAX_COUNT)
        require(saved.dailyKinds.isNotEmpty() && dailyClips.containsAll(saved.dailyKinds))
        require(saved.beforeMinutes in 0..MAX_OFFSET)
        require(
            saved.adjustments.size == PRAYER_COUNT && saved.adjustments.all { it in -MAX_ADJUSTMENT..MAX_ADJUSTMENT },
        )
        require(saved.iqama.size == PRAYER_COUNT && saved.iqama.all { it in 0..MAX_IQAMA })
        require(isTime(saved.portionPrayer, saved.portionMinute) && isTime(saved.wirdPrayer, saved.wirdMinute))
        require(saved.wirdSurahs.values.all { it == null || isTime(it.prayer, it.minute) })
        saved
    } catch (_: IllegalArgumentException) {
        // A corrupt preference must not schedule alerts for a different city.
        ReminderSettings()
    }

private fun isTime(
    prayer: Int?,
    minute: Int,
) = (prayer == null || prayer in 0..ISHA_INDEX) && minute in 0..<MINUTES_PER_DAY

/** Before each prayer had its own iqama, one number of minutes (0 for off) served all five and the reminder. */
private fun ReminderSettings.migrated(saved: JsonObject): ReminderSettings {
    val minutes = saved["iqamaMinutes"]?.jsonPrimitive?.int
    val earlier = "iqama" !in saved && minutes != null && minutes in 1..MAX_OFFSET
    return if (earlier) copy(iqama = List(PRAYER_COUNT) { minutes }, iqamaAlert = true) else this
}
