package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Every change to a [HifzRecord]. The web app sends them as JSON, so a rule is written once. */
@Serializable
sealed interface HifzCommand {
    /** The reader's answers when they set the record up, or again: what it had stays, unless [Forget] took it away. */
    @Serializable
    @SerialName("begin")
    data class Begin(
        val plan: HifzPlan,
        val known: List<HifzKnown>,
    ) : HifzCommand

    /** Adds to what is memorized, or says again how firmly; of what was recited that corrects the last recitation. */
    @Serializable
    @SerialName("know")
    data class Know(
        val known: List<HifzKnown>,
    ) : HifzCommand

    @Serializable
    @SerialName("forget")
    data class Forget(
        val units: List<Int>,
    ) : HifzCommand

    /** Changes the plan; what is left of today is worked out again. */
    @Serializable
    @SerialName("plan")
    data class Plan(
        val plan: HifzPlan,
    ) : HifzCommand

    /** A lighter day, the usual one, or a portion on a day of rest. */
    @Serializable
    @SerialName("day")
    data class Day(
        val mode: HifzDayMode,
    ) : HifzCommand

    /** Recitations from memory; sent again with the same [HifzRecitation.at], it corrects them. */
    @Serializable
    @SerialName("recite")
    data class Recite(
        val recitations: List<HifzRecitation>,
        /** How long they took together, to learn the reader's pace; `null` when it was not measured. */
        val seconds: Int? = null,
    ) : HifzCommand

    @Serializable
    @SerialName("test")
    data class Test(
        val test: HifzTest,
    ) : HifzCommand

    /** What a take or a test, by the time [at] it goes by, says of similar ayahs; sent again, it corrects that. */
    @Serializable
    @SerialName("pairs")
    data class Pairs(
        val at: Long,
        val results: List<HifzPairResult>,
    ) : HifzCommand

    /** What a placement test found of [units] ([placement]). */
    @Serializable
    @SerialName("place")
    data class Place(
        val units: List<Int>,
        val grade: HifzStrength,
    ) : HifzCommand

    /** Keeps a test under its name, or changes the one with its id. */
    @Serializable
    @SerialName("save")
    data class Save(
        val test: HifzSavedTest,
    ) : HifzCommand

    @Serializable
    @SerialName("unsave")
    data class Unsave(
        val id: Long,
    ) : HifzCommand
}

/** Ayahs of a unit the reader says they know; the whole unit without [from] and [to]. */
@Serializable
data class HifzKnown(
    val unit: Int,
    val strength: HifzStrength = HifzStrength.UNTESTED,
    val from: Int? = null,
    val to: Int? = null,
)

@Serializable
data class HifzRecitation(
    val unit: Int,
    val at: Long,
    val grade: HifzStrength,
    val faults: Int = 0,
    val ayahs: List<Int> = emptyList(),
    /** The ayahs recited, when not all of the unit: a lesson. */
    val from: Int? = null,
    val to: Int? = null,
)

/** [command] applied on [today]. Pure: the caller stores what it returns. */
fun HifzRecord.after(
    command: HifzCommand,
    today: Int,
): HifzRecord =
    when (command) {
        is HifzCommand.Begin -> {
            HifzRecord(
                command.plan,
                units,
                active = active,
                tests = tests,
                started = true,
                pairs = pairs,
                saved = saved,
            ).knowing(command.known)
                .planned(today)
        }

        is HifzCommand.Know -> {
            knowing(command.known).planned(today)
        }

        is HifzCommand.Forget -> {
            val gone = command.units.toSet()
            copy(units = units.filter { it.id !in gone }).planned(today)
        }

        is HifzCommand.Plan -> {
            val next = copy(plan = command.plan)
            // Hiding the counts, or putting the advice off, asks for no other portion than the one already begun.
            val same = plan.copy(quiet = command.plan.quiet, adviceFrom = command.plan.adviceFrom) == command.plan
            if (same) next else next.planned(today)
        }

        is HifzCommand.Day -> {
            planned(today, command.mode)
        }

        is HifzCommand.Recite -> {
            command.recitations
                .fold(
                    on(today),
                ) { record, recitation -> record.recited(recitation, today) }
                .paced(command)
        }

        is HifzCommand.Test -> {
            tested(command.test)
        }

        is HifzCommand.Pairs -> {
            paired(command.at, command.results, today)
        }

        is HifzCommand.Place -> {
            placed(command, today).planned(today)
        }

        is HifzCommand.Save -> {
            keeping(command.test)
        }

        is HifzCommand.Unsave -> {
            copy(saved = saved.filter { it.id != command.id })
        }
    }

/** The record with the portion of [today]: the one it has, or a new one on a new day. */
fun HifzRecord.on(today: Int): HifzRecord = if (day?.day == today || !started) this else planned(today)

/** Works the portion out again, keeping what is recited. */
internal fun HifzRecord.planned(
    today: Int,
    mode: HifzDayMode? = null,
): HifzRecord {
    if (!started) return this
    val before = day?.takeIf { it.day == today }
    val known = units.mapTo(mutableSetOf()) { it.id }
    val kept = before?.items.orEmpty().filter { it.done && it.unit in known }
    val usual = if (weekdayOf(today) in plan.weekdays) HifzDayMode.NORMAL else HifzDayMode.REST
    // A day the calendar chose follows a change of the weekdays; one the reader chose stays.
    val chosen =
        mode ?: before?.run { this.mode.takeIf { chosen || (it == HifzDayMode.NORMAL && kept.isNotEmpty()) } }
    val byReader = mode != null || before?.chosen == true
    return copy(day = portion(today, chosen ?: usual, kept).copy(chosen = byReader))
}

