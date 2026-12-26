package com.haithamassoli.aywabayan.reading

import android.content.Context
import androidx.core.content.edit
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay

/**
 * The last days delivered to «وردي», weeks ahead, so that it turns at midnight and is redrawn after a restart without
 * the record. `null` until the first delivery, which an empty list is not: the reader has no wird.
 */
internal class WirdWidgetStore(
    context: Context,
) {
    private val saved = context.getSharedPreferences("wird_widget", Context.MODE_PRIVATE)

    val days: List<WirdCardDay>?
        get() =
            saved.read(DAYS) {
                WirdCardDay(
                    day = getInt(DAY),
                    state = getString(STATE),
                    value = getInt(VALUE),
                    target = getInt(TARGET),
                    detail = getString(DETAIL),
                    done = getString(DONE),
                    tap = getString(TAP),
                    step = getInt(STEP),
                    tapped = getInt(TAPPED),
                    alone = getBoolean(ALONE),
                )
            }

    fun save(days: List<WirdCardDay>) =
        saved.edit {
            write(DAYS, days) {
                put(DAY, it.day)
                    .put(STATE, it.state)
                    .put(VALUE, it.value)
                    .put(TARGET, it.target)
                    .put(DETAIL, it.detail)
                    .put(DONE, it.done)
                    .put(TAP, it.tap)
                    .put(STEP, it.step)
                    .put(TAPPED, it.tapped)
                    .put(ALONE, it.alone)
            }
        }

    private companion object {
        const val DAYS = "days"
        const val DAY = "day"
        const val STATE = "state"
        const val VALUE = "value"
        const val TARGET = "target"
        const val DETAIL = "detail"
        const val DONE = "done"
        const val TAP = "tap"
        const val STEP = "step"
        const val TAPPED = "tapped"
        const val ALONE = "alone"
    }
}
