package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.AyahKey

/**
 * Builds the index of one book ([TafsirIndex] reads it), entry by entry in the order of the mushaf.
 *
 * The lists of passages are kept packed while they grow, as they are written: the 23 million characters of الطبري need
 * a few megabytes, not the text itself nor an object per word.
 */
class TafsirIndexWriter {
    private class Postings {
        val bytes = ByteSink(INITIAL_POSTINGS)
        var last = -1
        var count = 0

        fun add(
            passage: Int,
            times: Int,
        ) {
            // Most words stand once in a passage: the low bit says so and spares the count.
            val gap = (passage - last) shl 1
            if (times == 1) {
                bytes.varint(gap)
            } else {
                bytes.varint(gap or 1)
                bytes.varint(times)
            }
            last = passage
            count++
        }
    }

    private val postings = HashMap<String, Postings>()

    // The stem of each base form, to leave out the lists that would repeat the stem's.
    private val stems = HashMap<String, String>()
    private val passages = ByteSink(INITIAL_PASSAGES)
    private var count = 0
    private var totalWords = 0

    /** Adds the [raw] text of the entry of [ayah]. Entries come in ascending order. */
    fun add(
        ayah: AyahKey,
        raw: String,
    ) {
        val text = tafsirPlainText(raw)
        tafsirPassages(text).forEachIndexed { number, range ->
            addPassage(ayah.indexKey, number, text.substring(range.first, range.last + 1))
        }
    }

    internal fun addPassage(
        key: Int,
        number: Int,
        text: String,
    ) {
        val words = searchWords(text)
        if (words.isEmpty()) return
        val times = HashMap<String, Int>()
        for (word in words) {
            times[word.stem] = (times[word.stem] ?: 0) + 1
            val exact = EXACT + word.base
            times[exact] = (times[exact] ?: 0) + 1
            stems[exact] = word.stem
        }
        for ((term, occurrences) in times) postings.getOrPut(term) { Postings() }.add(count, occurrences)
        passages.int(key)
        passages.short(number)
        passages.short(words.size)
        passages.short(text.hashCode() and TafsirIndex.TEXT_MARK)
        totalWords += words.size
        count++
    }

    /** The finished index; the writer is not used after it. */
    fun build(): ByteArray {
        val terms = postings.keys.sorted()
        val lists = ByteSink(terms.size * INITIAL_POSTINGS)
        val dictionary = ByteSink(terms.size * INITIAL_POSTINGS)
        val blocks = ByteSink(terms.size / TafsirIndex.BLOCK * Int.SIZE_BYTES * 2 + Int.SIZE_BYTES * 2)
        terms.forEachIndexed { index, term ->
            if (index % TafsirIndex.BLOCK == 0) {
                blocks.int(dictionary.size)
                blocks.int(lists.size)
            }
            val list = postings.getValue(term)
            // The only form of its stem is found wherever the stem is: a count of 0 says to read the stem's list.
            val same = stems[term]?.let { postings.getValue(it).count == list.count } == true
            dictionary.varint(term.length)
            for (char in term) dictionary.byte(TafsirIndex.byteOf(char))
            dictionary.varint(if (same) 0 else list.count)
            dictionary.varint(if (same) 0 else list.bytes.size)
            if (!same) lists.bytes(list.bytes)
        }
        val out = ByteSink(TafsirIndex.HEADER + passages.size + blocks.size + dictionary.size + lists.size)
        out.int(TafsirIndex.MAGIC)
        out.int(TafsirIndex.FORMAT)
        out.int(count)
        out.int(totalWords)
        out.int(terms.size)
        out.int(dictionary.size)
        out.int(lists.size)
        out.bytes(passages)
        out.bytes(blocks)
        out.bytes(dictionary)
        out.bytes(lists)
        return out.toByteArray()
    }

    private companion object {
        const val INITIAL_POSTINGS = 8
        const val INITIAL_PASSAGES = 1 shl 16
    }
}

/** What an index calls an ayah: `surah * 1000 + ayah`, the key of the data pack. */
internal val AyahKey.indexKey: Int get() = surah * KEY_BASE + ayah

internal const val KEY_BASE = 1_000

/** The mark before a base form, which keeps it apart from a stem of the same letters. */
internal const val EXACT = "="