private fun HifzRecord.recited(
    recitation: HifzRecitation,
    today: Int,
): HifzRecord {
    val unit = MushafUnits.of(recitation.unit)?.takeUnless { folded(recitation) } ?: return this
    val from = (recitation.from ?: unit.firstAyah).coerceIn(unit.ayahs)
    val to = (recitation.to ?: unit.lastAyah).coerceIn(from, unit.lastAyah)
    val result = HifzResult(recitation.at, today, recitation.grade, recitation.faults, recitation.ayahs)
    val before = units.find { it.id == unit.id }
    // Correcting a recitation must not make it one of the day it is corrected on.
    val first = before?.results?.find { it.at == recitation.at }
    val dated = if (first == null) result else result.copy(day = first.day)
    val after = before.learning(unit, from..to, dated)
    // A lesson that did not hold is not done, also when it was to add to a unit already begun.
    val held = after != null && from >= after.from && to <= after.to
    val items =
        day?.items.orEmpty().map {
            // Nor must correcting an earlier one tick off what is to be recited today.
            val recited = dated.day == today && it.unit == unit.id && it.from >= from && it.to <= to
            if (recited) it.copy(done = held) else it
        }
    return copy(
        units = (units.filter { it.id != unit.id } + listOfNotNull(after)).sortedBy { it.id },
        day = day?.copy(items = items),
        sweep = nextSweep(items),
        active = activeDays(active + dated.day),
    )
}

/** What [HifzRecord.active] keeps of [days]. */
internal fun activeDays(days: List<Int>): List<Int> = days.distinct().sorted().takeLast(KEPT_DAYS)

/** Older than every result still kept, it is one of those the base holds already: it cannot be corrected any more. */
private fun HifzRecord.folded(recitation: HifzRecitation): Boolean {
    val kept = units.find { it.id == recitation.unit }?.results.orEmpty()
    return kept.size >= KEPT_RESULTS && recitation.at < kept.first().at
}

/** The unit after a recitation of [ayahs]; `null` while it is not memorized. */
private fun HifzUnit?.learning(
    unit: MushafUnit,
    ayahs: IntRange,
    result: HifzResult,
): HifzUnit? {
    val lost = result.grade <= HifzStrength.LOST
    // Learning it is no review of it: the first one is tomorrow.
    val new = HifzState(step = 0, last = result.day, since = result.day)
    // The latest lesson corrected: judged again from what the unit was before it.
    val undone = this?.before?.takeIf { results.singleOrNull()?.at == result.at }
    return when {
        undone != null -> {
            undone.learning(unit, ayahs, result)
        }

        this == null -> {
            // A lesson that did not hold stays a lesson.
            if (lost) null else HifzUnit(unit.id, ayahs.first, ayahs.last, new).with(result)
        }

        ayahs.first >= from && ayahs.last <= to -> {
            // Corrected to «لم أستحضرها» right after it was learned: it is a lesson again.
            val learned = base == new && results.singleOrNull()?.at == result.at
            if (learned && lost) null else with(result)
        }

        // More of a unit already begun: the early reviews start again, for the whole of it.
        lost -> {
            this
        }

        else -> {
            // Its results so far are about less of it: they are part of its past, not of its new start.
            HifzUnit(id, minOf(from, ayahs.first), maxOf(to, ayahs.last), new, listOf(result), copy(before = null))
                .run { copy(learned = this@learning.lessons + beyond(this@learning, result.day)) }
        }
    }
}

/** The round goes on from the first unit of it left today, or after its last one. */
private fun HifzRecord.nextSweep(items: List<HifzItem>): Int {
    val round = items.filter { it.part == HifzPart.ROUND }
    val left = round.firstOrNull { !it.done }
    return when {
        round.none { it.done } -> sweep
        left != null -> left.unit
        else -> (round.last().unit + 1) % MushafUnits.all.size
    }
}

private fun HifzRecord.paced(command: HifzCommand.Recite): HifzRecord {
    val seconds = command.seconds ?: 0
    val lines =
        command.recitations.sumOf {
            MushafUnits
                .of(
                    it.unit,
                )?.run { lines(it.from ?: firstAyah, it.to ?: lastAyah) } ?: 0
        }
    // A line or two says little about a page.
    if (seconds <= 0 || lines < FAIR_SAMPLE) return this
    val page = (seconds * PAGE_LINES / lines).coerceIn(FASTEST_PAGE, SLOWEST_PAGE)
    return copy(plan = plan.copy(secondsPerPage = (plan.secondsPerPage * PACE_MEMORY + page) / (PACE_MEMORY + 1)))
}

/** Keeps the test, and brings back sooner what went wrong in it. */
private fun HifzRecord.tested(test: HifzTest): HifzRecord {
    val missed = test.missed.mapNotNull(AyahKey::parse).groupBy({ MushafUnits.ofAyah(it).id }, { it.ayah })
    return copy(
        tests = (listOf(test) + tests.filter { it.at != test.at }).take(KEPT_TESTS),
        active = activeDays(active + test.day),
        units =
            units.map { unit ->
                val ayahs = missed[unit.id] ?: return@map unit
                unit.with(HifzResult(test.at, test.day, HifzStrength.WEAK, ayahs.size, ayahs, probe = true))
            },
    )
}

internal const val KEPT_DAYS = 400
private const val KEPT_TESTS = 100
private const val FAIR_SAMPLE = 8
private const val FASTEST_PAGE = 40
private const val SLOWEST_PAGE = 600
private const val PACE_MEMORY = 4
