package io.github.haithamassoli44.quran.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A [DataStore] that keeps the preferences in memory; [failReads] simulates a corrupt or unreadable file. */
internal class InMemoryPreferencesDataStore(
    initial: Preferences = emptyPreferences(),
    private val failReads: Boolean = false,
) : DataStore<Preferences> {
    private val state = MutableStateFlow(initial)
    private val writeLock = Mutex()

    override val data: Flow<Preferences> =
        if (failReads) flow { throw IOException("unreadable") } else state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        writeLock.withLock {
            transform(state.value).also { state.value = it }
        }
}
