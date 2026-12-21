package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirTexts
import com.haithamassoli.aywabayan.data.study.TafsirIssue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [DownloadedTafsirRepository] over the real catalog. Every book starts as
 * [TafsirDownloadState.NotDownloaded]; tests move books between states with [setState], give installed books
 * text with [setText], and make operations fail with [downloadFailure], [deleteFailure], [readFailure] and
 * [unreadable].
 *
 * [onDevice] is derived from the states the way the real repository's is: it emits only when the
 * [TafsirDownloadState.Downloaded] or [TafsirDownloadState.Damaged] books change, so a progress update does not
 * reach it.
 */
internal class FakeDownloadedTafsirRepository : DownloadedTafsirRepository {
    private val states =
        MutableStateFlow<List<Pair<DownloadableTafsir, TafsirDownloadState>>>(
            DownloadableTafsirs.all.map { it to TafsirDownloadState.NotDownloaded },
        )
    private val texts = mutableMapOf<String, Map<AyahKey, String>>()
    private val files = mutableSetOf<String>()

    /** Thrown by [download] instead of installing the book. */
    var downloadFailure: Exception? = null

    /** Thrown by [delete] instead of removing the book, which then stays installed. */
    var deleteFailure: Exception? = null

    /** Thrown by [downloadedTafsirs], as when the whole query fails. */
    var readFailure: Exception? = null

    /**
     * Installed books whose file cannot be read for now: [downloadedTafsirs] reports them as issues that are not
     * damage, like the real one, until they are removed from this set.
     */
    val unreadable = mutableSetOf<String>()

    /** How many times [downloadedTafsirs] was called, to tell whether a screen reloaded. */
    var downloadedTafsirsCalls = 0
        private set

    override val tafsirs: StateFlow<List<Pair<DownloadableTafsir, TafsirDownloadState>>> = states.asStateFlow()

    override val onDevice: Flow<Map<String, TafsirDownloadState>> =
        states
            .map { list -> list.filter { it.second.isOnDevice }.associate { it.first.slug to it.second } }
            .distinctUntilChanged()

    fun stateOf(slug: String): TafsirDownloadState = states.value.first { it.first.slug == slug }.second

    fun setState(
        slug: String,
        state: TafsirDownloadState,
    ) {
        require(DownloadableTafsirs.all.any { it.slug == slug }) { "$slug is not in the catalog" }
        // A file stays through a new download of the book, as the real one keeps it until the new copy replaces it.
        if (state.isOnDevice) files += slug
        if (state == TafsirDownloadState.NotDownloaded) files -= slug
        states.update { list -> list.map { if (it.first.slug == slug) it.first to state else it } }
    }

    /** Gives [slug] [text] for [ayah]; it is returned only while the book is installed. */
    fun setText(
        slug: String,
        ayah: AyahKey,
        text: String,
    ) {
        texts[slug] = texts[slug].orEmpty() + (ayah to text)
    }

    override suspend fun download(slug: String) {
        downloadFailure?.let { throw it }
        setState(slug, TafsirDownloadState.Downloaded)
    }

    override suspend fun delete(slug: String) {
        deleteFailure?.let { throw it }
        if (stateOf(slug).isOnDevice) setState(slug, TafsirDownloadState.NotDownloaded)
    }

    /** A book with a file weighs what the catalog says. */
    override suspend fun bytes(slug: String): Long =
        if (slug in files) DownloadableTafsirs.all.first { it.slug == slug }.sizeBytes else 0L

    override suspend fun downloadedTafsirs(
        key: AyahKey,
        slugs: Set<String>?,
    ): DownloadedTafsirTexts {
        downloadedTafsirsCalls++
        readFailure?.let { throw it }
        val entries = mutableListOf<TafsirEntry>()
        val issues = mutableListOf<TafsirIssue>()
        states.value.filter { slugs == null || it.first.slug in slugs }.forEach { (tafsir, state) ->
            val book = testBook(tafsir.slug)
            when {
                state == TafsirDownloadState.Damaged -> issues += TafsirIssue(book, damaged = true, detail = "test")
                state != TafsirDownloadState.Downloaded -> Unit
                tafsir.slug in unreadable -> issues += TafsirIssue(book, damaged = false, detail = "test")
                else -> texts[tafsir.slug]?.get(key)?.let { entries += TafsirEntry(book, it) }
            }
        }
        return DownloadedTafsirTexts(entries, issues)
    }
}

private val TafsirDownloadState.isOnDevice: Boolean
    get() = this == TafsirDownloadState.Downloaded || this == TafsirDownloadState.Damaged

/** The [TafsirBook] the real repository builds for a downloaded tafsir: a negative id from its catalog index. */
internal fun testBook(slug: String): TafsirBook {
    val index = DownloadableTafsirs.all.indexOfFirst { it.slug == slug }
    require(index >= 0) { "$slug is not in the catalog" }
    val tafsir = DownloadableTafsirs.all[index]
    return TafsirBook(
        id = -(index + 1),
        slug = slug,
        nameArabic = tafsir.nameArabic,
        authorArabic = tafsir.authorArabic,
    )
}
