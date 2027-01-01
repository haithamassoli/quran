package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs

/** A subject of the Quran, under its [parent] («الطلاق» under «الأسرة»), with the ayahs that speak of it. */
class QuranTopic(
    val id: Int,
    val name: String,
    val parent: String?,
    val ayahs: List<AyahKey>,
)

/**
 * The topical index of the Quran by الموسوعة القرآنية (quranpedia.net), from the text of `topics.tsv`:
 * `id⇥parent id⇥name⇥1:2,3:4-6` a line (tools/quran-data/topics.py writes it).
 *
 * It serves the search twice. A topic is an answer of its own ([search]), and the names of an ayah's topics are one
 * more «book» about it ([index]): they say in the words of today what an old text says in its own.
 *
 * A line is read when it is asked for: a server starts for a single question, which shows twenty topics of six thousand.
 *
 * @param keptNames an earlier [namesIndex]. Without one, or with one that is damaged or of another [tsv], the first
 *   search builds it.
 */
class QuranTopics(
    tsv: String,
    keptNames: ByteArray? = null,
) {
    /** The fields of each line. */
    private val rows: List<List<String>> =
        tsv
            .lineSequence()
            .filter { it.isNotBlank() && it[0] != '#' }
            .map { it.split('\t') }
            .toList()
    private val version = tsv.hashCode()
    private val byId = rows.associateBy { it[ID] }

    private val names: TafsirIndex by lazy { keptNames?.let(::namesIn) ?: TafsirIndex(buildNames()) }

    private fun buildNames(): ByteArray {
        val writer = TafsirIndexWriter()
        rows.forEachIndexed { index, row ->
            if (ayahsOf(row).any()) writer.addPassage(index, 0, row[NAME])
        }
        return writer.build()
    }

    /** The index of the names, to keep: it takes a server longer to build than all the rest of its first answer. */
    fun namesIndex(): ByteArray {
        val index = buildNames()
        val seal = ByteSink(SEAL)
        seal.int(version)
        seal.int(index.contentHashCode())
        return seal.toByteArray() + index
    }

    /** The index in the bytes of a [namesIndex]; `null` unless they are whole and of these very topics. */
    internal fun namesIn(kept: ByteArray): TafsirIndex? {
        if (kept.size < SEAL) return null
        val index = kept.copyOfRange(SEAL, kept.size)
        val whole = kept.intAt(0) == version && kept.intAt(Int.SIZE_BYTES) == index.contentHashCode()
        return try {
            if (whole) TafsirIndex(index) else null
        } catch (_: TafsirIndexException) {
            // Of an earlier TafsirIndex.FORMAT.
            null
        }
    }

    /** The names of every ayah's topics, indexed as a book: built once and kept, like the books' indexes. */
    fun index(): ByteArray {
        val namesOf = HashMap<AyahKey, StringBuilder>()
        for (row in rows) {
            val path = pathOf(row)
            for (key in ayahsOf(row)) namesOf.getOrPut(key) { StringBuilder() }.append(path).append(" . ")
        }
        val writer = TafsirIndexWriter()
        for (key in namesOf.keys.sorted()) writer.addPassage(key.indexKey, 0, namesOf.getValue(key).toString())
        return writer.build()
    }

    /** The topics whose name has every word of [query], or a word the dictionary gives for it; best first. */
    internal fun search(
        query: TafsirQuery,
        limit: Int,
    ): List<QuranTopic> =
        rankPassages(query, listOf(names))
            .single()
            .filter { it.concepts == query.concepts.size }
            .sortedByDescending { it.score }
            .take(limit)
            .map { topicOf(rows[it.key]) }

    private fun topicOf(row: List<String>) =
        QuranTopic(row[ID].toInt(), row[NAME], byId[row[PARENT]]?.get(NAME), ayahsOf(row).toList())

    /** The name of the topic in [row] after those it is part of. */
    private fun pathOf(row: List<String>): String =
        generateSequence(row) { byId[it[PARENT]] }
            .take(MAX_DEPTH)
            .map { it[NAME] }
            .toList()
            .asReversed()
            .joinToString(" ")

    private companion object {
        const val MAX_DEPTH = 5

        // The fields of a line.
        const val ID = 0
        const val PARENT = 1
        const val NAME = 2
        const val AYAHS = 3

        /** The length of what stands before a kept index: a hash of its topics and one of its bytes. */
        const val SEAL = 2 * Int.SIZE_BYTES

        fun ayahsOf(row: List<String>): Sequence<AyahKey> =
            row[AYAHS].splitToSequence(',').filter { it.isNotBlank() }.flatMap { range ->
                val (surah, ayahs) = range.trim().split(':')
                val bounds = ayahs.split('-').map { it.toInt() }
                val last = minOf(bounds.last(), Surahs.ayahCount(surah.toInt()) ?: 0)
                (bounds.first()..last).asSequence().mapNotNull { AyahKey.of(surah.toInt(), it) }
            }
    }
}
