package com.haithamassoli.aywabayan.core.tafsirsearch

/** Where the bytes of an index are: in memory, or in a file read a piece at a time. */
interface IndexBytes {
    val size: Int

    /** [count] bytes from [offset] on. */
    fun read(
        offset: Int,
        count: Int,
    ): ByteArray
}

/** An index held in memory. */
class MemoryIndexBytes(
    private val bytes: ByteArray,
) : IndexBytes {
    override val size: Int get() = bytes.size

    override fun read(
        offset: Int,
        count: Int,
    ): ByteArray = bytes.copyOfRange(offset, offset + count)
}

/** The bytes are no index of this [TafsirIndex.FORMAT]: it has to be built again. */
class TafsirIndexException(
    message: String,
) : Exception(message)

/**
 * The index of one book: which passages have a word, and how often. It holds words, not text, and is a small part of the
 * book's size (docs/internals/tafsir-search.md has the figures).
 *
 * One engine in common code rather than SQLite's FTS5, which the phones and the server have and the browser does not:
 * the books a reader downloads on the web are in IndexedDB, and results must not depend on where a book is kept. It also
 * ranks over several books as if they were one (`rankPassages`), which one FTS5 table per book cannot.
 *
 * Opening reads the passages and the words, about a tenth of the file; a search then reads the lists of its words.
 *
 * @throws TafsirIndexException when [bytes] is not an index of this format.
 */
