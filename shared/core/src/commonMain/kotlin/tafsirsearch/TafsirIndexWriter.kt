package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.AyahKey

/**
 * Builds the index of one book ([TafsirIndex] reads it), entry by entry in the order of the mushaf.
 *
 * The lists of passages are kept packed while they grow, as they are written, and there is one object per word: a phone
 * gives an app 192 MB, and the largest book, 160 MB of text, has hundreds of thousands of words.
 */
class TafsirIndexWriter {
    private class Postings : ByteSink(INITIAL_POSTINGS) {
        var last = -1
        var count = 0

        fun add(
            passage: Int,
            times: Int,
        ) {
            // Most words stand once in a passage: the low bit says so and spares the count.
            val gap = (passage - last) shl 1
            if (times == 1) {
                varint(gap)
            } else {
                varint(gap or 1)
                varint(times)
            }
            last = passage
            count++
        }
    }

    private val postings = HashMap<String, Postings>()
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
        val parts = parts()
        val out = ByteSink(parts.sumOf { it.size })
        parts.forEach(out::bytes)
        return out.toByteArray()
    }

    /**
     * Hands the finished index to [write] piece by piece, the first `count` bytes of each array: the index of the
     * largest book is 46 MB, which a phone cannot hold beside the lists it is made of. The writer is not used after it.
     */
    fun writeTo(write: (bytes: ByteArray, count: Int) -> Unit) = parts().forEach { it.writeTo(write) }

    /** The parts of the index in the order of the file; the lists are the ones collected, not copies. */
    private fun parts(): List<ByteSink> {
        val terms = postings.keys.sorted()
        val parts = ArrayList<ByteSink>(terms.size + PARTS_BEFORE_LISTS)
        val header = ByteSink(TafsirIndex.HEADER)
        var listsSize = 0
        val dictionary = ByteSink(terms.size * BYTES_PER_TERM)
        val blocks = ByteSink(terms.size / TafsirIndex.BLOCK * Int.SIZE_BYTES * 2 + Int.SIZE_BYTES * 2)
        parts += listOf(header, passages, blocks, dictionary)
        terms.forEachIndexed { index, term ->
            if (index % TafsirIndex.BLOCK == 0) {
                blocks.int(dictionary.size)
                blocks.int(listsSize)
            }
            val list = postings.getValue(term)
            // The only form of its stem is found wherever the stem is: a count of 0 says to read the stem's list.
            val same = term.startsWith(EXACT) && postings.getValue(stemOf(term.substring(1))).count == list.count
            dictionary.varint(term.length)
            for (char in term) dictionary.byte(TafsirIndex.byteOf(char))
            dictionary.varint(if (same) 0 else list.count)
            dictionary.varint(if (same) 0 else list.size)
            if (!same) {
                parts += list
                listsSize += list.size
            }
        }
        header.int(TafsirIndex.MAGIC)
        header.int(TafsirIndex.FORMAT)
        header.int(count)
        header.int(totalWords)
        header.int(terms.size)
        header.int(dictionary.size)
        header.int(listsSize)
        return parts
    }

    private companion object {
        /** Half of the words of a book stand in one or two passages. */
        const val INITIAL_POSTINGS = 4
        const val BYTES_PER_TERM = 12
        const val PARTS_BEFORE_LISTS = 4
        const val INITIAL_PASSAGES = 1 shl 16
    }
}

/** What an index calls an ayah: `surah * 1000 + ayah`, the key of the data pack. */
internal val AyahKey.indexKey: Int get() = surah * KEY_BASE + ayah

internal const val KEY_BASE = 1_000

/** The mark before a base form, which keeps it apart from a stem of the same letters. */
internal const val EXACT = "="
