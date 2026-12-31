package com.haithamassoli.aywabayan.data.network

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okio.IOException
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** No whole answer came, and asking again may bring one, but not before [wait] when the server said so. */
internal class UnansweredException(
    message: String,
    cause: Throwable? = null,
    val wait: Duration = Duration.ZERO,
    /** The server is there, but in trouble or asked too much. */
    val isRefusal: Boolean = false,
) : IOException(message, cause)

/**
 * Downloads made of many small files from one host, [atOnce] on their way at a time: one after another, much of the
 * time goes into waiting for the next answer. What the reader opens meanwhile goes first ([ahead]).
 */
internal class SideBySide(
    atOnce: Int = AT_ONCE,
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    /** One for all the downloads of the host. */
    private val places = Semaphore(atOnce)

    /** How many files the reader waits for. */
    private val awaited = MutableStateFlow(0)

    /** Fetches what the reader waits for. The downloads ask for nothing more until it is here. */
    suspend fun <T> ahead(fetch: suspend () -> T): T {
        awaited.update { it + 1 }
        try {
            return fetch()
        } finally {
            awaited.update { it - 1 }
        }
    }

    /**
     * Brings each of [items], from the device where [find] has it and else with [fetch], and gives them to [keep], one
     * at a time and as they arrive. The first that cannot be had or kept ends the download. [fetch] throws
     * [UnansweredException] when asking again may help.
     */
    suspend fun <T, R : Any> download(
        items: List<T>,
        find: suspend (T) -> R?,
        fetch: suspend (T) -> R,
        keep: suspend (T, R) -> Unit,
    ) = coroutineScope {
        val questions = Questions(clock)
        val keeping = Mutex()
        for (item in items) {
            ensureActive()
            // Undispatched, so they queue for the places in their order.
            launch(start = CoroutineStart.UNDISPATCHED) {
                // The place is held until the file is kept: no more than that many are ever in memory.
                places.withPermit {
                    val file =
                        find(item) ?: questions.ask {
                            awaited.first { it == 0 }
                            fetch(item)
                        }
                    keeping.withLock {
                        // A free lock is given to a stopped download as well.
                        currentCoroutineContext().ensureActive()
                        keep(item, file)
                    }
                }
            }
        }
    }
}

/**
 * The requests of one download: side by side until one gets no answer, then one at a time and with longer and longer
 * pauses until the connection is back. A server that refuses is asked for one at a time from then on, and so is one
 * that fails again and again: the download is then as slow as one file after another, and no slower.
 */
private class Questions(
    private val clock: TimeSource,
) {
    private val turn = Mutex()

    @Volatile
    private var isSideBySide = true

    @Volatile
    private var hasAnswer = false

    /** How often a request in turn was answered: what failed before that is over. */
    @Volatile
    private var recoveries = 0

    /** How often it may go back to side by side. */
    private var chances = CHANCES

    suspend fun <R> ask(fetch: suspend () -> R): R {
        val before = recoveries
        var failure: UnansweredException? = null
        if (isSideBySide) {
            try {
                return fetch().also { hasAnswer = true }
            } catch (e: UnansweredException) {
                failure = e
                // One that broke off with others, and says so only after they went on, slows nobody down again.
                if (recoveries == before) isSideBySide = false
            }
        }
        return turn.withLock {
            if (failure?.isRefusal == true) stayInTurn()
            // Nor does it wait for a connection that is back already, but always as long as the server said.
            askInTurn(failure.takeIf { recoveries == before || it?.isRefusal == true }, fetch)
        }
    }

    private suspend fun <R> askInTurn(
        first: UnansweredException?,
        fetch: suspend () -> R,
    ): R {
        val since = clock.markNow()
        var failure = first
        var pause = FIRST_PAUSE
        while (true) {
            if (failure != null) {
                // Without a single file there is nothing to go on from, and the reader is told soon.
                val patience = if (hasAnswer) PATIENCE else FIRST_PATIENCE
                if (since.elapsedNow() >= patience || failure.wait > LONGEST_WAIT) throw failure
                delay(maxOf(pause, failure.wait))
                pause = minOf(pause * 2, LONGEST_PAUSE)
            }
            try {
                return fetch().also { answered() }
            } catch (e: UnansweredException) {
                if (e.isRefusal) stayInTurn()
                failure = e
            }
        }
    }

    private fun answered() {
        hasAnswer = true
        recoveries++
        if (!isSideBySide && chances > 0) {
            chances--
            isSideBySide = true
        }
    }

    private fun stayInTurn() {
        chances = 0
        isSideBySide = false
    }
}

// Three gain little more, but on a slow line a page the reader opens would share it with the two others still coming.
// These are other people's servers, too.
private const val AT_ONCE = 2

private const val CHANCES = 3

// As long as a tunnel. A pause stays short enough to notice soon that the connection is back.
private val PATIENCE = 40.seconds
private val FIRST_PATIENCE = 5.seconds
private val FIRST_PAUSE = 2.seconds
private val LONGEST_PAUSE = 8.seconds

// A server that wants more is left alone.
private val LONGEST_WAIT = 60.seconds
