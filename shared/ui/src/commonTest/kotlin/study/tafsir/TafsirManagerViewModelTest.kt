package com.haithamassoli.aywabayan.ui.study.tafsir

import app.cash.turbine.test
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.data.study.TafsirOperationException
import com.haithamassoli.aywabayan.ui.testing.FakeDownloadedTafsirRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TafsirManagerViewModelTest : MainDispatcherTest() {
    private val repository = FakeDownloadedTafsirRepository()

    // Lazy: viewModelScope has to be created after the main dispatcher is set.
    private val viewModel by lazy { TafsirManagerViewModel(repository, logger) { it() } }

    @Test
    fun aDownloadInstallsTheBookWithoutAMessage() =
        runTest {
            viewModel.messages.test {
                viewModel.download("qurtubi")

                assertEquals(TafsirDownloadState.Downloaded, stateOf("qurtubi"))
                expectNoEvents()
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
            viewModel.messages.test {
                expected.forEach { (reason, message) ->
                    repository.downloadFailure = TafsirOperationException(reason, "failed")

                    viewModel.download("qurtubi")

                    assertEquals(message, awaitItem())
                    assertEquals(TafsirDownloadState.NotDownloaded, stateOf("qurtubi"))
                }
            }
        }

    @Test
    fun anUnexpectedDownloadErrorReadsAsAStorageFailure() =
        runTest {
            repository.downloadFailure = IllegalStateException("platform error")

            viewModel.messages.test {
                viewModel.download("qurtubi")

                assertEquals(TafsirManagerMessage.DownloadFailed, awaitItem())
            }
        }

    @Test
    fun aFailedDeletionKeepsTheBookAndSaysSo() =
        runTest {
            repository.setState("qurtubi", TafsirDownloadState.Downloaded)
            repository.deleteFailure = TafsirOperationException(TafsirOperationException.Reason.Storage, "locked")

            viewModel.messages.test {
                viewModel.delete("qurtubi")

                assertEquals(TafsirManagerMessage.DeleteFailed, awaitItem())
                assertEquals(TafsirDownloadState.Downloaded, stateOf("qurtubi"))
            }
        }

    @Test
    fun aDeletionRemovesTheBookWithoutAMessage() =
        runTest {
            repository.setState("qurtubi", TafsirDownloadState.Downloaded)

            viewModel.messages.test {
                viewModel.delete("qurtubi")

                assertEquals(TafsirDownloadState.NotDownloaded, stateOf("qurtubi"))
                expectNoEvents()
            }
        }

    /** Kept as one state, the second of two equal failures was no change and was never said. */
    @Test
    fun aFailureLikeTheLastOneIsSaidToo() =
        runTest {
            repository.downloadFailure = TafsirOperationException(TafsirOperationException.Reason.Network, "offline")

            viewModel.messages.test {
                viewModel.download("qurtubi")
                viewModel.download("qurtubi")

                assertEquals(TafsirManagerMessage.Network, awaitItem())
                assertEquals(TafsirManagerMessage.Network, awaitItem())
            }
        }

    private fun stateOf(slug: String) =
        viewModel.tafsirs.value
            .first { it.first.slug == slug }
            .second
}
