package com.haithamassoli.aywabayan.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * A settings store that answers at once when it was read before.
 *
 * A `DataStore` asks a thread of its own for every collector, also for what it holds in memory, so the answer comes after
 * the caller has gone on: a screen opened with the defaults and was composed again with the reader's settings, one frame
 * later for each setting that waits for another. Here the collector gets the kept settings within its own call, and
 * after them what the store sends.
 *
 * What is kept is never behind a write that has returned: every write goes through [updateData], one at a time, and is
 * kept before it returns. A caller that goes away meanwhile waits for its write, which the store would finish anyway.
 * The store tells of a write a moment before that, and whoever hears of it may ask again at once: while a write is on
 * its way, the store answers for itself.
 */
internal class KeptPreferences(
    private val store: DataStore<Preferences>,
) : DataStore<Preferences> {
    private val kept = MutableStateFlow<Preferences?>(null)
    private val writing = Mutex()

    override val data: Flow<Preferences> =
        flow {
            if (!writing.isLocked) kept.value?.let { emit(it) }
            store.data.collect { read ->
                // Only the first time: a write may have been kept since this was sent.
                kept.update { it ?: read }
                emit(read)
            }
        }.distinctUntilChanged()

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        writing.withLock {
            withContext(NonCancellable) { store.updateData(transform) }.also { kept.value = it }
        }
}
