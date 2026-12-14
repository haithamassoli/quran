package com.haithamassoli.aywabayan.data.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout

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
