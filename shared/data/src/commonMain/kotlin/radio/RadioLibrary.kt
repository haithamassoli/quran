package com.haithamassoli.aywabayan.data.radio

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.haithamassoli.aywabayan.data.settings.readPreferences
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.prepareGet
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** What «الإذاعة» keeps, by the ids of its programs: also those this version does not know. */
@Serializable
data class RadioPreferences(
    /** The one heard last, which the screen offers first; empty before any. */
    val last: String = "",
    val favorites: Set<String> = emptySet(),
)

/**
 * Apart from the listening choices, which change with every ayah. The stars are in the backup and not synced with the
 * account ([docs/internals/sync.md] says what a new kind of row asks for).
 */
interface RadioLibrary {
    val saved: Flow<RadioPreferences>

    suspend fun update(change: (RadioPreferences) -> RadioPreferences)

    /**
     * Where [url] sends a player that may not follow it there by itself: the Saudi station answers with an address
     * without HTTPS, which has one. [url] itself when it sends nowhere.
     */
    suspend fun securely(url: String): String
}

internal class StoredRadioLibrary(
    private val settings: DataStore<Preferences>,
    http: Lazy<HttpClient> = lazy(::redirectClient),
) : RadioLibrary {
    private val http by http

    // Told apart before they are read: the place of a recitation is saved there with every ayah.
    override val saved: Flow<RadioPreferences> =
        settings
            .readPreferences()
            .map { it[RADIO_PREFERENCES] }
            .distinctUntilChanged()
            .map(::radioOf)

    override suspend fun update(change: (RadioPreferences) -> RadioPreferences) {
        settings.edit { it.setRadio(change(radioOf(it))) }
    }

    // The address holds for seconds and for one listener: it is asked for anew each time and never kept. Only the head
    // of an answer is read, as the body of a station has no end.
    override suspend fun securely(url: String): String =
        http.prepareGet(url).execute { answer ->
            answer.headers[HttpHeaders.Location]?.let(::secured) ?: url
        }
}

private fun redirectClient() =
    HttpClient {
        followRedirects = false
        install(HttpTimeout) {
            connectTimeoutMillis = REDIRECT_MILLIS
            socketTimeoutMillis = REDIRECT_MILLIS
        }
    }

internal fun secured(address: String) =
    if (address.startsWith(PLAIN)) "https://" + address.removePrefix(PLAIN) else address

/** A later version may have saved more than this one knows. */
private val Lenient = Json { ignoreUnknownKeys = true }

internal val RADIO_PREFERENCES = stringPreferencesKey("radio")

/** Choices that cannot be read are as none: the last station, and stars only this device has. */
internal fun radioOf(preferences: Preferences): RadioPreferences = radioOf(preferences[RADIO_PREFERENCES])

private fun radioOf(saved: String?): RadioPreferences =
    try {
        saved?.let { Lenient.decodeFromString<RadioPreferences>(it) }
    } catch (_: SerializationException) {
        null
    } ?: RadioPreferences()

internal fun MutablePreferences.setRadio(radio: RadioPreferences) {
    if (radio == RadioPreferences()) remove(RADIO_PREFERENCES) else this[RADIO_PREFERENCES] = Json.encodeToString(radio)
}

private const val PLAIN = "http://"
private const val REDIRECT_MILLIS = 10_000L
