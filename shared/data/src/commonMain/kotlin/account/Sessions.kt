package com.haithamassoli.aywabayan.data.account

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.haithamassoli.aywabayan.data.settings.readPreferences
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.minutes
import kotlin.uuid.Uuid

/** Who is signed in on this device: the secret of the session in the [vault], what is not secret beside it. */
internal class Sessions(
    private val api: AccountApi,
    private val vault: Vault,
    /** What is of this device alone, out of the system's backup. */
    private val device: DataStore<Preferences>,
    private val now: () -> Long,
) {
    @Volatile var current: Session? = null
        private set

    @Volatile private var jwt: String? = null

    @Volatile private var jwtUntil = 0L

    suspend fun load(): Session? {
        // iOS keeps the Keychain when the app is deleted. Installed again, the app has no data and no account.
        val signedIn = device.readPreferences().first()[SIGNED_IN] == true
        current = if (signedIn) vault.read()?.let(::sessionOf) else null
        return current
    }

    suspend fun keep(entered: Session) {
        vault.write(Json.encodeToString(Session.serializer(), entered))
        device.edit {
            it[SIGNED_IN] = true
            it.remove(SYNCED_AT)
        }
        jwt = null
        current = entered
    }

    suspend fun drop() {
        vault.write(null)
        device.edit {
            it.remove(SIGNED_IN)
            it.remove(SYNCED_AT)
        }
        current = null
        jwt = null
    }

    suspend fun jwt(): String {
        jwt?.takeIf { now() < jwtUntil }?.let { return it }
        val fresh = api.jwt(current ?: throw AccountFailure(AccountFailure.Reason.SIGNED_OUT))
        jwt = fresh
        jwtUntil = now() + JWT_LIFE.inWholeMilliseconds
        return fresh
    }

    /** The server refused the last [jwt]. */
    fun forgetJwt() {
        jwt = null
    }

    suspend fun syncedAt(): Long? = device.readPreferences().first()[SYNCED_AT]

    suspend fun synced(at: Long) {
        device.edit { it[SYNCED_AT] = at }
    }

    /**
     * The id of this install, which no backup carries: the server remembers the last push of each, and what another phone
     * agreed on says nothing of this one ([SyncState.device][com.haithamassoli.aywabayan.core.sync.SyncState.device]).
     */
    suspend fun install(): String =
        device.readPreferences().first()[INSTALL]
            ?: device.edit { if (INSTALL !in it) it[INSTALL] = Uuid.random().toHexString() }[INSTALL]!!

    /** Keeps what a sign-in began with that the browser goes on with, through the end of the process. */
    suspend fun begin(started: Started) {
        device.edit {
            it[SIGN_IN_SECRET] = started.secret
            if (started.joins == null) it.remove(SIGN_IN_JOINS) else it[SIGN_IN_JOINS] = started.joins
        }
    }

    /** What [begin] kept, once; `null` when no sign-in began here. */
    suspend fun takeStarted(): Started? {
        val kept = device.readPreferences().first()
        val secret = kept[SIGN_IN_SECRET] ?: return null
        device.edit {
            it.remove(SIGN_IN_SECRET)
            it.remove(SIGN_IN_JOINS)
        }
        return Started(secret, kept[SIGN_IN_JOINS])
    }

    /** A sign-in in the browser: the [secret] its code is good with, and the id of the reader whose account it [joins]. */
    class Started(
        val secret: String,
        val joins: String?,
    )

    private companion object {
        val SIGNED_IN = booleanPreferencesKey("signed_in")
        val SYNCED_AT = longPreferencesKey("synced_at")
        val INSTALL = stringPreferencesKey("install")
        val SIGN_IN_SECRET = stringPreferencesKey("sign_in_secret")
        val SIGN_IN_JOINS = stringPreferencesKey("sign_in_joins")

        /** Under the hour the server gives. */
        val JWT_LIFE = 50.minutes
    }
}

private fun sessionOf(text: String): Session? =
    try {
        Json.decodeFromString(Session.serializer(), text)
    } catch (_: IllegalArgumentException) {
        // SerializationException is one.
        null
    }
