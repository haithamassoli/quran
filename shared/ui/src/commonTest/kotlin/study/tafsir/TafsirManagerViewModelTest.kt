package com.haithamassoli.aywabayan.ui.study.tafsir

import app.cash.turbine.test
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.data.study.TafsirOperationException
import com.haithamassoli.aywabayan.ui.testing.FakeDownloadedTafsirRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class TafsirManagerViewModelTest : MainDispatcherTest() {
    private val repository = FakeDownloadedTafsirRepository()

    // Lazy: viewModelScope has to be created after the main dispatcher is set.
    private val viewModel by lazy { TafsirManagerViewModel(repository, logger) }

    @Test
    fun aDownloadInstallsTheBookWithoutAMessage() =
        runTest {
            viewModel.state.test {
                viewModel.download("qurtubi")

                val state = expectMostRecentItem()
                assertEquals(TafsirDownloadState.Downloaded, state.stateOf("qurtubi"))
                assertNull(state.message)
            }
        }

    @Test
    fun eachDownloadFailureHasItsOwnMessage() =
        runTest {
            val expected =
                mapOf(
                    TafsirOperationException.Reason.SourceUnavailable to TafsirManagerMessage.SourceUnavailable,
                    TafsirOperationException.Reason.Network to TafsirManagerMessage.Network,
                    TafsirOperationException.Reason.InvalidFile to TafsirManagerMessage.InvalidFile,
                    TafsirOperationException.Reason.Storage to TafsirManagerMessage.DownloadFailed,
                )
            viewModel.state.test {
                expected.forEach { (reason, message) ->
                    repository.downloadFailure = TafsirOperationException(reason, "failed")

                    viewModel.download("qurtubi")

                    val state = expectMostRecentItem()
                    assertEquals(message, state.message)
                    assertEquals(TafsirDownloadState.NotDownloaded, state.stateOf("qurtubi"))
                    viewModel.messageShown()
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun anUnexpectedDownloadErrorReadsAsAStorageFailure() =
        runTest {
            repository.downloadFailure = IllegalStateException("platform error")

            viewModel.state.test {
                viewModel.download("qurtubi")

                assertEquals(TafsirManagerMessage.DownloadFailed, expectMostRecentItem().message)
            }
        }

    @Test
    fun aFailedDeletionKeepsTheBookAndSaysSo() =
        runTest {
            repository.setState("qurtubi", TafsirDownloadState.Downloaded)
            repository.deleteFailure = TafsirOperationException(TafsirOperationException.Reason.Storage, "locked")

            viewModel.state.test {
                viewModel.delete("qurtubi")

                val state = expectMostRecentItem()
                assertEquals(TafsirManagerMessage.DeleteFailed, state.message)
                assertEquals(TafsirDownloadState.Downloaded, state.stateOf("qurtubi"))
            }
        }

    @Test
    fun aDeletionRemovesTheBookWithoutAMessage() =
        runTest {
            repository.setState("qurtubi", TafsirDownloadState.Downloaded)

            viewModel.state.test {
                viewModel.delete("qurtubi")

                val state = expectMostRecentItem()
                assertEquals(TafsirDownloadState.NotDownloaded, state.stateOf("qurtubi"))
                assertNull(state.message)
            }
        }

    @Test
    fun aShownMessageIsCleared() =
        runTest {
            repository.downloadFailure =
                TafsirOperationException(TafsirOperationException.Reason.SourceUnavailable, "no source")

            viewModel.state.test {
                viewModel.download("qurtubi")
                assertEquals(TafsirManagerMessage.SourceUnavailable, expectMostRecentItem().message)

                viewModel.messageShown()

                assertNull(awaitItem().message)
            }
        }

    private fun TafsirManagerUiState.stateOf(slug: String) = items.first { it.first.slug == slug }.second
}
