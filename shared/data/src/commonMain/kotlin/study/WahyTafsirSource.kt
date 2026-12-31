package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteException
import com.haithamassoli.aywabayan.core.SurahInfo
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.data.network.streamingClient
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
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
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Use a local development copy when present. Otherwise import a book surah by surah from Wahy's public reader.
 * The catalog scan is offline, and only an explicit download creates a client or contacts the server.
 *
 * [fetch] throws [Unanswered] when asking again may help.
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
            writeTafsir(book, targetPath) { db ->
                val count = importSurahs(db, book.webId, onProgress)
                // Some books omit whole surahs. Reject a partial response even if it was valid JSON.
                if (count < book.ayahCount) invalidTafsir("Incomplete book: $slug ($count ayahs)")
            }
        } catch (e: SQLiteException) {
            throw TafsirFileException("Could not write $slug", e)
        }
    }

    /**
     * Fills [db] with every surah of [source], in the order they arrive, and returns how many ayahs have a text.
     *
     * [AT_ONCE] surahs are on their way at a time: a request is mostly waiting for an answer, and 114 waits in a row
     * made up most of a download. The first surah, a short one, comes alone, so a reader without a connection makes one
     * request.
     */
    private suspend fun importSurahs(
        db: SQLiteConnection,
        source: Int,
        onProgress: (Float) -> Unit,
    ): Int {
        var count = 0
        var arrived = 0
        val questions = Questions { fetch(source, it) }
        val places = Semaphore(AT_ONCE)
        // One connection, so one surah is written at a time.
        val writing = Mutex()

        suspend fun import(
            surah: SurahInfo,
            attempts: Int,
        ) {
            val response = questions.ask(surah.number, attempts)
            writing.withLock {
                currentCoroutineContext().ensureActive()
                count += db.importSurah(surah, response)
                arrived++
                onProgress(arrived.toFloat() / TOTAL_SURAHS)
            }
        }

        import(Surahs.all.first(), FIRST_ATTEMPTS)
        coroutineScope {
            for (surah in Surahs.all.drop(1)) {
                places.acquire()
                launch {
                    import(surah, ATTEMPTS)
                    // Not before it is written: no more than [AT_ONCE] surahs are ever in memory.
                    places.release()
                }
            }
        }
        return count
    }
}

/**
 * Asks for the surahs of one book: side by side until a request fails, and one at a time from then on, which is all
 * that a server that is asked too much may want. That surah alone is asked for again, after longer and longer pauses.
 */
private class Questions(
    private val fetch: suspend (Int) -> String,
) {
    @Volatile
    private var isSideBySide = true
    private val turn = Mutex()

    // Those that failed together wait together: once one of them has its answer, the others need no pause of their own.
    private var isWellAgain = false

    suspend fun ask(
        surah: Int,
        attempts: Int,
    ): String {
        var failure: Unanswered? = null
        if (isSideBySide) {
            try {
                return fetch(surah)
            } catch (e: Unanswered) {
                isSideBySide = false
                failure = e
            }
        }
        return turn.withLock {
            askPatiently(surah, attempts, failure.takeUnless { isWellAgain }).also { isWellAgain = true }
        }
    }

    private suspend fun askPatiently(
        surah: Int,
        attempts: Int,
        first: Unanswered?,
    ): String {
        var failure = first
        var attempt = if (first == null) 1 else 2
        var pause = FIRST_PAUSE
        while (true) {
            if (failure != null) {
                if (attempt > attempts || failure.wait > LONGEST_WAIT) notFetched(surah)
                delay(maxOf(pause, failure.wait))
                pause *= 2
            }
            try {
                return fetch(surah)
            } catch (e: Unanswered) {
                failure = e
                attempt++
            }
        }
    }
}

/** A request that may go better the next time, and not before [wait] when the server said so. */
internal class Unanswered(
    val wait: Duration = Duration.ZERO,
) : Exception("No answer")

// A large surah on a slow line that others share may take minutes: only a stalled transfer fails. [Questions] asks
// again, since the client does not know that the others have to stop.
private val client by lazy { streamingClient(STALL_MS, retries = 0) }

/**
 * Asks Wahy for [surah].
 *
 * @throws Unanswered without a connection, when it is cut halfway, and when the server is in trouble or asked too much.
 * @throws TafsirOperationException when the server refuses, which asking again does not change.
 */
internal suspend fun fetchSurah(
    source: Int,
    surah: Int,
    http: HttpClient = client,
    host: String = "https://web.wahy.net",
): String {
    val response = http.answer("$host/api/source/$source/$surah")
    val status = response.status
    return when {
        status.isSuccess() -> response.bodyAsText()
        status == HttpStatusCode.TooManyRequests || status.value >= SERVER_ERROR -> throw Unanswered(response.wait())
        else -> notFetched(surah)
    }
}

/** The whole answer: `get` returns once the body is here. */
private suspend fun HttpClient.answer(url: String): HttpResponse =
    try {
        get(url)
    } catch (e: CancellationException) {
        throw e
    } catch (
        // OkHttp and Darwin have different transport exceptions. Do not pass a response body to the logger.
        @Suppress("TooGenericExceptionCaught") _: Exception,
    ) {
        currentCoroutineContext().ensureActive()
        throw Unanswered()
    }

private fun HttpResponse.wait(): Duration = (headers[HttpHeaders.RetryAfter]?.toLongOrNull() ?: 0).seconds

private fun notFetched(surah: Int): Nothing =
    throw TafsirOperationException(TafsirOperationException.Reason.Network, "Could not fetch surah $surah")

// Wahy is someone else's server, and more at once gain little.
private const val AT_ONCE = 3

// 2 + 4 + 8 + 16 seconds: long enough for a tunnel. The first surah has nothing to lose yet.
private const val ATTEMPTS = 5
private const val FIRST_ATTEMPTS = 3
private val FIRST_PAUSE = 2.seconds

// Nobody watches a download stand still for longer; a server that wants more is left alone.
private val LONGEST_WAIT = 60.seconds
private const val STALL_MS = 30_000L
private const val SERVER_ERROR = 500
