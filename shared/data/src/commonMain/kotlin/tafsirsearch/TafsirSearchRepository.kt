package com.haithamassoli.aywabayan.data.tafsirsearch

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirResults
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirSnippet
import kotlinx.coroutines.flow.StateFlow

/**
 * The search in the text of the tafsirs on the device: the bundled books and the downloaded ones
 * ([com.haithamassoli.aywabayan.core.tafsirsearch.TafsirTextSearch]).
 *
 * A book is searched through its index, which the device builds from the book's text: nothing is downloaded for it, and
 * a book installed by an older version of the app gets one too.
 */
interface TafsirSearchRepository {
    /** The books on the device in the order they are shown, and how far the index of each one is. */
    val books: StateFlow<List<SearchableTafsir>>

    /**
     * Starts indexing what is not indexed yet, and keeps up with the books installed and deleted from then on. Called
     * when the search is opened: a reader who never searches pays nothing for it.
     */
    fun prepare()

    /**
     * Searches the books that are ready, for [text]. More may become ready later ([books]).
     *
     * @param within the slugs of the books to search, or `null` for all.
     * @param surah only this surah, when given.
     * @param widened whether to search the words of the dictionary too.
     */
    suspend fun search(
        text: String,
        within: Set<String>? = null,
        surah: Int? = null,
        widened: Boolean = true,
    ): TafsirResults

    /**
     * Results [range] of [results], each with the sentence that matched. Fewer when a book was deleted meanwhile.
     *
     * @param within as in [search]: an ayah only its topics lead to is shown with the start of its text in the first of
     *   these books.
     */
    suspend fun matches(
        results: TafsirResults,
        range: IntRange,
        within: Set<String>? = null,
    ): List<TafsirMatch>
}

/** A book on the device and the state of its index. */
data class SearchableTafsir(
    val book: TafsirBook,
    val index: IndexState,
)

sealed interface IndexState {
    /** Waiting for its turn, or being built: [progress] in `0f..1f`. */
    data class Preparing(
        val progress: Float,
    ) : IndexState

    data object Ready : IndexState

    /** The index could not be built, a full disk most likely; tried again the next time the app starts. */
    data class Failed(
        val detail: String,
    ) : IndexState
}

/** A place in the tafsirs: what [book] says of [ayah], and how many [others] speak of it there too. */
data class TafsirMatch(
    val ayah: AyahKey,
    val book: TafsirBook,
    val snippet: TafsirSnippet,
    val others: Int,
)

/** The texts the search ships with, which the app keeps among its resources. */
interface TafsirSearchTexts {
    /** [com.haithamassoli.aywabayan.core.tafsirsearch.SearchDictionary]'s. */
    suspend fun dictionary(): String

    /** [com.haithamassoli.aywabayan.core.tafsirsearch.QuranTopics]'s. */
    suspend fun topics(): String
}
