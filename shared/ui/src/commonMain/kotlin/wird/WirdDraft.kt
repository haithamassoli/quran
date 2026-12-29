package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdGoal
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaPlan
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdTemplate
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.goalOn
import com.haithamassoli.aywabayan.core.wird.khatmaCommand
import com.haithamassoli.aywabayan.core.wird.nextRamadan
import com.haithamassoli.aywabayan.core.wird.offers
import com.haithamassoli.aywabayan.core.wird.surahDays
import kotlinx.serialization.Serializable

/** What the reader is making or changing, until it is saved. Each kind keeps its own answers while another is looked at. */
@Serializable
internal data class WirdDraft(
    val kind: WirdKind,
    val khatma: KhatmaDraft,
    val surah: SurahDraft,
    val reading: GoalDraft,
    val tafsir: GoalDraft,
) {
    /** Seven days of rest are no wird: that is what ending it is for. */
    val complete: Boolean
        get() =
            when (kind) {
                WirdKind.READING -> reading.complete
                WirdKind.TAFSIR -> tafsir.complete
                WirdKind.KHATMA, WirdKind.SURAH -> true
            }
}

/** An amount for each day of the week. */
@Serializable
internal data class GoalDraft(
    val unit: WirdUnit,
    /** By weekday, from Sunday. */
    val amounts: List<Int>,
    val each: Boolean,
) {
    val complete: Boolean get() = unit == WirdUnit.OPEN || amounts.any { it > 0 }

    /** «مفتوح» hides the amounts and does not ask for them. */
    fun command(kind: WirdKind) =
        WirdCommand.Goal(kind, unit, if (unit == WirdUnit.OPEN) List(DAYS_IN_WEEK) { 0 } else amounts)
}

@Serializable
internal data class SurahDraft(
    val surah: Int,
    val weekdays: Set<Int>,
)

/** The wird of [one] as it is, or what [template] offers, a khatma from the page [at], or a new one to fill in. */
internal fun draftOf(
    now: WirdShown,
    one: WirdOne?,
    template: WirdTemplate?,
    at: Int? = null,
): WirdDraft {
    val record = now.record
    val today = now.today
    val draft =
        WirdDraft(
            one?.kind ?: WirdKind.KHATMA,
            khatmaDraft(now),
            SurahDraft(KAHF, setOf(FRIDAY)).of(one?.surah ?: KAHF, now),
            goalDraft(record.goalOn(WirdKind.READING, today), WirdKind.READING),
            goalDraft(record.goalOn(WirdKind.TAFSIR, today), WirdKind.TAFSIR),
        )
    val command = record.offers(today).find { it.template == template }?.command
    val taken = if (command == null) draft else draft.taking(command, today)
    return taken.copy(khatma = taken.khatma.copy(start = at))
}

private fun WirdDraft.taking(
    command: WirdCommand,
    today: Int,
): WirdDraft =
    when (command) {
        is WirdCommand.Goal -> {
            val goal = goalDraft(WirdGoal(today, command.unit, command.amounts), command.kind)
            if (command.kind == WirdKind.TAFSIR) {
                copy(kind = command.kind, tafsir = goal)
            } else {
                copy(kind = command.kind, reading = goal)
            }
        }

        is WirdCommand.Surah -> {
            copy(kind = WirdKind.SURAH, surah = SurahDraft(command.surah, command.weekdays))
        }

        is WirdCommand.Khatma -> {
            copy(
                kind = WirdKind.KHATMA,
                khatma = khatma.over(KhatmaScope.WHOLE).planned(command.plan, command.from, today),
            )
        }

        is WirdCommand.Plan -> {
            copy(kind = WirdKind.KHATMA, khatma = khatma.planned(command.plan, command.from ?: today, today))
        }

        else -> {
            this
        }
    }

private fun KhatmaDraft.planned(
    plan: WirdKhatmaPlan,
    from: Int,
    today: Int,
) = copy(
    dated = plan.end != null,
    end = plan.end ?: end,
    portion = khatmaPortion(plan.rate, plan.quarters),
    weekdays = plan.weekdays,
    ramadan =
        from > today,
)

/** The command that saves the draft. */
internal fun WirdDraft.command(now: WirdShown): WirdCommand =
    when (kind) {
        WirdKind.READING -> {
            reading.command(kind)
        }

        WirdKind.TAFSIR -> {
            tafsir.command(kind)
        }

        WirdKind.SURAH -> {
            WirdCommand.Surah(surah.surah, surah.weekdays)
        }

        WirdKind.KHATMA -> {
            khatma.run {
                now.record.khatmaCommand(
                    plan,
                    begins(now),
                    first,
                    last,
                    said(now.record.khatma),
                )
            }
        }
    }

private fun goalDraft(
    goal: WirdGoal?,
    kind: WirdKind,
): GoalDraft {
    val usual = if (kind == WirdKind.TAFSIR) TAFSIR_MINUTES else READING_MINUTES
    // An open wird has amounts of nothing, and «دقائق» would begin with them.
    val amounts =
        goal?.amounts?.takeIf { days -> days.size == DAYS_IN_WEEK && days.any { it > 0 } }
            ?: List(DAYS_IN_WEEK) { usual }
    return GoalDraft(goal?.unit ?: WirdUnit.MINUTES, amounts, each = amounts.toSet().size > 1)
}

/**
 * Another unit begins with its own usual amount: 60 minutes on a Friday are not 60 pages. The tafsir is only ever
 * counted in minutes, so its amounts are still there after «مفتوح».
 */
internal fun GoalDraft.of(
    next: WirdUnit,
    kind: WirdKind,
): GoalDraft =
    when {
        next == unit || next == WirdUnit.OPEN || kind == WirdKind.TAFSIR -> copy(unit = next)
        next == WirdUnit.PAGES -> GoalDraft(next, List(DAYS_IN_WEEK) { USUAL_PAGES }, each = false)
        else -> GoalDraft(next, List(DAYS_IN_WEEK) { READING_MINUTES }, each = false)
    }

/** The khatma under way as it is planned; after a finished one, another begins. */
private fun khatmaDraft(now: WirdShown): KhatmaDraft {
    val today = now.today
    val khatma = now.record.khatma?.takeIf { it.finished == null }
    val days =
        now.record
            .goalOn(WirdKind.KHATMA, maxOf(today, khatma?.from ?: 0))
            ?.amounts
            .orEmpty()
    val draft =
        KhatmaDraft(
            dated = khatma == null || khatma.end != null,
            end = khatma?.end ?: (today + DAYS_IN_MONTH - 1),
            portion = khatmaPortion(khatma?.rate ?: PAGES_IN_JUZ, khatma?.quarters),
            weekdays =
                days.indices
                    .filter { days[it] > 0 }
                    .ifEmpty { (0 until DAYS_IN_WEEK).toList() }
                    .toSet(),
            ramadan = khatma != null && khatma.end == nextRamadan(today).last,
        )
    return if (khatma == null) draft else draft.over(khatma.first..khatma.last)
}

/** The draft of [surah], on the days the reader has it on already. */
internal fun SurahDraft.of(
    surah: Int,
    now: WirdShown,
): SurahDraft = SurahDraft(surah, now.record.surahDays(surah, now.today).ifEmpty { weekdays })

private const val USUAL_PAGES = 4
private const val KAHF = 18
private const val FRIDAY = 5
