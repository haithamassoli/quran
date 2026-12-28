package com.haithamassoli.aywabayan.data.account

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.haithamassoli.aywabayan.core.hifz.encodeHifz
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.sync.SyncPosition
import com.haithamassoli.aywabayan.core.sync.SyncPractice
import com.haithamassoli.aywabayan.core.sync.SyncRecord
import com.haithamassoli.aywabayan.core.sync.SyncRows
import com.haithamassoli.aywabayan.core.sync.SyncSpace
import com.haithamassoli.aywabayan.core.sync.SyncState
import com.haithamassoli.aywabayan.core.sync.decodeSyncState
import com.haithamassoli.aywabayan.core.sync.encodeSyncState
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.encodeWird
import com.haithamassoli.aywabayan.core.wird.erased
import com.haithamassoli.aywabayan.data.backup.toDevice
import com.haithamassoli.aywabayan.data.backup.toSyncPractice
import com.haithamassoli.aywabayan.data.hifz.HIFZ
import com.haithamassoli.aywabayan.data.hifz.HIFZ_UNREADABLE
import com.haithamassoli.aywabayan.data.hifz.dropUnreadable
import com.haithamassoli.aywabayan.data.hifz.hifzOf
import com.haithamassoli.aywabayan.data.listening.LISTENING_PREFERENCES
import com.haithamassoli.aywabayan.data.listening.LISTENING_UNREADABLE
import com.haithamassoli.aywabayan.data.listening.dropUnreadableListening
import com.haithamassoli.aywabayan.data.listening.favoritesOf
import com.haithamassoli.aywabayan.data.listening.setFavorites
import com.haithamassoli.aywabayan.data.settings.LAST_PAGE
import com.haithamassoli.aywabayan.data.settings.LAST_PAGE_AT
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION_UNREADABLE
import com.haithamassoli.aywabayan.data.settings.SYNC_ACCOUNT
import com.haithamassoli.aywabayan.data.settings.SYNC_RECORD
import com.haithamassoli.aywabayan.data.settings.decodePractice
import com.haithamassoli.aywabayan.data.settings.dropUnreadablePractice
import com.haithamassoli.aywabayan.data.settings.readPreferences
import com.haithamassoli.aywabayan.data.wird.WIRD
import com.haithamassoli.aywabayan.data.wird.WIRD_UNREADABLE
import com.haithamassoli.aywabayan.data.wird.dropUnreadableWird
import com.haithamassoli.aywabayan.data.wird.wirdOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** What is memorized, the daily portions, the practice, the place in the mushaf and the starred voices: the settings file. */
internal class RecordSyncStore(
    private val settings: DataStore<Preferences>,
) : SyncStore {
    override val space = SyncSpace.RECORD

    override val changes: Flow<Unit> =
        settings
            .readPreferences()
            .distinctUntilChanged { old, new -> SYNCED.all { old[it] == new[it] } && old.starsAs(new) }
            .drop(1)
            .map { }

    override suspend fun account(): String? = settings.data.first()[SYNC_ACCOUNT]

    override suspend fun <T> transaction(
        account: String,
        block: suspend SyncTransaction.() -> T,
    ): T {
        var result: Result<T>? = null
        settings.edit {
            // Set aside, as every write of them does: read as empty, their rows would pass for deleted ones.
            it.dropUnreadable()
            it.dropUnreadableWird()
            it.dropUnreadablePractice()
            it.dropUnreadableListening()
            result = Result.success(Transaction(it, account).block())
        }
        return result!!.getOrThrow()
    }

    override suspend fun forget() {
        settings.edit { it.forget() }
    }

    override suspend fun erase() {
        settings.edit { it.erase() }
    }

    private class Transaction(
        private val preferences: MutablePreferences,
        private val account: String,
    ) : SyncTransaction {
        private var record = preferences.record()

        override suspend fun held(): SyncRows = record.rows()

        override suspend fun state(): SyncState =
            preferences[SYNC_RECORD]?.takeIf { preferences[SYNC_ACCOUNT] == account }?.let(::decodeSyncState)
                ?: SyncState()

        override suspend fun write(state: SyncState) {
            preferences[SYNC_ACCOUNT] = account
            preferences[SYNC_RECORD] = encodeSyncState(state)
        }

        override suspend fun write(changes: Map<String, JsonElement?>) {
            val next = record.with(changes)
            // Each only when it changed: writing a record nobody began would begin it.
            if (next.hifz != record.hifz) preferences[HIFZ] = encodeHifz(next.hifz)
            if (next.wird != record.wird) preferences[WIRD] = encodeWird(next.wird)
            if (next.practice != record.practice) {
                val current = decodePractice(preferences[MEMORIZATION])
                preferences[MEMORIZATION] = Json.encodeToString(next.practice.toDevice(current))
            }
            next.position?.takeIf { it != record.position && Mushaf.isValidPage(it.page) }?.let {
                preferences[LAST_PAGE] = it.page
                preferences[LAST_PAGE_AT] = it.at
            }
            if (next.favorites != record.favorites) preferences.setFavorites(next.favorites)
            record = preferences.record()
        }

        override suspend fun erase() = preferences.erase()
    }
}

private fun MutablePreferences.erase() {
    forget()
    val left = wirdOf(this).erased()
    // How the reader listens stays, as the settings do.
    if (favoritesOf(this) != ListeningFavorites()) setFavorites(ListeningFavorites())
    dropUnreadableListening()
    for (key in ERASED) remove(key)
    if (left != WirdRecord()) this[WIRD] = encodeWird(left)
    // The options of an exercise stay: they are of this device.
    this[MEMORIZATION] =
        Json.encodeToString(SyncPractice().toDevice(decodePractice(this[MEMORIZATION])).copy(dailyPlan = null))
}

private fun MutablePreferences.forget() {
    remove(SYNC_RECORD)
    remove(SYNC_ACCOUNT)
}

private fun Preferences.record() =
    SyncRecord(
        hifz = hifzOf(this),
        wird = wirdOf(this),
        practice = decodePractice(this[MEMORIZATION]).toSyncPractice(),
        // A page kept before its time was: any other device's place is the later one.
        position = this[LAST_PAGE]?.takeIf(Mushaf::isValidPage)?.let { SyncPosition(it, this[LAST_PAGE_AT] ?: 0) },
        favorites = favoritesOf(this),
    )

/** Whether the voices starred are those of [other]. The text they are in changes with every ayah that is heard. */
private fun Preferences.starsAs(other: Preferences) =
    this[LISTENING_PREFERENCES] == other[LISTENING_PREFERENCES] || favoritesOf(this) == favoritesOf(other)

/** The copies of what could not be read are the same reader's data. */
private val ERASED: List<Preferences.Key<*>> =
    listOf(
        HIFZ,
        WIRD,
        LAST_PAGE,
        LAST_PAGE_AT,
        HIFZ_UNREADABLE,
        WIRD_UNREADABLE,
        MEMORIZATION_UNREADABLE,
        LISTENING_UNREADABLE,
    )
private val SYNCED: List<Preferences.Key<*>> = listOf(HIFZ, WIRD, MEMORIZATION, LAST_PAGE_AT)
