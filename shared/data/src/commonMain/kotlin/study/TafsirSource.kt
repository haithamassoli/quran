package com.haithamassoli.aywabayan.data.study

/** Supplies a standalone database, either from a bundled file or from a download. */
internal interface TafsirSource {
    /** Whether this source can provide the database of [slug]. */
    suspend fun has(slug: String): Boolean

    /**
     * Writes the database of [slug] to [targetPath], replacing what is there, reporting [onProgress] in
     * `0f..1f`. Cancellable between chunks.
     *
     * @throws TafsirOperationException with [TafsirOperationException.Reason.SourceUnavailable] when the source
     *   has no such book, Network on a failed request or InvalidFile on an invalid response.
     * @throws TafsirFileException when reading or writing fails.
     */
    suspend fun copyTo(
        slug: String,
        targetPath: String,
        onProgress: (Float) -> Unit,
    )
}

/** A folder of `<slug>.db` files, e.g. inside the iOS app bundle; [directory] returns `null` when there is none. */
internal class DirectoryTafsirSource(
    private val files: TafsirFiles,
    private val directory: suspend () -> String?,
) : TafsirSource {
    override suspend fun has(slug: String): Boolean = pathOf(slug)?.let(files::exists) == true

    override suspend fun copyTo(
        slug: String,
        targetPath: String,
        onProgress: (Float) -> Unit,
    ) {
        val path = pathOf(slug)?.takeIf(files::exists) ?: throw sourceUnavailable(slug)
        files.copy(path, targetPath, onProgress)
    }

    private suspend fun pathOf(slug: String): String? = directory()?.let { "$it/$slug.db" }
}

internal fun sourceUnavailable(slug: String) =
    TafsirOperationException(TafsirOperationException.Reason.SourceUnavailable, "No source has the tafsir $slug")

/** The name of the folder that holds bundled `<slug>.db` files, in the APK assets and in the iOS app bundle. */
internal const val BUNDLED_TAFSIRS_DIRECTORY = "downloadable-tafsirs"
