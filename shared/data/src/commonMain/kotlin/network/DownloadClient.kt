package com.haithamassoli.aywabayan.data.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig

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
 * or no byte comes for [stallMillis].
 */
internal fun streamingClient(stallMillis: Long): HttpClient =
    HttpClient {
        install(HttpRequestRetry) {
            retryOnServerErrors(maxRetries = 2)
            retryOnException(maxRetries = 2, retryOnTimeout = true)
            exponentialDelay()
        }
        install(HttpTimeout) {
            requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            connectTimeoutMillis = stallMillis
            socketTimeoutMillis = stallMillis
        }
    }
