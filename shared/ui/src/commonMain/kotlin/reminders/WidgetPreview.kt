package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Both buttons increment through the native store, so rapid taps share a single writer on Android. */
class TasbihCounter internal constructor(
    internal val increment: () -> Unit,
) {
    internal val state = MutableStateFlow(TasbihProgress(0))
    val progress get() = state.value

    fun update(total: Int) {
        state.value = TasbihProgress(total)
    }
}

// Leave the last bead visible until the first tap of the following round.
data class TasbihProgress(
    val total: Int,
) {
    val round = (total - 1).coerceAtLeast(0) / ROUND_SIZE + 1
    val count = total - (round - 1) * ROUND_SIZE
    internal val fraction = count.toFloat() / ROUND_SIZE
}

private const val ROUND_SIZE = 33
internal const val SECOND_MILLIS = 1_000L
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3_600

/** WidgetKit displays the remaining duration. Android shows the selected city's local time. */
internal fun widgetClock(
    now: Long,
    next: Long,
    zone: TimeZone,
    countdown: Boolean,
): String {
    val seconds =
        if (countdown) {
            ((next - now).coerceAtLeast(0) + SECOND_MILLIS - 1) / SECOND_MILLIS
        } else {
            Instant
                .fromEpochMilliseconds(now)
                .toLocalDateTime(zone)
                .time
                .toSecondOfDay()
                .toLong()
        }
    val hours = seconds / SECONDS_PER_HOUR
    val minutes = seconds / SECONDS_PER_MINUTE % SECONDS_PER_MINUTE
    return listOf(hours, minutes, seconds % SECONDS_PER_MINUTE)
        .joinToString(":") { it.toString().padStart(2, '0') }
        .withArabicIndicDigits()
}
