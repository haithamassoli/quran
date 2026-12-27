package com.haithamassoli.aywabayan.data.hifz

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.SeedPage
import com.haithamassoli.aywabayan.core.hifz.decodeHifz
import com.haithamassoli.aywabayan.core.hifz.encodeHifz
import com.haithamassoli.aywabayan.core.hifz.repaired
import com.haithamassoli.aywabayan.core.hifz.seedHifz
import com.haithamassoli.aywabayan.data.settings.JsonEntry
import com.haithamassoli.aywabayan.data.settings.LastRead
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.PageResult
import com.haithamassoli.aywabayan.data.settings.decodePracticeOrNull
import com.haithamassoli.aywabayan.data.settings.readPreferences
import com.haithamassoli.aywabayan.data.settings.setAsideUnreadable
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
    dataStore: DataStore<Preferences>,
) : HifzRepository {
    private val entry = JsonEntry(dataStore, HIFZ, HIFZ_UNREADABLE, ::decodeHifz, ::encodeHifz)
    private val practice = LastRead(::decodePracticeOrNull)

    override val record: Flow<HifzRecord> =
        dataStore
            .readPreferences()
            // The practice options only matter until there is a record; the pages turned never do.
            .distinctUntilChanged { old, new ->
                old[HIFZ] == new[HIFZ] && (new[HIFZ] != null || old[MEMORIZATION] == new[MEMORIZATION])
            }.map { preferences -> hifzOf(preferences, { entry.read(it) }, { practice.read(it) }) }
            .flowOn(Dispatchers.Default)

    override suspend fun update(transform: (HifzRecord) -> HifzRecord) {
        entry.update { stored -> transform(stored ?: hifzOf(this)).repaired() }
    }
}

/** The stored record; before there is one, what the map of the pages already knew. */
internal fun hifzOf(preferences: Preferences): HifzRecord = hifzOf(preferences, ::decodeHifz, ::decodePracticeOrNull)

private inline fun hifzOf(
    preferences: Preferences,
    record: (String) -> HifzRecord?,
    practice: (String) -> MemorizationPreferences?,
): HifzRecord =
    preferences[HIFZ]?.let { record(it) ?: HifzRecord() }
        ?: seeded(preferences[MEMORIZATION]?.let(practice)?.pages.orEmpty())

private fun seeded(pages: Map<Int, PageResult>): HifzRecord =
    seedHifz(
        pages.map { (page, result) ->
            SeedPage(page, result.at, localDayOf(result.at), result.standing, result.mistakes + result.hints)
        },
    )

/** Leaves no record in the place of one this version cannot read, which is set aside. */
internal fun MutablePreferences.dropUnreadable() = setAsideUnreadable(HIFZ, HIFZ_UNREADABLE) { decodeHifz(it) != null }

private fun localDayOf(at: Long): Int =
    Instant
        .fromEpochMilliseconds(at)
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .date
        .toEpochDays()
        .toInt()

internal val HIFZ = stringPreferencesKey("hifz")
internal val HIFZ_UNREADABLE = stringPreferencesKey("hifz_unreadable")
