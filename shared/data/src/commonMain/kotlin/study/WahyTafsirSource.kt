package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.cancellation.CancellationException

/**
 * Use a local development copy when present. Otherwise import one surah at a time from Wahy's public reader.
 * The catalog scan is offline, and only an explicit download creates a client or contacts the server.
 */
internal class WahyTafsirSource(
    private val bundled: TafsirSource,
    private val fetch: suspend (Int, Int) -> String = ::fetchSurah,
) : TafsirSource {
    override suspend fun has(slug: String): Boolean = DownloadableTafsirs.find(slug) != null

    override suspend fun copyTo(
        slug: String,
        targetPath: String,
        onProgress: (Float) -> Unit,
    ) {
        val book = DownloadableTafsirs.find(slug) ?: throw sourceUnavailable(slug)
        if (bundled.has(slug)) return bundled.copyTo(slug, targetPath, onProgress)

        try {
            BundledSQLiteDriver().open(targetPath).use { db ->
                // Only the repository's disposable .tmp file is open. Keep a crash from leaving sidecars
                // beside it, where they could be picked up by a later download of the same slug.
                db.execSQL("PRAGMA journal_mode = MEMORY")
                db.execSQL("BEGIN")
                db.createTafsir(book)
                var count = 0
                for (surah in Surahs.all) {
                    currentCoroutineContext().ensureActive()
                    val response = fetch(book.wahyId, surah.number)
                    count += db.importSurah(surah, response)
                    onProgress(surah.number.toFloat() / TOTAL_SURAHS)
                }
                // Some books omit whole surahs. Reject a partial response even if it was valid JSON.
                if (count < book.ayahCount) invalidTafsir("Incomplete book: $slug ($count ayahs)")
                db.execSQL("COMMIT")
            }
        } catch (e: SQLiteException) {
            throw TafsirFileException("Could not write $slug", e)
        }
    }
}

private val client by lazy {
    HttpClient {
        install(HttpRequestRetry) {
            retryOnServerErrors(maxRetries = 2)
            retryOnException(maxRetries = 2, retryOnTimeout = true)
            exponentialDelay()
        }
        install(HttpTimeout) { requestTimeoutMillis = REQUEST_TIMEOUT_MS }
    }
}

private suspend fun fetchSurah(
    source: Int,
    surah: Int,
): String {
    try {
        val response = client.get("https://web.wahy.net/api/source/$source/$surah")
        if (response.status.isSuccess()) return response.bodyAsText()
    } catch (e: CancellationException) {
        throw e
    } catch (
        // OkHttp and Darwin have different transport exceptions. Do not pass a response body to the logger.
        @Suppress("TooGenericExceptionCaught") _: Exception,
    ) {
        currentCoroutineContext().ensureActive()
    }
    throw TafsirOperationException(
        TafsirOperationException.Reason.Network,
        "Could not fetch source $source, surah $surah",
    )
}

private const val REQUEST_TIMEOUT_MS = 60_000L
