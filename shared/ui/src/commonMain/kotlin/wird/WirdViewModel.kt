package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzToday
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.hifz.planning
import com.haithamassoli.aywabayan.core.wird.WirdAgenda
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.erased
import com.haithamassoli.aywabayan.core.wird.goalOn
import com.haithamassoli.aywabayan.core.wird.khatmaLate
import com.haithamassoli.aywabayan.core.wird.khatmaView
import com.haithamassoli.aywabayan.core.wird.surahsOn
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.core.wird.wirdAgenda
import com.haithamassoli.aywabayan.core.wird.wirdAgendas
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.hifz.localDay
import com.haithamassoli.aywabayan.ui.hifz.localDays
import com.haithamassoli.aywabayan.ui.reader.OpenPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The record on the day [local] of the calendar, with what the screens of «وردي» show of it. */
internal class WirdShown(
    val record: WirdRecord,
    local: Int,
    /** Today's portion of «حفظي», once there is a plan. */
    val hifz: HifzToday?,
    /** The page the reader has open under these screens, where a new khatma can begin. */
    val page: Int = 1,
    /** What a gallery offers of «حفظي»; `null` for a screen without one. */
    val memorizing: WirdHifz? = null,
) {
    val today: Int = record.today(local)
    val on = wirdOn(record, today, today)
    val khatma = khatmaView(record, today)

    /** The khatma when it cannot end by its day any more. */
    val late = khatmaLate(record, today)

    /** The wirds in force, and a khatma that begins on a day to come or has just ended. */
    val wirds: List<WirdOne> =
        WirdKind.entries
            .filter { kind ->
                if (kind == WirdKind.KHATMA) khatma != null else record.goalOn(kind, today) != null
            }.map { WirdOne(it) } + record.surahsOn(today).map { WirdOne(WirdKind.SURAH, it) }

    /** [wirds] without a khatma that has ended: those that still ask something, now or on a day to come. */
    val current: List<WirdOne> = wirds.filter { it.kind != WirdKind.KHATMA || khatma?.finished == null }

    /** The days of this week from Saturday, each with all its wirds. */
    val week: List<WirdAgenda> = weekStart(today).let { wirdAgendas(record, it until it + DAYS_IN_WEEK, today) }

    /** How many of today's wirds are still to be done, «حفظي» among them. */
    val left: Int =
        if (on.paused) 0 else on.stands.count { it.pending } + if (hifz?.pending == true) 1 else 0

    /** Nothing was ever set or read. */
    val fresh: Boolean get() = record == record.erased()

    fun agenda(day: Int): WirdAgenda = week.find { it.day == day } ?: wirdAgenda(record, day, today)
}

/** The record behind the screens of «وردي», worked out away from the main thread for each change of it. */
internal class WirdViewModel(
    private val wird: WirdRepository,
    private val hifz: HifzRepository,
    private val settings: SettingsRepository,
    open: OpenPage,
    private val logger: Logger,
) : ViewModel() {
    /** The page under these screens, or the last one read while the reader has not shown any. */
    private val here = combine(open.page, settings.lastPage) { shown, last -> shown ?: last }

    /** Apart from the rest, as its targets simulate months of lessons, which a page that is turned does not change. */
    private val memorizing = combine(hifz.record, localDays()) { record, day -> WirdHifz(record, day) }

    /** `null` until the record has been read. */
    val state: StateFlow<WirdShown?> =
        combine(wird.record, memorizing, here) { record, memorizing, page ->
            WirdShown(record, memorizing.today, memorizing.portion, page ?: 1, memorizing)
        }.flowOn(Dispatchers.Default)
            .catch { e -> logger.w(e) { "Could not read the record of the wird" } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), initialValue = null)

    /** Whether today is laid out over the prayers. Read before the record is, so that today does not change its layout. */
    val byPrayer: StateFlow<Boolean> =
        settings.wirdByPrayer
            .catch { e -> logger.w(e) { "Could not read how today is shown" } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    fun layOut(byPrayer: Boolean) {
        viewModelScope.launch {
            logger.attempt("save how today is shown") { settings.setWirdByPrayer(byPrayer) }
        }
    }

    /** Applies [command] to the stored record, then runs [then]: a screen that closes waits for it. */
    fun send(
        command: WirdCommand,
        then: () -> Unit = {},
    ) {
        viewModelScope.launch {
            logger.attempt("save the record of the wird") { wird.update { it.after(command, localDay()) } }
            then()
        }
    }

    /** Sets out for what [plan] is about, as the first plan of who has none yet. */
    fun aim(
        plan: HifzPlan,
        then: () -> Unit,
    ) {
        viewModelScope.launch {
            logger.attempt("save the plan of memorization") {
                hifz.update { it.after(it.planning(plan), localDay()) }
            }
            then()
        }
    }

    private companion object {
        /** Outlives a rotation, so the screen does not blink. */
        const val KEEP_MILLIS = 5_000L
    }
}
