package com.haithamassoli.aywabayan.ui.hifz

import com.haithamassoli.aywabayan.core.hifz.HifzAhead
import com.haithamassoli.aywabayan.core.hifz.HifzGoal
import com.haithamassoli.aywabayan.core.hifz.HifzGoalKind
import com.haithamassoli.aywabayan.core.hifz.HifzGoalView
import com.haithamassoli.aywabayan.core.hifz.HifzPages
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzScope
import com.haithamassoli.aywabayan.core.hifz.HifzTarget
import com.haithamassoli.aywabayan.core.hifz.HifzTargetView
import com.haithamassoli.aywabayan.core.hifz.HifzTemplate
import com.haithamassoli.aywabayan.core.hifz.MOST_NEW_LINES
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.hifz.aim
import com.haithamassoli.aywabayan.core.hifz.aimedAt
import com.haithamassoli.aywabayan.core.hifz.hifzOffers
import com.haithamassoli.aywabayan.core.hifz.hifzView
import com.haithamassoli.aywabayan.core.hifz.inTime
import com.haithamassoli.aywabayan.core.hifz.planning
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_juz
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_surah
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_tab
import com.haithamassoli.aywabayan.ui.resources.hifz_from_pages
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_kind_exam
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_kind_taraweeh
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource

/** What the reader sets out for; [kind] of the goal it is, or `null` for something to memorize. */
internal enum class AimTab(
    val label: StringResource,
    val kind: HifzGoalKind? = null,
) {
    HIFZ(Res.string.hifz_aim_tab),
    EXAM(Res.string.hifz_goal_kind_exam, HifzGoalKind.EXAM),
    TARAWEEH(Res.string.hifz_goal_kind_taraweeh, HifzGoalKind.TARAWEEH),
}

/** What the parts to memorize are named by. */
internal enum class AimParts(
    val label: StringResource,
    /** What is chosen first: the end of the mushaf, where most begin. */
    val usual: IntRange,
) {
    SURAH(Res.string.hifz_aim_surah, AN_NABA..AN_NABA),
    JUZ(Res.string.hifz_aim_juz, MushafUnits.JUZS..MushafUnits.JUZS),
    PAGES(Res.string.hifz_from_pages, MushafUnits.pagesOfJuz(MushafUnits.JUZS)),
}

/** «هدفي» while it is being filled in: what is on its three tabs, of which the open one is saved. */
@Serializable
internal data class AimDraft(
    val tab: AimTab,
    val parts: AimParts,
    /** The first and the last surah, juz or page. */
    val from: Int,
    val to: Int,
    /** The day to have it by; `null` for so many [lines] a day. */
    val by: Int?,
    val lines: Int,
    val weekdays: Set<Int>,
    /** The exam or the nights, whichever of them the tab is about. */
    val goal: HifzGoal,
) {
    val scope: HifzScope
        get() =
            when (parts) {
                AimParts.SURAH -> HifzScope(surahs = (from..to).toList())
                AimParts.JUZ -> HifzScope(juzs = (from..to).toList())
                AimParts.PAGES -> HifzScope(pages = listOf(HifzPages(from, to)))
            }

    fun of(parts: AimParts) = copy(parts = parts, from = parts.usual.first, to = parts.usual.last)

    /** One part alone moves whole: whoever changes «النبأ» for «الملك» did not ask for all that is between them. */
    fun startingAt(part: Int) = copy(from = part, to = if (from == to) part else maxOf(part, to))
}

/** What there is already, or the ready target [template], to change. */
internal fun aimDraftOf(
    now: HifzNow,
    template: HifzTemplate? = null,
): AimDraft {
    val ready =
        template?.let { chosen ->
            now.record
                .hifzOffers(now.today)
                .find { it.template == chosen }
                ?.plan
        }
    val plan = ready ?: now.record.plan
    val scope = plan.target?.scope ?: template?.scope
    // The view has none that is over: the reader no longer prepares for it.
    val goal =
        now.view.goal
            ?.goal
            .takeIf { ready == null }
    val parts = scope?.parts() ?: AimParts.JUZ
    val range = scope?.range(parts) ?: parts.usual
    return AimDraft(
        tab = AimTab.entries.first { it.kind == goal?.kind },
        parts = parts,
        from = range.first,
        to = range.last,
        by = plan.target?.by,
        lines = plan.newLines.takeIf { it > 0 } ?: HALF_PAGE,
        weekdays = plan.weekdays,
        goal = goal ?: HifzGoal(HifzGoalKind.EXAM, now.today + DAYS_IN_MONTH),
    )
}

private fun HifzScope.parts(): AimParts =
    when {
        surahs.isNotEmpty() -> AimParts.SURAH
        pages.isNotEmpty() -> AimParts.PAGES
        else -> AimParts.JUZ
    }

private fun HifzScope.range(parts: AimParts): IntRange =
    when (parts) {
        AimParts.SURAH -> surahs.min()..surahs.max()
        AimParts.PAGES -> pages.minOf { it.first }..pages.maxOf { it.last }
        AimParts.JUZ -> (juzs.minOrNull() ?: 1)..(juzs.maxOrNull() ?: MushafUnits.JUZS)
    }

/** The plan without what it was to reach. */
internal fun HifzPlan.withoutAim(): HifzPlan = (if (target == null) this else aimedAt(null)).copy(goal = null)

/** What a [draft] comes to. */
internal class AimOutcome(
    val draft: AimDraft,
    /** The plan to save; `null` when the day is too near for what is to be memorized. */
    val plan: HifzPlan?,
    val target: HifzTargetView?,
    val goal: HifzGoalView?,
    val days: List<HifzAhead>,
    /** The first day that is not too near, when the one chosen is. */
    val nearest: Int? = null,
) {
    /** All of it is memorized already, so there is nothing to set out for. */
    val known: Boolean get() = target?.pagesLeft == 0

    /** An exam that was yesterday is none to prepare for. */
    val ready: Boolean get() = plan != null && if (draft.tab == AimTab.HIFZ) !known else goal != null
}

/** Simulates days, and for a chosen day every amount that could reach it: not for the main thread. */
internal fun AimDraft.comesTo(
    record: HifzRecord,
    today: Int,
): AimOutcome {
    val plan = plan(record, today)
    if (plan == null) {
        val most = record.aim(aimed(record.plan, by = null, MOST_NEW_LINES), today, count = 0).target
        return AimOutcome(this, null, most, null, emptyList(), nearest = most?.end)
    }
    val aim = record.aim(plan, today)
    val goal = if (tab == AimTab.HIFZ) null else hifzView(record.after(record.planning(plan), today), today).goal
    return AimOutcome(this, plan, aim.target, goal, aim.days)
}

private fun AimDraft.plan(
    record: HifzRecord,
    today: Int,
): HifzPlan? {
    val kind = tab.kind
    return when {
        kind != null -> record.plan.withoutAim().copy(goal = goal.copy(kind = kind))
        by == null -> aimed(record.plan, by, lines)
        else -> record.inTime(aimed(record.plan, by, lines), today)
    }
}

/** Setting out again ends a pause, as it does with a ready target: a plan that stands still reaches nothing. */
private fun AimDraft.aimed(
    plan: HifzPlan,
    by: Int?,
    lines: Int,
): HifzPlan = plan.copy(weekdays = weekdays, paused = false).aimedAt(HifzTarget(scope, by), lines)

internal const val DAYS_IN_MONTH = 30

/** The surah the last juz begins with. */
private const val AN_NABA = 78
