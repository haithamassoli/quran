package com.haithamassoli.aywabayan.core.sync

import com.haithamassoli.aywabayan.core.backup.MAX_REPORTS
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.repaired
import com.haithamassoli.aywabayan.core.hifz.withLessonOfPlan
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.wird.WirdNow
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdTaps
import com.haithamassoli.aywabayan.core.wird.erased
import com.haithamassoli.aywabayan.core.wird.repaired
import kotlinx.serialization.json.JsonElement

// Changed rows back into the reader's record.

/** The changes to the rows of [kind], by what follows its prefix. */
private fun <T : Any> Map<String, JsonElement?>.of(kind: SyncKind<T>): Map<String, T?> =
    entries
        .filter { Kinds.of(it.key) === kind }
        .associate { (key, value) -> key.removePrefix(kind.prefix) to value?.let(kind::decode) }

/** [this] with what [changes] adds, replaces and takes away. */
private fun <T : Any> List<T>.with(
    changes: Map<String, T?>,
    id: (T) -> Any,
): List<T> = if (changes.isEmpty()) this else filter { "${id(it)}" !in changes } + changes.values.filterNotNull()

private fun <T : Any> Map<String, T>.with(changes: Map<String, T?>): Map<String, T> =
    if (changes.isEmpty()) this else (this + changes).mapNotNull { (key, value) -> value?.let { key to it } }.toMap()

/** The one row of [kind], or [otherwise] when nothing changed it; [empty] once it is deleted. */
private fun <T : Any> Map<String, JsonElement?>.one(
    kind: SyncKind<T>,
    otherwise: T,
    empty: T,
): T = if (kind.prefix in this) this[kind.prefix]?.let(kind::decode) ?: empty else otherwise

internal fun HifzRecord.changed(changes: Map<String, JsonElement?>): HifzRecord {
    val plan = changes.one(Kinds.hifzPlan, HifzPlanRow(plan, started), HifzPlanRow())
    val day = changes.one(Kinds.hifzDay, HifzDayRow(day, sweep), HifzDayRow())
    return HifzRecord(
        plan = plan.plan,
        units = units.with(changes.of(Kinds.hifzUnit)) { it.id }.sortedBy { it.id },
        sweep = day.sweep,
        day = day.day,
        active = changes.one(Kinds.hifzActive, active, emptyList()),
        tests = tests.with(changes.of(Kinds.hifzTest)) { it.at }.sortedByDescending { it.at },
        started = plan.started,
        pairs = pairs.with(changes.of(Kinds.hifzPair)) { it.id }.sortedBy { it.id },
        saved = saved.with(changes.of(Kinds.hifzSaved)) { it.id }.sortedBy { it.id },
    ).repaired().withLessonOfPlan()
}

internal fun WirdRecord.changed(changes: Map<String, JsonElement?>): WirdRecord {
    val before = WirdGoalsRow(reading, tafsir, khatmaDays, surahs, pauses)
    val goals = changes.one(Kinds.wirdGoals, before, WirdGoalsRow())
    val last = days.lastOrNull()?.day
    val taps = days.associate { it.day to it.taps }
    val rows =
        days
            .map { WirdDayRow(it, now.takeIf { _ -> it.day == last }) }
            .with(changes.of(Kinds.wirdDay)) { it.read.day }
            .map { it.copy(read = it.read.copy(taps = taps[it.read.day] ?: WirdTaps())) }
            // A day erased on another device keeps the counts of this one's widget, as the record erased here does.
            .let { kept ->
                kept + erased().days.filter { day -> kept.none { it.read.day == day.day } }.map(::WirdDayRow)
            }.sortedBy { it.read.day }
    return WirdRecord(
        reading = goals.reading,
        tafsir = goals.tafsir,
        khatmaDays = goals.khatmaDays,
        surahs = goals.surahs,
        khatma = if (Kinds.wirdKhatma.prefix in changes) changes.of(Kinds.wirdKhatma).values.single() else khatma,
        khatmas = changes.one(Kinds.wirdFinished, khatmas, emptyList()),
        days = rows.map { it.read },
        now = rows.lastOrNull()?.now ?: WirdNow(),
        pauses = goals.pauses,
    ).repaired()
}

internal fun SyncPractice.changed(changes: Map<String, JsonElement?>): SyncPractice {
    val review = changes.of(Kinds.review)
    return SyncPractice(
        marks = marks.with(changes.of(Kinds.mark)),
        comparisons = comparisons.with(changes.of(Kinds.comparison)),
        pages = pages.with(changes.of(Kinds.page)) { it.page }.sortedBy { it.page },
        reports =
            reports
                .with(changes.of(Kinds.report)) { it.timestamp }
                .sortedByDescending { it.timestamp }
                .take(MAX_REPORTS),
        review =
            if (review.isEmpty()) {
                this.review
            } else {
                this.review
                    .byAyah()
                    .with(review)
                    .review()
            },
    )
}

internal fun ListeningFavorites.changed(changes: Map<String, JsonElement?>): ListeningFavorites =
    ListeningFavorites(
        reciters = reciters.with(changes.of(Kinds.favoriteReciter)),
        excerpts = excerpts.with(changes.of(Kinds.favoriteExcerpt)),
    )

private fun Set<String>.with(changes: Map<String, Boolean?>): Set<String> =
    this - changes.keys + changes.filterValues { it != null }.keys
