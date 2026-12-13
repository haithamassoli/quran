package com.haithamassoli.aywabayan.data.settings

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DailyPlanPersistenceTest {
    @Test
    fun thePlanAndLatestTicksSurviveOtherPreferenceChangesAndReopening() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val repository = DataStoreSettingsRepository(store)
            val plan = DailyPlan(12, 100, fresh = 3, near = 8, far = 0, checkedDay = 101, checked = setOf(15, 16))
            repository.updateMemorization { it.copy(dailyPlan = plan) }
            repository.updateMemorization { it.copy(byWord = true) }
            val reopened = DataStoreSettingsRepository(store).memorization.first()
            assertEquals(plan, reopened.dailyPlan)
        }
}
