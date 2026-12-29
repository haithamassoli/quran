package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.reminders.DEVICE_CITY
import com.haithamassoli.aywabayan.core.reminders.DevicePlace
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.TimeZone
import kotlin.math.roundToLong
import kotlin.time.Clock

/** The host's side: find the phone once, coarsely. */
fun interface LocationFinder {
    /**
     * Ask for access only when [prompt]; otherwise report [LocationProblem.DENIED] without asking. Answer through
     * [DeviceLocator.located] or [DeviceLocator.failed], on the main thread.
     */
    fun find(prompt: Boolean)
}

/** Why the phone's position is not known. [OFF]: location services are off for the whole phone. */
enum class LocationProblem { DENIED, OFF, UNAVAILABLE }

/** The device location row shows the last answer, or that a request is under way. */
internal sealed interface LocationStatus {
    data object Idle : LocationStatus

    data object Locating : LocationStatus

    data class Failed(
        val problem: LocationProblem,
    ) : LocationStatus
}

private const val COORDINATE_STEPS = 100.0
private const val MAX_AGE_MILLIS = 6 * 60 * 60 * 1000L

/**
 * «موقع الجهاز». A position is stored only once the reader chose it; afterwards hosts [refresh] it when the app comes
 * to the foreground, so a phone that travelled gets the times of where it is now.
 */
class DeviceLocator internal constructor(
    private val settings: () -> ReminderSettings,
    private val save: (ReminderSettings) -> Unit,
) {
    private var finder: LocationFinder? = null
    internal val status = MutableStateFlow<LocationStatus>(LocationStatus.Idle)

    // Set while the reader waits to switch to the device's position; a refresh only moves a place already chosen.
    private var selecting = false

    fun attach(finder: LocationFinder) {
        this.finder = finder
    }

    /** The reader chose «موقع الجهاز», or asked to find it again. */
    internal fun locate() {
        selecting = true
        status.value = LocationStatus.Locating
        finder?.find(prompt = true)
    }

    /**
     * The reader chose a city instead. A fix still on its way must not take the place back: [located] moves only a
     * place that is the device's, or one the reader is waiting to switch to.
     */
    internal fun cancel() {
        selecting = false
        status.value = LocationStatus.Idle
    }

    fun refresh(nowMillis: Long) {
        val value = settings()
        val stale = value.device.let { it == null || nowMillis - it.atMillis > MAX_AGE_MILLIS }
        if (value.city == DEVICE_CITY && stale && status.value != LocationStatus.Locating) {
            status.value = LocationStatus.Locating
            finder?.find(prompt = false)
        }
    }

    fun located(
        latitude: Double,
        longitude: Double,
    ) {
        status.value = LocationStatus.Idle
        val value = settings()
        if (!selecting && value.city != DEVICE_CITY) return
        selecting = false
        // A kilometre is enough for prayer times, and keeps the exact position out of the stored settings.
        val place =
            DevicePlace(
                latitude.rounded(),
                longitude.rounded(),
                TimeZone.currentSystemDefault().id,
                Clock.System.now().toEpochMilliseconds(),
            )
        save(value.copy(city = DEVICE_CITY, device = place))
    }

    fun failed(problem: LocationProblem) {
        // A failure that comes after the reader chose a city concerns nothing on the screen any more.
        val concerned = selecting || settings().city == DEVICE_CITY
        selecting = false
        status.value = if (concerned) LocationStatus.Failed(problem) else LocationStatus.Idle
    }
}

private fun Double.rounded() = (this * COORDINATE_STEPS).roundToLong() / COORDINATE_STEPS
