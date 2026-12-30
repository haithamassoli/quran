package com.haithamassoli.aywabayan.data.network

import com.haithamassoli.aywabayan.data.blockingDispatcher
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig

/** Every client of the app: one made without this runs its calls on `Dispatchers.IO` ([blockingDispatcher]). */
internal fun httpClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient {
        engine { dispatcher = blockingDispatcher }
        configure()
    }

/** Install retries before the timeout plugin so a timed-out download can be retried. */
internal fun downloadClient(timeoutMillis: Long): HttpClient =
    httpClient {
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
    httpClient {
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
