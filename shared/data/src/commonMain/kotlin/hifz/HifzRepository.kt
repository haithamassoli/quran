package com.haithamassoli.aywabayan.data.hifz

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.SeedPage
import com.haithamassoli.aywabayan.core.hifz.decodeHifz
import com.haithamassoli.aywabayan.core.hifz.encodeHifz
import com.haithamassoli.aywabayan.core.hifz.seedHifz
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION
import com.haithamassoli.aywabayan.data.settings.SYNC_RECORD
import com.haithamassoli.aywabayan.data.settings.decodePractice
import com.haithamassoli.aywabayan.data.settings.readPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * The reader's record of memorization ([HifzRecord]), in an entry of its own in the settings file: apart from the other
 * memorization options, which the reader screen saves as a whole, and in the same file, so that a backup replaces both
 * or neither.
 */
interface HifzRepository {
    val record: Flow<HifzRecord>

    /** Changes the stored record, never a copy a screen holds: a recitation and a change of the plan both count. */
    suspend fun update(transform: (HifzRecord) -> HifzRecord)
}

internal class DataStoreHifzRepository(
    private val dataStore: DataStore<Preferences>,
) : HifzRepository {
    override val record: Flow<HifzRecord> =
        dataStore
            .readPreferences()
            // The practice options only matter until there is a record; the pages turned never do.
            .distinctUntilChanged { old, new ->
                old[HIFZ] == new[HIFZ] && (new[HIFZ] != null || old[MEMORIZATION] == new[MEMORIZATION])
            }.map(::hifzOf)
            .flowOn(Dispatchers.Default)

    override suspend fun update(transform: (HifzRecord) -> HifzRecord) {
        dataStore.edit { it.write(transform(hifzOf(it))) }
    }
}

/** The stored record; before there is one, what the map of the pages already knew. */
internal fun hifzOf(preferences: Preferences): HifzRecord =
    preferences[HIFZ]?.let { decodeHifz(it) ?: HifzRecord() } ?: seeded(preferences)

private fun seeded(preferences: Preferences): HifzRecord =
    seedHifz(
        decodePractice(preferences[MEMORIZATION]).pages.map { (page, result) ->
            SeedPage(page, result.at, localDayOf(result.at), result.standing, result.mistakes + result.hints)
        },
    )

/**
 * A text this version cannot read may be years of a reader's work: it is kept before another takes its place. The
 * account is met anew after that, now or at the next sign-in: compared with what both had, all that the new text lacks
 * would pass for deleted, and go from every device.
 */
internal fun MutablePreferences.setAsideUnreadable() {
    this[HIFZ]?.takeIf { decodeHifz(it) == null }?.let {
        this[HIFZ_UNREADABLE] = it
        remove(SYNC_RECORD)
    }
}

/** Leaves no record in the place of one this version cannot read, which is set aside; false when it can. */
internal fun MutablePreferences.dropUnreadable(): Boolean {
    if (this[HIFZ]?.let(::decodeHifz) != null || this[HIFZ] == null) return false
    setAsideUnreadable()
    remove(HIFZ)
    return true
}

private fun MutablePreferences.write(record: HifzRecord) {
    setAsideUnreadable()
    this[HIFZ] = encodeHifz(record)
}

private fun localDayOf(at: Long): Int =
    Instant
        .fromEpochMilliseconds(at)
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .date
        .toEpochDays()
        .toInt()

internal val HIFZ = stringPreferencesKey("hifz")
internal val HIFZ_UNREADABLE = stringPreferencesKey("hifz_unreadable")
