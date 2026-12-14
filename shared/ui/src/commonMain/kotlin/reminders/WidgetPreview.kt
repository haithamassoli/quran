package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.ui.designsystem.clockLabel
import com.haithamassoli.aywabayan.ui.designsystem.displayDigits
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_am
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_pm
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
    text: ReminderText = reminderText,
): String {
    if (!countdown) {
        val local = Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).time
        return local.clockLabel(
            text.string(Res.string.bookmark_time_am),
            text.string(Res.string.bookmark_time_pm),
            showSeconds = true,
        )
    }
    val seconds = ((next - now).coerceAtLeast(0) + SECOND_MILLIS - 1) / SECOND_MILLIS
    val hours = seconds / SECONDS_PER_HOUR
    val minutes = seconds / SECONDS_PER_MINUTE % SECONDS_PER_MINUTE
    return listOf(hours, minutes, seconds % SECONDS_PER_MINUTE)
        .joinToString(":") { it.toString().padStart(2, '0') }
        .displayDigits()
}
