package com.haithamassoli.aywabayan.core.sync

import com.haithamassoli.aywabayan.core.backup.ReviewBackup

// The review queue of the exercises, which a device keeps as four lists and the account by ayah.

internal fun ReviewBackup.byAyah(): Map<String, ReviewRow> {
    val rows = mutableMapOf<String, ReviewRow>()

    fun change(
        id: String,
        to: ReviewRow.(word: Int) -> ReviewRow,
    ) {
        val parts = id.split(':')
        val ayah = parts.take(AYAH_PARTS).joinToString(":")
        rows[ayah] = (rows[ayah] ?: ReviewRow()).to(parts.getOrNull(AYAH_PARTS)?.toIntOrNull() ?: 0)
    }
    for ((word, times) in peeks) change(word) { copy(peeks = peeks + (it to times)) }
    for ((ayah, times) in retries) change(ayah) { copy(retries = times) }
    for (place in confirmed) change(place) { copy(confirmed = (confirmed + it).sorted()) }
    for (ayah in mastered) change(ayah) { copy(mastered = true) }
    // In one order whatever the order they were noted in: the same queue is the same row.
    return rows.mapValues { (_, row) ->
        row.copy(
            peeks =
                row.peeks.entries
                    .sortedBy { it.key }
                    .associate { it.toPair() },
        )
    }
}

internal fun Map<String, ReviewRow>.review() =
    ReviewBackup(
        peeks = flatMap { (ayah, row) -> row.peeks.map { (word, times) -> "$ayah:$word" to times } }.toMap(),
        retries = filterValues { it.retries > 0 }.mapValues { it.value.retries },
        confirmed = flatMap { (ayah, row) -> row.confirmed.map { if (it == 0) ayah else "$ayah:$it" } },
        mastered = filterValues { it.mastered }.keys.toList(),
    )

private const val AYAH_PARTS = 2
