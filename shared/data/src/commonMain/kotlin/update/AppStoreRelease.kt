package com.haithamassoli.aywabayan.data.update

import com.haithamassoli.aywabayan.data.network.httpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Instant

/**
 * The version of the app the App Store gives today, read from Apple's public lookup
 * (`itunes.apple.com/lookup`), for the iOS update prompt. Apple has no API that tells an app it is out of date, so
 * this is the usual way: compare the store's version with the one running ([isNewerThan]).
 *
 * The lookup is one small anonymous request; it carries the app's id and a country, nothing about the reader.
 */
data class AppStoreRelease(
    /** The version as the App Store shows it, such as `1.4.0`. */
    val version: String,
    /** The oldest iOS the release runs on: a device below it is offered nothing it could install. */
    val minimumOsVersion: String?,
    /** When this version went out, `null` if Apple did not say. */
    val releasedAt: Instant?,
)

/** Whether [version] is a later version than [installed], comparing each dot-separated number in turn. */
fun AppStoreRelease.isNewerThan(installed: String): Boolean = compareVersions(version, installed) > 0

/** Whether a device on iOS [osVersion] can install this release. A release that names no minimum can. */
fun AppStoreRelease.runsOn(osVersion: String): Boolean =
    minimumOsVersion == null || compareVersions(osVersion, minimumOsVersion) >= 0

/**
 * Compares two versions such as `1.10` and `1.9.2` number by number, a missing number counting as 0, so `1.10` is
 * after `1.9` and `1.4` equals `1.4.0`. A part that is not a number (`1.4-beta`) counts its leading digits only.
 */
internal fun compareVersions(
    a: String,
    b: String,
): Int {
    val left = a.versionParts()
    val right = b.versionParts()
    for (index in 0 until maxOf(left.size, right.size)) {
        val difference = left.getOrElse(index) { 0 }.compareTo(right.getOrElse(index) { 0 })
        if (difference != 0) return difference
    }
    return 0
}

private fun String.versionParts(): List<Int> =
    trim().split('.').map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

/**
 * The release of the app with App Store id [appId] in the store of [country] (two letters, such as `jo`), or `null`
 * when the store does not have it there, gave an answer this cannot read, or could not be reached. The app may not be sold in every country: the
 * caller falls back to another one.
 */
suspend fun appStoreRelease(
    appId: Long,
    country: String,
    fetch: suspend (String) -> String? = ::fetchLookup,
): AppStoreRelease? {
    val body = fetch("https://itunes.apple.com/lookup?id=$appId&country=$country") ?: return null
    return parseLookup(body, appId)
}

/** The release in a lookup answer, only if it is the app asked for: a wrong id must not offer another app. */
internal fun parseLookup(
    body: String,
    appId: Long,
): AppStoreRelease? {
    val result = decodeLookup(body)?.results?.firstOrNull { it.trackId == appId }
    val version = result?.version?.takeIf { it.isNotBlank() } ?: return null
    return AppStoreRelease(
        version = version,
        minimumOsVersion = result.minimumOsVersion?.takeIf { it.isNotBlank() },
        releasedAt = result.currentVersionReleaseDate?.let(::instantOrNull),
    )
}

private fun decodeLookup(body: String): LookupAnswer? =
    try {
        lookupJson.decodeFromString<LookupAnswer>(body)
    } catch (_: SerializationException) {
        // Not JSON, such as an error page from a proxy, or JSON of another shape.
        null
    }

private fun instantOrNull(text: String): Instant? =
    try {
        Instant.parse(text)
    } catch (_: IllegalArgumentException) {
        null
    }

@Serializable
private class LookupAnswer(
    val results: List<LookupResult> = emptyList(),
)

@Serializable
private class LookupResult(
    val trackId: Long? = null,
    val version: String? = null,
    val minimumOsVersion: String? = null,
    val currentVersionReleaseDate: String? = null,
)

private val lookupJson = Json { ignoreUnknownKeys = true }

// No retries: the check runs once at launch, and a failure only means the reader hears about the update later.
private val client by lazy { httpClient { install(HttpTimeout) { requestTimeoutMillis = LOOKUP_TIMEOUT_MS } } }

private suspend fun fetchLookup(url: String): String? =
    try {
        val response = client.get(url)
        if (response.status.isSuccess()) response.bodyAsText() else null
    } catch (e: CancellationException) {
        throw e
    } catch (
        // OkHttp and Darwin throw their own transport errors; each one only means there is no answer now.
        @Suppress("TooGenericExceptionCaught") _: Exception,
    ) {
        currentCoroutineContext().ensureActive()
        null
    }

private const val LOOKUP_TIMEOUT_MS = 10_000L
