package com.haithamassoli.aywabayan.data.account

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.encodeHifz
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.sync.SyncPosition
import com.haithamassoli.aywabayan.core.sync.SyncPractice
import com.haithamassoli.aywabayan.core.sync.SyncRecord
import com.haithamassoli.aywabayan.core.sync.SyncRows
import com.haithamassoli.aywabayan.core.sync.SyncSpace
import com.haithamassoli.aywabayan.core.sync.SyncState
import com.haithamassoli.aywabayan.core.sync.decodeSyncState
import com.haithamassoli.aywabayan.core.sync.encodeSyncState
import com.haithamassoli.aywabayan.core.wird.encodeWird
import com.haithamassoli.aywabayan.data.backup.toBackup
import com.haithamassoli.aywabayan.data.backup.toDevice
import com.haithamassoli.aywabayan.data.hifz.HIFZ
import com.haithamassoli.aywabayan.data.hifz.dropUnreadable
import com.haithamassoli.aywabayan.data.hifz.hifzOf
import com.haithamassoli.aywabayan.data.settings.LAST_PAGE
import com.haithamassoli.aywabayan.data.settings.LAST_PAGE_AT
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.ReviewBook
import com.haithamassoli.aywabayan.data.settings.decodePractice
import com.haithamassoli.aywabayan.data.settings.dropUnreadablePractice
import com.haithamassoli.aywabayan.data.settings.readPreferences
import com.haithamassoli.aywabayan.data.wird.WIRD
import com.haithamassoli.aywabayan.data.wird.dropUnreadableWird
import com.haithamassoli.aywabayan.data.wird.wirdOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** What is memorized, the daily portions, the practice and the place in the mushaf: entries of the settings file. */
internal class RecordSyncStore(
    private val settings: DataStore<Preferences>,
) : SyncStore {
    override val space = SyncSpace.RECORD

    override val changes: Flow<Unit> =
        settings
            .readPreferences()
            .distinctUntilChanged { old, new -> SYNCED.all { old[it] == new[it] } }
            .drop(1)
            .map { }

    override suspend fun account(): String? = settings.data.first()[SYNC_ACCOUNT]

    override suspend fun <T> transaction(
        account: String,
        block: suspend SyncTransaction.() -> T,
    ): T {
        var result: Result<T>? = null
        settings.edit {
            it.startOverIfUnreadable()
            result = Result.success(Transaction(it, account).block())
        }
        return result!!.getOrThrow()
    }

    override suspend fun forget() {
        settings.edit { it.forget() }
    }

    override suspend fun erase() {
        settings.edit {
            it.forget()
            for (key in listOf(HIFZ, WIRD, LAST_PAGE, LAST_PAGE_AT)) it.remove(key)
            // The options of an exercise stay: they are of this device.
            val none = MemorizationPreferences()
            it[MEMORIZATION] =
                Json.encodeToString(
                    decodePractice(it[MEMORIZATION]).copy(
                        marks = none.marks,
                        comparisons = none.comparisons,
                        dailyPlan = none.dailyPlan,
                        review = ReviewBook(),
                        reports = none.reports,
                        pages = none.pages,
                    ),
                )
        }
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
            record = preferences.record()
        }
    }
}

/**
 * What cannot be read is set aside, as every write of it does, and the account is met anew: with the old state the
 * missing rows would pass for deleted ones.
 */
private fun MutablePreferences.startOverIfUnreadable() {
    val dropped = listOf(dropUnreadable(), dropUnreadableWird(), dropUnreadablePractice())
    if (dropped.any { it }) remove(SYNC_RECORD)
}

private fun MutablePreferences.forget() {
    remove(SYNC_RECORD)
    remove(SYNC_ACCOUNT)
}

private fun Preferences.record(): SyncRecord {
    val hifz = hifzOf(this)
    val practice = decodePractice(this[MEMORIZATION]).toBackup(hifz)
    return SyncRecord(
        hifz = hifz,
        wird = wirdOf(this),
        practice =
            SyncPractice(
                marks = practice.marks,
                comparisons = practice.comparisons,
                pages = practice.pages.orEmpty(),
                reports = practice.reports,
                review = practice.review,
            ),
        // A page kept before its time was: any other device's place is the later one.
        position = this[LAST_PAGE]?.takeIf(Mushaf::isValidPage)?.let { SyncPosition(it, this[LAST_PAGE_AT] ?: 0) },
    )
}

private fun SyncPractice.toDevice(current: MemorizationPreferences): MemorizationPreferences {
    val whole =
        current.toBackup(HifzRecord()).copy(
            marks = marks,
            comparisons = comparisons,
            pages = pages,
            reports = reports,
            review = review,
        )
    val device = whole.toDevice(current)
    return current.copy(
        marks = device.marks,
        comparisons = device.comparisons,
        pages = device.pages,
        reports = device.reports,
        review = device.review,
    )
}

private val SYNC_RECORD = stringPreferencesKey("sync_record")
private val SYNC_ACCOUNT = stringPreferencesKey("sync_account")
private val SYNCED: List<Preferences.Key<*>> = listOf(HIFZ, WIRD, MEMORIZATION, LAST_PAGE_AT)
