package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.practice.weaknessDue
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.ReviewBook

/** Keep a single question per ayah even if several words in it require attention. */
internal fun Memorization.weakSpots(): List<AyahKey> = options.weakSpots()

internal fun MemorizationPreferences.weakSpots(): List<AyahKey> {
    val book = review
    val due =
        buildSet {
            addAll(marks.keys.map { it.substringBeforeLast(':') })
            comparisons.keys.forEach { addAll(it.split("|")) }
            addAll(book.confirmed.map { it.ayahId() })
            book.peeks.forEach { (word, n) -> if (weaknessDue(n, 0, false)) add(word.ayahId()) }
            book.retries.forEach { (key, n) -> if (weaknessDue(0, n, false)) add(key) }
            removeAll(book.mastered)
        }
    return due.mapNotNull(AyahKey::parse).sorted()
}

private fun String.ayahId() = substringBeforeLast(':').takeIf { ':' in it } ?: this

internal fun Memorization.recordHints(words: Set<WordRef>) {
    if (words.isEmpty()) return
    val book = options.review
    val counts = book.peeks.toMutableMap()
    val due = mutableSetOf<String>()
    words.forEach { word ->
        val key = word.toString()
        val count = counts.getOrElse(key) { 0 }
        if (!weaknessDue(count, 0, false)) counts[key] = count + 1
        if (weaknessDue(count + 1, 0, false)) due.add(key.ayahId())
    }
    revise(book.copy(peeks = counts, mastered = book.mastered - due))
}

internal fun Memorization.retryAyahs(ayahs: Collection<AyahKey>) {
    val book = options.review
    val counts = book.retries.toMutableMap()
    val due = mutableSetOf<String>()
    ayahs.forEach { ayah ->
        val key = ayah.toString()
        val count = counts.getOrElse(key) { 0 }
        if (!weaknessDue(0, count, false)) counts[key] = count + 1
        if (weaknessDue(0, count + 1, false)) due.add(key)
    }
    revise(book.copy(retries = counts, mastered = book.mastered - due))
}

internal fun Memorization.confirmSpot(key: String) = revise(options.review.withConfirmed(listOf(key)))

/** With each of [keys], an ayah or a word of one, a weak spot until the reader says it is mastered (again). */
internal fun ReviewBook.withConfirmed(keys: Collection<String>): ReviewBook =
    copy(confirmed = confirmed + keys, mastered = mastered - keys.map { it.ayahId() }.toSet())

/** Clear old evidence so a mastered ayah only returns after fresh trouble or an explicit mark. */
internal fun Memorization.master(key: AyahKey) {
    val book = options.review
    val id = key.toString()
    revise(
        book.copy(
            peeks = book.peeks.filterKeys { it.ayahId() != id },
            retries = book.retries - id,
            confirmed = book.confirmed.filterNot { it.ayahId() == id }.toSet(),
            mastered = book.mastered + id,
        ),
    )
}

private fun Memorization.revise(book: ReviewBook) {
    if (options.review != book) configure(options.copy(review = book))
}

internal fun Memorization.saveComparison(
    id: String,
    note: String?,
) = configure(options.withComparison(id, note))

/**
 * With the comparison [id] and its [note], or without it when that is null. Adding a pair explicitly requests a fresh
 * review, even when both ayahs were once mastered.
 */
internal fun MemorizationPreferences.withComparison(
    id: String,
    note: String?,
): MemorizationPreferences {
    if (note == null) return copy(comparisons = comparisons - id)
    val fresh = if (id in comparisons) review else review.copy(mastered = review.mastered - id.split("|").toSet())
    return copy(comparisons = comparisons + (id to note), review = fresh)
}
