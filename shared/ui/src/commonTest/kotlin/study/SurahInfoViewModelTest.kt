package com.haithamassoli.aywabayan.ui.study

import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import com.haithamassoli.aywabayan.ui.testing.testSurahStudy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

internal class SurahInfoViewModelTest : MainDispatcherTest() {
    /** The sheet waits for the state: without one, a press on the name would do nothing at all. */
    @Test
    fun theCardOpensWithWhatThePackCouldTell() =
        runTest {
            val study = FakeStudyRepository(surahs = mapOf(90 to testSurahStudy(90).copy(goals = " ")))
            val state = SurahInfoViewModel(90, study, FakeMushafRepository(), logger).state
            assertEquals(35, state.value?.revelationOrder)
            assertEquals(null, state.value?.goal)

            study.failure = IllegalStateException("Broken pack")
            val broken = SurahInfoViewModel(90, study, FakeMushafRepository(), logger).state
            assertEquals(SurahInfoUiState(null, null, null, null), broken.value)
        }
}
