package com.haithamassoli.aywabayan.core.sync

import com.haithamassoli.aywabayan.core.backup.BackupIds
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.wird.WirdDay
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdTaps
import kotlinx.serialization.json.JsonElement

// The reader's record as rows.

internal typealias Rows = MutableMap<String, JsonElement>

internal fun <T : Any> Rows.put(
    kind: SyncKind<T>,
    id: Any,
    value: T,
) {
    this["${kind.prefix}$id"] = kind.encode(value)
}

internal fun Rows.rowsOf(hifz: HifzRecord) {
    val plan = HifzPlanRow(hifz.plan, hifz.started)
    // A record nobody began says nothing to the account.
    if (plan != HifzPlanRow()) put(Kinds.hifzPlan, "", plan)
    val day = HifzDayRow(hifz.day, hifz.sweep)
    if (day != HifzDayRow()) put(Kinds.hifzDay, "", day)
    if (hifz.active.isNotEmpty()) put(Kinds.hifzActive, "", hifz.active)
    for (unit in hifz.units) put(Kinds.hifzUnit, unit.id, unit)
    for (test in hifz.tests) put(Kinds.hifzTest, test.at, test)
    for (pair in hifz.pairs) put(Kinds.hifzPair, pair.id, pair)
    for (test in hifz.saved) put(Kinds.hifzSaved, test.id, test)
}

internal fun Rows.rowsOf(wird: WirdRecord) {
    val goals = WirdGoalsRow(wird.reading, wird.tafsir, wird.khatmaDays, wird.surahs, wird.pauses)
    if (goals != WirdGoalsRow()) put(Kinds.wirdGoals, "", goals)
    wird.khatma?.let { put(Kinds.wirdKhatma, "", it) }
    if (wird.khatmas.isNotEmpty()) put(Kinds.wirdFinished, "", wird.khatmas)
    val last = wird.days.lastOrNull()?.day
    for (day in wird.days) {
        // The widget's count is of this device's widget. A day with nothing else is left by an erased record (`erased`).
        val read = day.copy(taps = WirdTaps())
        if (day.taps != WirdTaps() && read == WirdDay(day.day)) continue
        put(Kinds.wirdDay, day.day, WirdDayRow(read, wird.now.takeIf { day.day == last }))
    }
}

internal fun Rows.rowsOf(practice: SyncPractice) {
    for ((word, mark) in practice.marks) put(Kinds.mark, word, mark)
    for ((pair, text) in practice.comparisons) put(Kinds.comparison, pair, text)
    for (page in practice.pages) put(Kinds.page, page.page, page)
    for (report in practice.reports) put(Kinds.report, report.timestamp, report)
    for ((ayah, review) in practice.review.byAyah()) put(Kinds.review, ayah, review)
}

internal fun Rows.rowsOf(favorites: ListeningFavorites) {
    for (id in favorites.reciters) if (Kinds.favoriteReciter.takes(id)) put(Kinds.favoriteReciter, id, true)
    for (id in favorites.excerpts) if (Kinds.favoriteExcerpt.takes(id)) put(Kinds.favoriteExcerpt, id, true)
}

/** The server refuses a key of over 200 characters, and the whole push with it. An imported file may hold such an id. */
private fun SyncKind<*>.takes(id: String) = prefix.length + id.length <= LONGEST_KEY && BackupIds.isReciter(id)

private const val LONGEST_KEY = 200
