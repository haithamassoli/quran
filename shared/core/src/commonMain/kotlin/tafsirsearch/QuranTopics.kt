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
 */
class QuranTopics(
    tsv: String,
) {
    private class Row(
        val topic: QuranTopic,
        val path: String,
    )

    private val rows: List<Row>

    init {
        val fields =
            tsv
                .lineSequence()
                .filter { it.isNotBlank() && it[0] != '#' }
                .map { it.split('\t') }
                .toList()
        val byId = fields.associateBy { it[0] }

        fun pathOf(row: List<String>): String =
            generateSequence(row) { byId[it[1]] }
                .take(MAX_DEPTH)
                .map { it[2] }
                .toList()
                .asReversed()
                .joinToString(" ")
        rows =
            fields.map {
                val topic = QuranTopic(it[0].toInt(), it[2], byId[it[1]]?.get(2), ayahsOf(it[3]))
                Row(topic, pathOf(it))
            }
    }

    private val names: TafsirIndex by lazy {
        val writer = TafsirIndexWriter()
        rows.forEachIndexed { index, row ->
            if (row.topic.ayahs.isNotEmpty()) writer.addPassage(index, 0, row.topic.name)
        }
        TafsirIndex(writer.build())
    }

    /** The names of every ayah's topics, indexed as a book: built once and kept, like the books' indexes. */
    fun index(): ByteArray {
        val namesOf = HashMap<AyahKey, StringBuilder>()
        for (row in rows) {
            for (key in row.topic.ayahs) namesOf.getOrPut(key) { StringBuilder() }.append(row.path).append(" . ")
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
            .map { rows[it.key].topic }

    private companion object {
        const val MAX_DEPTH = 5

        fun ayahsOf(ranges: String): List<AyahKey> =
            ranges.split(',').filter { it.isNotBlank() }.flatMap { range ->
                val (surah, ayahs) = range.trim().split(':')
                val bounds = ayahs.split('-').map { it.toInt() }
                val last = minOf(bounds.last(), Surahs.ayahCount(surah.toInt()) ?: 0)
                (bounds.first()..last).mapNotNull { AyahKey.of(surah.toInt(), it) }
            }
    }
}
