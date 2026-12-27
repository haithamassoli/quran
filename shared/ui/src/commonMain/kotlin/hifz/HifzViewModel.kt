package com.haithamassoli.aywabayan.ui.hifz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzView
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.hifz.duePairs
import com.haithamassoli.aywabayan.core.hifz.hifzView
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.hifz.pairId
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.reader.SavedComparisons
import com.haithamassoli.aywabayan.ui.reader.weakSpots
import com.haithamassoli.aywabayan.ui.reader.withComparison
import com.haithamassoli.aywabayan.ui.reader.withConfirmed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** The record on a day, with what the screens show of it. */
internal class HifzNow(
    val record: HifzRecord,
    val view: HifzView,
    val today: Int,
    /** The comparisons the reader saved to review, by [pairId]. */
    val kept: Set<String> = emptySet(),
    /** How many ayahs «راجع أخطائي» would ask about. */
    val weak: Int = 0,
) {
    /** The similar ayahs to look at today ([pairId]). */
    val due: List<String> = record.duePairs(today, kept)
}

/**
 * The record behind the screens of «حفظي». The view is worked out once for each change of the record, away from the
 * main thread, and only while a screen shows it: nothing here runs while the reader turns pages.
 */
internal class HifzViewModel(
    private val hifz: HifzRepository,
    private val settings: SettingsRepository,
    private val logger: Logger,
) : ViewModel() {
    private val asked = settings.memorization.map { it.comparisons.keys to it.weakSpots().size }.distinctUntilChanged()

    /** `null` until the record has been read. */
    val state: StateFlow<HifzNow?> =
        combine(hifz.record, localDays(), asked) { record, today, (kept, weak) ->
            val planned = record.on(today)
            HifzNow(planned, hifzView(planned, today), today, kept, weak)
        }.flowOn(Dispatchers.Default)
            .catch { e -> logger.w(e) { "Could not read the record of memorization" } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), initialValue = null)

    /** What the parts of a screen change the record with, so that they need not know the view model. */
    val changes = HifzChanges(hifz, settings, viewModelScope, logger, Clock.System)

    /** What the microphone of a test needs to know of the reader's choices, and to write down. */
    val voiceOptions = settings.memorization

    /** The reader has read what listening does, downloads and keeps, here or in «تتبّع قراءتي». */
    fun introduceVoice() {
        viewModelScope.launch {
            logger.attempt("save that listening was explained") {
                settings.updateMemorization { it.copy(recitationIntroduced = true) }
            }
        }
    }

    /** The pages the plan of an earlier version has gone over, offered when the reader says what they know. */
    suspend fun previousPlan(): IntRange? {
        val plan =
            logger.loadOrNull("the earlier daily plan") { settings.memorization.first().dailyPlan } ?: return null
        val memorized = plan.fresh * (localDay() - plan.startDay)
        val last = minOf(plan.startPage + memorized - 1, Mushaf.PAGE_COUNT)
        return (plan.startPage..last).takeIf { !it.isEmpty() }
    }

    private companion object {
        /** Outlives a rotation, so the hub does not blink. */
        const val KEEP_MILLIS = 5_000L
    }
}

/** The changes the screens make to the stored record. In [scope], which outlives the screen that asked. */
internal class HifzChanges(
    private val hifz: HifzRepository,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val logger: Logger,
    private val clock: Clock,
) {
    fun now(): Long = clock.now().toEpochMilliseconds()

    /** Applies [commands] to the stored record in one write, then runs [then]: a screen that closes waits for it. */
    fun send(
        vararg commands: HifzCommand,
        then: () -> Unit = {},
    ) {
        scope.launch {
            logger.attempt("save the record of memorization") { hifz.apply(*commands) }
            then()
        }
    }

    /** Stores a finished test, as the [commands] it comes to, and what it found weak. */
    fun finish(commands: List<HifzCommand>) {
        send(*commands.toTypedArray())
        weaken(commands.filterIsInstance<HifzCommand.Test>().flatMap { it.test.missed })
    }

    /**
     * Puts the ayahs [missed] in a test among the weak spots, which «راجع مواضع ضعفي» asks about. That list is kept with
     * the options of the memorization, not in the record: the reader leaves it by mastering the ayah, which says nothing
     * of how firm its page is.
     */
    private fun weaken(missed: Collection<String>) {
        if (missed.isEmpty()) return
        scope.launch {
            logger.attempt("save the ayahs missed in a test") {
                settings.updateMemorization { it.copy(review = it.review.withConfirmed(missed)) }
            }
        }
    }

    /** The comparisons saved for review, for «المتشابهات» over a screen of «حفظي». */
    val comparisons =
        SavedComparisons(settings.memorization.map { it.comparisons }.distinctUntilChanged()) { id, note ->
            scope.launch {
                logger.attempt("save a comparison") {
                    settings.updateMemorization { it.withComparison(id, note) }
                }
            }
        }

    /** Changes the plan as it is stored, not as the screen last saw it. */
    fun changePlan(change: (HifzPlan) -> HifzPlan) {
        scope.launch {
            logger.attempt("save the plan of memorization") {
                hifz.update { it.after(HifzCommand.Plan(change(it.plan)), localDay()) }
            }
        }
    }
}

internal suspend fun HifzRepository.apply(vararg commands: HifzCommand) {
    val today = localDay()
    update { stored -> commands.fold(stored) { record, command -> record.after(command, today) } }
}
