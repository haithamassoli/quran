package com.haithamassoli.aywabayan.reading

import android.content.Context
import androidx.core.content.edit
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The last days delivered to «وردي», weeks ahead, so that it turns at midnight and is redrawn after a restart without
 * the record. `null` until the first delivery, which an empty list is not: the reader has no wird.
 */
internal class WirdWidgetStore(
    context: Context,
) {
    private val saved = context.getSharedPreferences("wird_widget", Context.MODE_PRIVATE)

    val days: List<WirdCardDay>?
        get() {
            val json = saved.getString(DAYS, null) ?: return null
            return try {
                val array = JSONArray(json)
                List(array.length()) { array.getJSONObject(it).day() }
            } catch (_: JSONException) {
                // Written by a version that kept it differently. Forgotten, so that the next launch delivers it again.
                saved.edit { remove(DAYS) }
                null
            }
        }

    fun save(days: List<WirdCardDay>) = saved.edit { putString(DAYS, JSONArray(days.map { it.json() }).toString()) }

    private fun JSONObject.day() =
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

    private fun WirdCardDay.json() =
        JSONObject()
            .put(DAY, day)
            .put(STATE, state)
            .put(VALUE, value)
            .put(TARGET, target)
            .put(DETAIL, detail)
            .put(DONE, done)
            .put(TAP, tap)
            .put(STEP, step)
            .put(TAPPED, tapped)
            .put(ALONE, alone)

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
