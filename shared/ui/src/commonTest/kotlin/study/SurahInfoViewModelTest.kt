package com.haithamassoli.aywabayan.ui.study

import com.haithamassoli.aywabayan.core.study.SurahStudy
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.testing.FakeDataPack
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import com.haithamassoli.aywabayan.ui.testing.testSurahStudy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

internal class SurahInfoViewModelTest : MainDispatcherTest() {
    /** The sheet waits for the state: without one, a press on the name would do nothing at all. */
    @Test
    fun theCardOpensWithWhatThePackCouldTell() =
        runTest {
            val study = FakeStudyRepository(surahs = mapOf(90 to testSurahStudy(90).copy(goals = " ")))
            val state = SurahInfoViewModel(90, study, FakeMushafRepository(), FakeDataPack(), logger).state
            assertEquals(35, state.value?.revelationOrder)
            assertEquals(null, state.value?.goal)

            study.failure = IllegalStateException("Broken pack")
            val broken = SurahInfoViewModel(90, study, FakeMushafRepository(), FakeDataPack(), logger).state
            assertEquals(SurahInfoUiState(null, null, null, null), broken.value)
        }

    /** The study texts are on their way, or their copy failed: the press on the name is answered all the same. */
    @Test
    fun theCardDoesNotWaitForTheCopyOfTheStudyTexts() =
        runTest {
            val copied = CompletableDeferred<Unit>()
            val texts = FakeStudyRepository(surahs = mapOf(90 to testSurahStudy(90)))
            val study =
                object : StudyRepository by texts {
                    override suspend fun surah(number: Int): SurahStudy? {
                        copied.await()
                        return texts.surah(number)
                    }
                }
            val pack = FakeDataPack().apply { this.study.value = DataPackState.Installing(0.5f) }

            val state = SurahInfoViewModel(90, study, FakeMushafRepository(), pack, logger).state
            assertEquals(SurahInfoUiState(null, null, null, null), state.value)

            copied.complete(Unit)
            assertEquals("goals", state.value?.goal)
        }
}
