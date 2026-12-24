package com.haithamassoli.aywabayan.data.hifz

import androidx.datastore.preferences.core.edit
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.state
import com.haithamassoli.aywabayan.data.settings.DataStoreSettingsRepository
import com.haithamassoli.aywabayan.data.settings.InMemoryPreferencesDataStore
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION_UNREADABLE
import com.haithamassoli.aywabayan.data.settings.PageResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HifzRepositoryTest {
    private val store = InMemoryPreferencesDataStore()
    private val repository = DataStoreHifzRepository(store)

    @Test
    fun theMapOfAnOlderVersionStartsTheRecord() =
        runTest {
            val result = PageResult(1_700_000_000_000, words = 130, mistakes = 1, hints = 0)
            DataStoreSettingsRepository(store).updateMemorization { it.copy(pages = mapOf(604 to result)) }
            val units = repository.record.first().units
            assertEquals(MushafUnits.ofPage(604).map { it.id }, units.map { it.id })
            assertEquals(setOf(HifzStrength.FAIR), units.map { it.state.strength }.toSet())
        }

    @Test
    fun aRecordThatDoesNotReadIsSetAside() =
        runTest {
            store.edit { it[HIFZ] = "{broken" }
            assertEquals(emptyList(), repository.record.first().units)
            repository.update { it.copy(sweep = 3) }
            assertEquals(3, repository.record.first().sweep)
            assertEquals("{broken", store.data.first()[HIFZ_UNREADABLE])
        }

    @Test
    fun practiceOptionsThatDoNotReadAreSetAside() =
        runTest {
            store.edit { it[MEMORIZATION] = "{broken" }
            DataStoreSettingsRepository(store).updateMemorization { it.copy(byWord = true) }
            assertEquals("{broken", store.data.first()[MEMORIZATION_UNREADABLE])
        }
}