class TafsirIndex(
    private val bytes: IndexBytes,
) {
    constructor(bytes: ByteArray) : this(MemoryIndexBytes(bytes))

    val passageCount: Int
    internal val totalWords: Int
    private val termCount: Int
    private val passages: ByteArray
    private val blocks: ByteArray
    private val dictionary: ByteArray
    private val listsOffset: Int

    init {
        if (bytes.size < HEADER) throw TafsirIndexException("Too short: ${bytes.size} bytes")
        val header = ByteReader(bytes.read(0, HEADER))
        if (header.int() != MAGIC || header.int() != FORMAT) throw TafsirIndexException("Another format")
        passageCount = header.int()
        totalWords = header.int()
        termCount = header.int()
        val dictionarySize = header.int()
        val blocksSize = (termCount + BLOCK - 1) / BLOCK * BLOCK_ENTRY
        val passagesSize = passageCount * PASSAGE_ENTRY
        listsOffset = HEADER + passagesSize + blocksSize + dictionarySize
        if (bytes.size != listsOffset + header.int()) throw TafsirIndexException("Cut short: ${bytes.size} bytes")
        passages = bytes.read(HEADER, passagesSize)
        blocks = bytes.read(HEADER + passagesSize, blocksSize)
        dictionary = bytes.read(HEADER + passagesSize + blocksSize, dictionarySize)
    }

    /** The key passage [passage] was added under: the ayah's, or the topic's row. */
    internal fun keyOf(passage: Int): Int = passages.intAt(passage * PASSAGE_ENTRY)

    /** The number of [passage] among those of its entry. */
    internal fun numberOf(passage: Int): Int = passages.shortAt(passage * PASSAGE_ENTRY + NUMBER_AT)

    internal fun wordsOf(passage: Int): Int = passages.shortAt(passage * PASSAGE_ENTRY + WORDS_AT)

    /** A mark of the text of [passage]: two passages of one text have the same. */
    internal fun textOf(passage: Int): Int = passages.shortAt(passage * PASSAGE_ENTRY + TEXT_AT)

    /** Whether anything was added under [key]. */
    internal fun has(key: Int): Boolean {
        var low = 0
        var high = passageCount - 1
        while (low < high) {
            val middle = (low + high) / 2
            if (keyOf(middle) < key) low = middle + 1 else high = middle
        }
        return passageCount > 0 && keyOf(low) == key
    }

    /** A word of the dictionary: how many passages have it, and where their list is. */
    internal class Term(
        val count: Int,
        val offset: Int,
        val length: Int,
    )

    /** The entry of [term], a stem or an [EXACT] base form; `null` when the book has no such word. */
    internal fun find(term: String): Term? {
        val wanted = IntArray(term.length) { byteOf(term[it]) }
        var low = 0
        var high = blocks.size / BLOCK_ENTRY - 1
        // The last block that starts at or before the word.
        while (low < high) {
            val middle = (low + high + 1) / 2
            val first = ByteReader(dictionary, blocks.intAt(middle * BLOCK_ENTRY))
            val length = first.varint()
            if (compareAt(first.position, length, wanted) <= 0) low = middle else high = middle - 1
        }
        if (high < 0) return null
        var found: Term? = null
        scan(low) { at, length, count, offset, size ->
            val order = compareAt(at, length, wanted)
            if (order == 0) found = Term(count, offset, size)
            order < 0
        }
        return found
    }

    /** Calls [visit] with every stem of the book and the number of passages that have it. */
    internal fun forEachStem(visit: (stem: String, count: Int) -> Unit) {
        for (block in 0 until blocks.size / BLOCK_ENTRY) {
            scan(block) { at, length, count, _, _ ->
                if (dictionary[at].toInt() != byteOf(EXACT[0])) {
                    visit(CharArray(length) { charOf(dictionary[at + it].toInt()) }.concatToString(), count)
                }
                true
            }
        }
    }

    /** Calls [visit] with each passage of [term] and how often it has the word. */
    internal inline fun forEachPassage(
        term: Term,
        visit: (passage: Int, times: Int) -> Unit,
    ) {
        val list = bytes.read(listsOffset + term.offset, term.length)
        val reader = ByteReader(list)
        var passage = -1
        while (reader.position < list.size) {
            val gap = reader.varint()
            passage += gap ushr 1
            visit(passage, if (gap and 1 == 0) 1 else reader.varint())
        }
    }

    /** Reads block [block] until [visit] returns false: the word's place, its length, its count and its list. */
    private inline fun scan(
        block: Int,
        visit: (at: Int, length: Int, count: Int, offset: Int, size: Int) -> Boolean,
    ) {
        val reader = ByteReader(dictionary, blocks.intAt(block * BLOCK_ENTRY))
        var offset = blocks.intAt(block * BLOCK_ENTRY + Int.SIZE_BYTES)
        for (i in 0 until minOf(BLOCK, termCount - block * BLOCK)) {
            val length = reader.varint()
            val at = reader.position
            reader.position += length
            val count = reader.varint()
            val size = reader.varint()
            if (!visit(at, length, count, offset, size)) return
            offset += size
        }
    }

    /** Compares the word of [length] letters at [at] of the dictionary with [wanted]. */
    private fun compareAt(
        at: Int,
        length: Int,
        wanted: IntArray,
    ): Int {
        for (i in 0 until minOf(length, wanted.size)) {
            val order = dictionary[at + i].toInt() - wanted[i]
            if (order != 0) return order
        }
        return length - wanted.size
    }

    companion object {
        /** The version of the file and of the words in it. An index of another one is built again. */
        const val FORMAT = 3

        /** The words that share one start in the dictionary: a look-up reads half of them. */
        internal const val BLOCK = 32
        internal const val MAGIC = 0x49545741
        internal const val HEADER = 28
        private const val BLOCK_ENTRY = 8

        // A passage: its key (4 bytes), its number in the entry (2), its words (2) and a mark of its text (2).
        private const val PASSAGE_ENTRY = 10
        private const val NUMBER_AT = 4
        private const val WORDS_AT = 6
        private const val TEXT_AT = 8

        /** The bits of a text's hash that are kept: enough to tell neighbours apart that score the same. */
        internal const val TEXT_MARK = 0xFFFF

        // Every letter of a word is in U+0621..U+0671, so one byte holds it and keeps the order.
        private const val LETTERS = 0x600

        internal fun byteOf(char: Char): Int = if (char == EXACT[0]) 1 else char.code - LETTERS

        private fun charOf(byte: Int): Char = (byte + LETTERS).toChar()
    }
}
