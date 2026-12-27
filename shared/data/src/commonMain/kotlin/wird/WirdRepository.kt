package com.haithamassoli.aywabayan.data.wird

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.decodeWird
import com.haithamassoli.aywabayan.core.wird.encodeWird
import com.haithamassoli.aywabayan.core.wird.repaired
import com.haithamassoli.aywabayan.data.settings.JsonEntry
import com.haithamassoli.aywabayan.data.settings.readPreferences
import com.haithamassoli.aywabayan.data.settings.setAsideUnreadable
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
    dataStore: DataStore<Preferences>,
) : WirdRepository {
    private val entry = JsonEntry(dataStore, WIRD, WIRD_UNREADABLE, ::decodeWird, ::encodeWird)

    override val record: Flow<WirdRecord> =
        dataStore
            .readPreferences()
            .map { it[WIRD] }
            .distinctUntilChanged()
            .map { text -> text?.let { entry.read(it) } ?: WirdRecord() }
            .flowOn(Dispatchers.Default)

    // Repaired as every reader of the text gets it: the caller holds the same record as the next one to ask.
    override suspend fun update(transform: (WirdRecord) -> WirdRecord): WirdRecord =
        entry.update { stored -> transform(stored ?: WirdRecord()).repaired() }
}

internal fun wirdOf(preferences: Preferences): WirdRecord = preferences[WIRD]?.let(::decodeWird) ?: WirdRecord()

/** Leaves no record in the place of one this version cannot read, which is set aside. */
internal fun MutablePreferences.dropUnreadableWird() =
    setAsideUnreadable(WIRD, WIRD_UNREADABLE) { decodeWird(it) != null }

internal val WIRD = stringPreferencesKey("wird")
internal val WIRD_UNREADABLE = stringPreferencesKey("wird_unreadable")
