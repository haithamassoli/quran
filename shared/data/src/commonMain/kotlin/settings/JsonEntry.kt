package com.haithamassoli.aywabayan.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * A record of the reader's, kept as JSON in the entry [key] of the settings file. The text grows with every day read and
 * every page memorized, and what changes it is most often a tap or a counter on the main thread, between two frames: an
 * edit reads and writes it on another one.
 */
internal class JsonEntry<T : Any>(
    private val dataStore: DataStore<Preferences>,
    private val key: Preferences.Key<String>,
    /** Where a text this version cannot read is kept once another takes its place. */
    private val aside: Preferences.Key<String>,
    /** `null` for a text this version cannot read. */
    decode: (String) -> T?,
    private val encode: (T) -> String,
) {
    private val last = LastRead(decode)

    /**
     * One edit at a time, in the order they were asked for. On two free threads the later of two quick ones could reach
     * the store first, and the earlier one would have the last word.
     */
    private val edits = Dispatchers.Default.limitedParallelism(1)

    /** The record in [text], which is what the entry holds or held; `null` when this version cannot read it. */
    suspend fun read(text: String): T? = last.read(text)

    /** The record in [text] if it was read already, without waiting; `null` otherwise. */
    fun known(text: String): T? = last.known(text)

    /**
     * Stores what [change] makes of the record, which is `null` when there is none this version can read, and returns
     * it. DataStore runs an edit where its caller is, so the caller moves. An edit of a screen that goes away right
     * after it is made all the same.
     */
    suspend fun update(change: MutablePreferences.(stored: T?) -> T): T =
        withContext(NonCancellable + edits) {
            lateinit var record: T
            dataStore.edit { preferences ->
                val stored = preferences[key]?.let { read(it) }
                record = preferences.change(stored)
                if (record == stored) return@edit
                if (stored == null) preferences.setAside(key, aside)
                val text = encode(record)
                // Before those who follow the record hear of it, which is before this edit returns.
                last.keep(text, record)
                preferences[key] = text
            }
            record
        }
}
