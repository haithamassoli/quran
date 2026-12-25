package com.haithamassoli.aywabayan.data.wird

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.decodeWird
import com.haithamassoli.aywabayan.core.wird.encodeWird
import com.haithamassoli.aywabayan.data.settings.SYNC_RECORD
import com.haithamassoli.aywabayan.data.settings.readPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** The reader's daily portions and what they read of them ([WirdRecord]), in an entry of its own in the settings file. */
interface WirdRepository {
    val record: Flow<WirdRecord>

    /**
     * Changes the stored record, never a copy a screen holds: the reader, a notification and a widget all write to it.
     * Returns the record as it is then.
     */
    suspend fun update(transform: (WirdRecord) -> WirdRecord): WirdRecord
}

internal class DataStoreWirdRepository(
    private val dataStore: DataStore<Preferences>,
) : WirdRepository {
    override val record: Flow<WirdRecord> =
        dataStore
            .readPreferences()
            .map { it[WIRD] }
            .distinctUntilChanged()
            .map { it?.let(::decodeWird) ?: WirdRecord() }
            .flowOn(Dispatchers.Default)

    override suspend fun update(transform: (WirdRecord) -> WirdRecord): WirdRecord =
        wirdOf(dataStore.edit { it.write(transform(wirdOf(it))) })
}

internal fun wirdOf(preferences: Preferences): WirdRecord = preferences[WIRD]?.let(::decodeWird) ?: WirdRecord()

private fun MutablePreferences.write(record: WirdRecord) {
    setAsideUnreadableWird()
    this[WIRD] = encodeWird(record)
}

/** A text this version cannot read is kept, and the account met anew, as for the record of memorization (`hifz`). */
internal fun MutablePreferences.setAsideUnreadableWird() {
    this[WIRD]?.takeIf { decodeWird(it) == null }?.let {
        this[WIRD_UNREADABLE] = it
        remove(SYNC_RECORD)
    }
}

/** Leaves no record in the place of one this version cannot read, which is set aside; false when it can. */
internal fun MutablePreferences.dropUnreadableWird(): Boolean {
    if (this[WIRD]?.let(::decodeWird) != null || this[WIRD] == null) return false
    setAsideUnreadableWird()
    remove(WIRD)
    return true
}

internal val WIRD = stringPreferencesKey("wird")
internal val WIRD_UNREADABLE = stringPreferencesKey("wird_unreadable")
