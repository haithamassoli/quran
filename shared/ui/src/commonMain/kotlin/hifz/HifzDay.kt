package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.haithamassoli.aywabayan.core.hifz.HifzItem
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/** The reader's own calendar day: a plan follows local days, including on nights when the clock moves. */
internal fun localDay() =
    Clock.System
        .now()
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .date
        .toEpochDays()
        .toInt()

/** [localDay], turning at midnight on a screen left open, and at once when one comes back to the front. */
internal fun localDays(): Flow<Int> =
    flow {
        while (true) {
            emit(localDay())
            delay(1.minutes)
        }
    }.distinctUntilChanged()

/** [localDays] for a screen without a view model. */
@Composable
internal fun rememberLocalDay(): Int {
    val today by produceState(localDay()) {
        while (true) {
            delay(1.minutes)
            value = localDay()
        }
    }
    return today
}

/** Tells an item of the portion from the others: two lessons can be of one unit. */
internal val HifzItem.key: String get() = "$unit:$from"

/** The order the hub lists the portion in, whatever is done of it. */
internal fun HifzRecord.sessionItems(): List<HifzItem> =
    day?.items.orEmpty().sortedWith(compareBy({ it.part }, { it.unit }, { it.from }))
