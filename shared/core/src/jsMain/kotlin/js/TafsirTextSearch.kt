@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.tafsirsearch.QuranTopics
import com.haithamassoli.aywabayan.core.tafsirsearch.SearchDictionary
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirIndex
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirIndexWriter
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirQuery
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirSnippet
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirSourceIndex
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirTextSearch
import com.haithamassoli.aywabayan.core.tafsirsearch.suggestedQuery
import com.haithamassoli.aywabayan.core.tafsirsearch.tafsirSnippet

// The search in the text of the tafsirs, for the server (the six books of the pack) and the browser (the books the
// reader downloaded). Bytes are Int8Arrays.

/** The version of the index files: an index built by another one is refused, and has to be built again. */
@JsExport
fun tafsirIndexFormat(): Int = TafsirIndex.FORMAT

/** Builds the index of one book. Add its entries in the order of the mushaf, then [build]. */
@JsExport
@JsName("TafsirIndexWriter")
class JsTafsirIndexWriter {
    private val writer = TafsirIndexWriter()

    /** Adds the text of the entry of an ayah, markup included. An ayah that does not exist is ignored. */
    fun add(
        surah: Int,
        ayah: Int,
        raw: String,
    ) {
        AyahKey.of(surah, ayah)?.let { writer.add(it, raw) }
    }

    /** The bytes of the index. The writer cannot be used after it. */
    fun build(): ByteArray = writer.build()
}

/** A subject of the Quran with its ayahs, as flat `[surah, ayah, …]` pairs. */
@JsExport
@JsName("QuranTopic")
class JsQuranTopic internal constructor(
    val id: Int,
    val name: String,
    /** The subject it is part of, or `null`. */
    val parent: String?,
    val ayahs: Array<Int>,
)

/** The best passage a book has on an ayah: [passage] is its number, for `TafsirResults.snippet`. */
@JsExport
@JsName("TafsirPassageHit")
class JsTafsirPassageHit internal constructor(
    val source: String,
    val passage: Int,
)

/** An ayah found, with the best passage of each book, best first; no passage when only its subjects matched. */
@JsExport
@JsName("TafsirHit")
class JsTafsirHit internal constructor(
    val surah: Int,
    val ayah: Int,
    val score: Double,
    val passages: Array<JsTafsirPassageHit>,
)

/** The words of the tafsirs that were searched with a word of the query. */
@JsExport
@JsName("QueryExpansion")
class JsQueryExpansion internal constructor(
    val said: Array<String>,
)

/** What a result shows of a passage. [highlights] are `[start, end, …]` in [text], each end exclusive. */
@JsExport
@JsName("TafsirSnippet")
class JsTafsirSnippet internal constructor(
    internal val common: TafsirSnippet,
) {
    val text: String = common.text
    val highlights: Array<Int> = common.highlights.flatMap { listOf(it.first, it.last + 1) }.toTypedArray()

    /** Whether the passage goes on before the text, and after it. */
    val cutStart: Boolean = common.cutStart
    val cutEnd: Boolean = common.cutEnd

    /** The `tafsirSegmentKey` of the segment that matched, to find the place in the entry; `null` without a match. */
    val segment: String? = common.segment
}

@JsExport
@JsName("TafsirResults")
class JsTafsirResults internal constructor(
    private val query: TafsirQuery,
    val topics: Array<JsQuranTopic>,
    val hits: Array<JsTafsirHit>,
) {
    val expansions: Array<JsQueryExpansion> =
        query.expansions.map { JsQueryExpansion(it.said.toTypedArray()) }.toTypedArray()

    /** The snippet of passage number [passage] of the entry [raw]; `null` when the entry has no such passage. */
    fun snippet(
        raw: String,
        passage: Int,
    ): JsTafsirSnippet? = tafsirSnippet(raw, passage, query)?.let(::JsTafsirSnippet)

    /** [text] with its misspelt words as the [snippets] write them, for «هل تقصد؟»; `null` when none was. */
    fun suggestion(
        text: String,
        snippets: Array<JsTafsirSnippet>,
    ): String? = suggestedQuery(text, query, snippets.map { it.common })
}

/**
 * The search in the text of the tafsirs, over the text of `dictionary.txt` and of `topics.tsv` (empty for a search
 * without the subjects of the Quran). [topicsIndex] is an earlier [topicsIndexBytes], built anew when `null`, and
 * [topicNames] an earlier [topicNamesBytes], built by the first search when it is `null`, damaged or of other subjects.
 */
@JsExport
@JsName("TafsirTextSearch")
class JsTafsirTextSearch(
    dictionary: String,
    topics: String,
    topicsIndex: ByteArray?,
    topicNames: ByteArray? = null,
) {
    /** The index of the subjects, to keep: building it takes longer than reading it. */
    val topicsIndexBytes: ByteArray

    private val quranTopics = QuranTopics(topics, topicNames)

    /** The index of the subjects' names, to keep too. */
    val topicNamesBytes: ByteArray get() = quranTopics.namesIndex()

    private val search: TafsirTextSearch
    private val sources = mutableMapOf<String, TafsirSourceIndex>()

    init {
        topicsIndexBytes = topicsIndex ?: quranTopics.index()
        search = TafsirTextSearch(SearchDictionary(dictionary), quranTopics, TafsirIndex(topicsIndexBytes))
    }

    /** Adds the index of book [id]. Throws when the bytes are not an index of this [tafsirIndexFormat]. */
    fun addSource(
        id: String,
        index: ByteArray,
    ) {
        sources[id] = TafsirSourceIndex(id, TafsirIndex(index))
    }

    fun removeSource(id: String) {
        sources.remove(id)
    }

    /**
     * Searches the books [ids], those of them that were added, for [text].
     *
     * @param surah only this surah, or 0 for the whole Quran.
     * @param widened whether the words of the dictionary are searched too.
     */
    fun search(
        text: String,
        ids: Array<String>,
        surah: Int,
        widened: Boolean,
    ): JsTafsirResults {
        val results = search.search(text, ids.mapNotNull { sources[it] }, surah.takeIf { it != 0 }, widened)
        return JsTafsirResults(
            query = results.query,
            topics =
                results.topics
                    .map { topic ->
                        val ayahs = topic.ayahs.flatMap { listOf(it.surah, it.ayah) }.toTypedArray()
                        JsQuranTopic(topic.id, topic.name, topic.parent, ayahs)
                    }.toTypedArray(),
            hits =
                results.hits
                    .map { hit ->
                        val passages = hit.passages.map { JsTafsirPassageHit(it.source, it.passage) }.toTypedArray()
                        JsTafsirHit(hit.ayah.surah, hit.ayah.ayah, hit.score, passages)
                    }.toTypedArray(),
        )
    }
}
