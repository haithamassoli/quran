package com.haithamassoli.aywabayan.data.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

/** Install retries before the timeout plugin so a timed-out download can be retried. */
internal fun downloadClient(timeoutMillis: Long): HttpClient =
    HttpClient {
        install(HttpRequestRetry) {
            retryOnServerErrors(maxRetries = 2)
            retryOnException(maxRetries = 2, retryOnTimeout = true)
            exponentialDelay()
        }
        install(HttpTimeout) { requestTimeoutMillis = timeoutMillis }
    }

/**
 * For a body read as it arrives, however long it takes: the transfer fails only when the connection cannot be made
 * or no byte comes for [stallMillis]. A caller that goes on with a cut transfer itself sets [retries] to 0.
 */
internal fun streamingClient(
    stallMillis: Long,
    retries: Int = 2,
): HttpClient =
    HttpClient {
        install(HttpRequestRetry) {
            retryOnServerErrors(retries)
            retryOnException(retries, retryOnTimeout = true)
            exponentialDelay()
        }
        install(HttpTimeout) {
            requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            connectTimeoutMillis = stallMillis
            socketTimeoutMillis = stallMillis
        }
    }

/**
 * The answer of the server with its whole body.
 *
 * @throws UnansweredException without a connection, when it is cut halfway, and when the server is in trouble or asked
 * too much. Any other refusal is an answer: asking again does not change it.
 */
internal suspend fun HttpClient.answer(url: String): HttpResponse {
    val response =
        try {
            get(url)
        } catch (e: CancellationException) {
            throw e
        } catch (
            // OkHttp and Darwin have different transport exceptions.
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            currentCoroutineContext().ensureActive()
            throw UnansweredException("No whole answer", e)
        }
    response.failWhenRefused()
    return response
}

private fun HttpResponse.failWhenRefused() {
    if (status != HttpStatusCode.TooManyRequests && status.value < SERVER_ERROR) return
    val wait = headers[HttpHeaders.RetryAfter]?.toLongOrNull() ?: 0
    throw UnansweredException("Refused: ${status.value}", wait = wait.seconds, isRefusal = true)
}

private const val SERVER_ERROR = 500
