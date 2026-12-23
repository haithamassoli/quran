package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.mushaf.WordRef

/**
 * What a take has heard, as the spans the tracker observed, and which words of the page it uncovered. Kept for the
 * whole take: a page that opens later shows what was heard of it. While [Teacher] has stopped the reader, the page
 * shows nothing from the missed word on.
 */
internal class HeardWords {
    private val spans = mutableListOf<HeardSpan>()

    /** What was heard from the missed word on while the take waits there: it counts only if the reader goes on. */
    private val held = mutableListOf<HeardSpan>()

    /** The words uncovered here: covering them again must not take what the reader uncovered. */
    private val voiced = mutableSetOf<WordRef>()

    /** Words of the spans that Tilawa took back, until they are heard again. */
    private val withdrawn = mutableSetOf<WordRef>()

    /** Replay just the evidence on a newly printed page. */
    fun attach(page: Memorization) {
        voiced.clear()
        for (span in spans) uncover(span, page)
    }

    /** @param limit the word the take waits at, if any. */
    fun hear(
        first: WordRef,
        last: WordRef,
        limit: WordRef?,
        page: Memorization,
    ) {
        val span = HeardSpan(first, last)
        val shown = span.before(limit)
        val returned = withdrawn.removeAll { it in span }
        val previous = spans.lastOrNull()
        if (previous == shown && !returned) return
        if (shown.limit != null) held.add(span)
        if (previous != null && shown.covers(previous)) spans.removeAt(spans.lastIndex)
        spans.add(shown)
        uncover(shown, page, previous.takeUnless { returned })
    }

    /** Covers [words] again, except those the reader uncovered. */
    fun withdraw(
        words: Collection<WordRef>,
        page: Memorization,
    ) {
        withdrawn.addAll(words)
        page.setPageVisible(false, words.filter(voiced::remove))
    }

    /** One word, without evidence that it was read. */
    fun uncover(
        word: WordRef,
        page: Memorization,
    ) {
        if (page.reveal(word)) voiced.add(word)
    }

    /** Covers the missed word and what the voice uncovered after it. */
    fun hold(
        missed: WordRef,
        page: Memorization,
    ) {
        val beyond = spans.filterNot { missed.after(it.last) }
        val shown = (spans + held).map { it.before(missed) }.distinct()
        spans.clear()
        spans.addAll(shown)
        held.addAll(beyond)
        val hidden = voiced.filterNotTo(mutableSetOf()) { missed.after(it) }
        page.setPageVisible(false, hidden.toList())
        voiced.removeAll(hidden)
    }

    /** The reader has read the missed word, and reads on from there: what came before the retry stays covered. */
    fun drop() = held.clear()

    /** The reader goes on without a retry. */
    fun release(page: Memorization) {
        spans.addAll(held)
        held.clear()
        for (span in spans) uncover(span, page)
    }

    /** Shows [word] here and on every later visit to its page. */
    fun concede(word: WordRef) {
        withdrawn.remove(word)
        spans.add(HeardSpan(word, word))
    }

    fun clear() {
        spans.clear()
        held.clear()
        voiced.clear()
        withdrawn.clear()
    }

    private fun uncover(
        span: HeardSpan,
        page: Memorization,
        previous: HeardSpan? = null,
    ) {
        val words = page.words
        if (words.isEmpty() || span.first.after(words.last()) || words.first().after(span.last)) return
        for (word in words - withdrawn) {
            if (word in span && (previous == null || word !in previous)) uncover(word, page)
        }
    }
}

/** Coordinates stay in mushaf order even when the first word is on the previous page. */
private data class HeardSpan(
    val first: WordRef,
    val last: WordRef,
    /** The word a teacher stopped at: from there on the page shows nothing of the span. */
    val limit: WordRef? = null,
) {
    operator fun contains(word: WordRef): Boolean =
        !first.after(word) && !word.after(last) && (limit == null || limit.after(word))

    fun covers(other: HeardSpan) = other.first in this && other.last in this

    fun before(word: WordRef?): HeardSpan =
        if (word == null || word.after(last) || limit?.let(word::after) == true) this else copy(limit = word)
}

internal fun WordRef.after(other: WordRef) = ayah > other.ayah || (ayah == other.ayah && word > other.word)
