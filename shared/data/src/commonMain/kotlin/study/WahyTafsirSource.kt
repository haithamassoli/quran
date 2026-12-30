package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteException
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.data.network.streamingClient
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

/**
 * Use a local development copy when present. Otherwise import a book surah by surah from Wahy's public reader.
 * The catalog scan is offline, and only an explicit download creates a client or contacts the server.
 *
 * [AT_ONCE] surahs are on their way at a time: a request is mostly waiting for an answer, and 114 waits in a row
 * made up most of a download. [fetch] returns `null` when the connection or the server failed, which costs the
 * surahs that have arrived nothing: that surah alone is asked for again.
 */
internal class WahyTafsirSource(
    private val bundled: TafsirSource,
    private val fetch: suspend (Int, Int) -> String? = ::fetchSurah,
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
            writeTafsir(book, targetPath) { db ->
                val count = importSurahs(db, book.webId, onProgress)
                // Some books omit whole surahs. Reject a partial response even if it was valid JSON.
                if (count < book.ayahCount) invalidTafsir("Incomplete book: $slug ($count ayahs)")
            }
        } catch (e: SQLiteException) {
            throw TafsirFileException("Could not write $slug", e)
        }
    }

    /** Fills [db] with every surah of [source], in the order they arrive, and returns how many ayahs have a text. */
    private suspend fun importSurahs(
        db: SQLiteConnection,
        source: Int,
        onProgress: (Float) -> Unit,
    ): Int {
        var count = 0
        var arrived = 0
        val places = Semaphore(AT_ONCE)
        // One connection, so one surah is written at a time.
        val writing = Mutex()
        coroutineScope {
            for (surah in Surahs.all) {
                places.acquire()
                launch {
                    val response = fetchPatiently(source, surah.number) { writing.withLock { arrived > 0 } }
                    writing.withLock {
                        ensureActive()
                        count += db.importSurah(surah, response)
                        arrived++
                        onProgress(arrived.toFloat() / TOTAL_SURAHS)
                    }
                    // Not before it is written: no more than [AT_ONCE] surahs are ever in memory.
                    places.release()
                }
            }
        }
        return count
    }

    /**
     * Asks again after longer and longer pauses, long enough for a tunnel and for a server that is asked too much:
     * the pause keeps its place, so fewer surahs are asked for meanwhile. While nothing [hasBegun] to arrive there
     * is nothing to lose, and a reader without a connection hears of it sooner.
     */
    private suspend fun fetchPatiently(
        source: Int,
        surah: Int,
        hasBegun: suspend () -> Boolean,
    ): String {
        var pause = FIRST_PAUSE
        var attempt = 1
        while (true) {
            fetch(source, surah)?.let { return it }
            if (attempt >= if (hasBegun()) ATTEMPTS else FIRST_ATTEMPTS) notFetched(source, surah)
            delay(pause)
            pause *= 2
            attempt++
        }
    }
}

// A large surah on a slow line that others share may take minutes: only a stalled transfer fails. [fetchPatiently]
// does the retries, since the client's own do not cover a connection cut in the middle of an answer.
private val client by lazy { streamingClient(STALL_MS, retries = 0) }

/**
 * Asks Wahy for [surah]. `null` when the next attempt may go better: no connection, one cut halfway, a server in
 * trouble or one that is asked too much.
 *
 * @throws TafsirOperationException when the server refuses, which asking again does not change.
 */
internal suspend fun fetchSurah(
    source: Int,
    surah: Int,
    http: HttpClient = client,
    host: String = "https://web.wahy.net",
): String? =
    try {
        val response = http.get("$host/api/source/$source/$surah")
        val status = response.status
        when {
            status.isSuccess() -> response.bodyAsText()
            status == HttpStatusCode.TooManyRequests || status.value >= SERVER_ERROR -> null
            else -> notFetched(source, surah)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: TafsirOperationException) {
        throw e
    } catch (
        // OkHttp and Darwin have different transport exceptions. Do not pass a response body to the logger.
        @Suppress("TooGenericExceptionCaught") _: Exception,
    ) {
        currentCoroutineContext().ensureActive()
        null
    }

private fun notFetched(
    source: Int,
    surah: Int,
): Nothing =
    throw TafsirOperationException(
        TafsirOperationException.Reason.Network,
        "Could not fetch source $source, surah $surah",
    )

// Wahy speaks HTTP/2, so these share one connection. It is someone else's server: do not ask it for more at once.
private const val AT_ONCE = 4

// 2 + 4 + 8 + 16 seconds.
private const val ATTEMPTS = 5
private const val FIRST_ATTEMPTS = 3
private val FIRST_PAUSE = 2.seconds
private const val STALL_MS = 30_000L
private const val SERVER_ERROR = 500
