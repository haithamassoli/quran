package com.haithamassoli.aywabayan.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzToday
import com.haithamassoli.aywabayan.core.hifz.hifzView
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.progress.ActiveDay
import com.haithamassoli.aywabayan.core.progress.Milestone
import com.haithamassoli.aywabayan.core.progress.ProgressFigures
import com.haithamassoli.aywabayan.core.progress.ProgressSpan
import com.haithamassoli.aywabayan.core.progress.activeDays
import com.haithamassoli.aywabayan.core.progress.hasProgress
import com.haithamassoli.aywabayan.core.progress.milestones
import com.haithamassoli.aywabayan.core.progress.progressFigures
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaView
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import com.haithamassoli.aywabayan.ui.hifz.localDays
import com.haithamassoli.aywabayan.ui.navigation.HifzRoute
import com.haithamassoli.aywabayan.ui.navigation.Route
import com.haithamassoli.aywabayan.ui.navigation.WirdRoute
import com.haithamassoli.aywabayan.ui.wird.WirdShown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** What the card in Settings says of today, and its ring. */
internal sealed interface ProgressToday {
    /** The wird «وردي» shows first; [done] once none of the day's is left. */
    data class Wird(
        val stand: WirdStand,
        val done: Boolean,
    ) : ProgressToday

    data object WirdPaused : ProgressToday

    /** The portion of «حفظي», for a reader without a wird today. */
    data class Hifz(
        val portion: HifzToday,
        val quiet: Boolean,
    ) : ProgressToday
}

/** The two records on a day, with what the card and the screen of «تقدّمي» both show of them. */
internal class ProgressNow(
    val wird: WirdShown,
    val hifz: HifzRecord,
    /** Pages memorized. */
    val known: Int,
) {
    val today: Int get() = wird.today
    val begun = hasProgress(wird.record, hifz)
    val week: List<ActiveDay> = activeDays(wird.record, hifz, weeks = 1, today)

    /** [known], unless the reader asked «حفظي» to hide its numbers or there is nothing to count. */
    val knownShown: Int? get() = known.takeIf { it > 0 && !hifz.plan.quiet }

    /** The khatma under way: not one that is over, nor one that begins on a day to come. */
    val khatma: WirdKhatmaView? get() = wird.khatma?.takeIf { it.finished == null && it.from <= today }

    /** Whether the days of reciting are a figure: not for who never did, nor for who hides the numbers of «حفظي». */
    val recites: Boolean
        get() = !hifz.plan.quiet && (hifz.started || hifz.units.isNotEmpty() || hifz.active.isNotEmpty())

    /** «وردي», on its own «تقدّمي» once the reader has begun something there. */
    val wirdRoute: Route get() = WirdRoute(progress = !wird.fresh)

    /** «حفظي», on its own «تقدّمي» once there is something memorized; before a plan it asks its first question. */
    val hifzRoute: Route get() = HifzRoute(progress = hifz.started && known > 0)

    val onDay: ProgressToday? =
        when {
            wird.on.paused && wird.current.isNotEmpty() -> ProgressToday.WirdPaused
            else -> wird.on.main?.let { ProgressToday.Wird(it, wird.on.done) } ?: portion()
        }

    private fun portion(): ProgressToday? =
        wird.hifz?.takeIf { it.paused || it.total > 0 }?.let { ProgressToday.Hifz(it, hifz.plan.quiet) }
}

/** What only the screen shows, whatever span its figures are of. */
internal class ProgressHistory(
    /** [MAP_WEEKS] weeks from Saturday on, up to today. */
    val days: List<ActiveDay>,
    val milestones: List<Milestone>,
)

/**
 * The records behind «تقدّمي», worked out away from the main thread. In three steps, each only while something shows it:
 * the card in Settings needs [now] alone, and another [span] changes the [figures] alone.
 */
internal class ProgressViewModel(
    wird: WirdRepository,
    hifz: HifzRepository,
    private val logger: Logger,
) : ViewModel() {
    private val chosen = MutableStateFlow(ProgressSpan.MONTH)
    val span: StateFlow<ProgressSpan> = chosen.asStateFlow()

    /** `null` until the records have been read, as are the two below. */
    val now: StateFlow<ProgressNow?> =
        combine(wird.record, hifz.record, localDays()) { read, memorized, day ->
            val planned = memorized.on(day)
            val view = hifzView(planned, day)
            ProgressNow(WirdShown(read, day, view.today.takeIf { planned.started }), planned, view.totals.known)
        }.kept()

    val history: StateFlow<ProgressHistory?> =
        now
            .filterNotNull()
            .map {
                ProgressHistory(
                    activeDays(it.wird.record, it.hifz, MAP_WEEKS, it.today),
                    milestones(it.wird.record, it.hifz),
                )
            }.kept()

    val figures: StateFlow<ProgressFigures?> =
        combine(now.filterNotNull(), chosen) { on, span -> progressFigures(on.wird.record, on.hifz, span, on.today) }
            .kept()

    fun choose(span: ProgressSpan) {
        chosen.value = span
    }

    private fun <T> Flow<T>.kept(): StateFlow<T?> =
        flowOn(Dispatchers.Default)
            .catch { e -> logger.w(e) { "Could not work out the progress" } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), initialValue = null)

    private companion object {
        /** Outlives a rotation, so the screen does not blink. */
        const val KEEP_MILLIS = 5_000L
    }
}

/** A year, and the week it began in. */
internal const val MAP_WEEKS = 53
