package com.haithamassoli.aywabayan.ui.account

import app.cash.turbine.test
import com.haithamassoli.aywabayan.data.account.AccountProvider
import com.haithamassoli.aywabayan.data.account.AccountResult
import com.haithamassoli.aywabayan.data.account.AccountState
import com.haithamassoli.aywabayan.data.account.AccountUser
import com.haithamassoli.aywabayan.data.account.SyncStatus
import com.haithamassoli.aywabayan.data.account.SystemToken
import com.haithamassoli.aywabayan.ui.testing.FakeAccountRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class AccountViewModelTest : MainDispatcherTest() {
    private val accounts = FakeAccountRepository()

    // After the main dispatcher is set.
    private val viewModel by lazy { AccountViewModel(accounts, SignInReturns(accounts, logger), logger) }

    @Test
    fun aProviderTheSystemHasNoSheetForIsAskedInTheBrowser() {
        viewModel.signIn(AccountProvider.APPLE, System(SystemAnswer.Token(SystemToken("token", "nonce"))))
        viewModel.signIn(AccountProvider.GOOGLE, System(SystemAnswer.Unsupported, back = "app://signed-in?code=1"))
        // Android's browser comes back by itself, and a reader who closed the sheet is not asked again.
        viewModel.signIn(AccountProvider.GOOGLE, System(SystemAnswer.Unsupported, back = null))
        viewModel.signIn(AccountProvider.GOOGLE, System(SystemAnswer.Cancelled, back = "app://signed-in?code=2"))

        assertEquals(listOf("sign in apple token", "finish app://signed-in?code=1"), accounts.asked)
        assertNull(viewModel.task.value)
    }

    @Test
    fun aReaderWhoseChangesWereNotSentHearsWhyTheyAreStillSignedIn() =
        runTest {
            accounts.result = AccountResult.UNSENT
            viewModel.ask(AccountQuestion.SIGN_OUT)
            viewModel.notices.test {
                viewModel.signOut(erase = true)
                assertEquals(AccountNotice.UNSENT, awaitItem())
            }
            assertNull(viewModel.question.value)
        }

    @Test
    fun onlyTheFirstSyncIsAnnounced() {
        val user = AccountUser("reader")
        assertEquals(false, viewModel.merged.value)
        accounts.state.value = AccountState.SignedIn(user, SyncStatus.SYNCING)
        accounts.state.value = AccountState.SignedIn(user, SyncStatus.SYNCED)
        assertEquals(false, viewModel.merged.value)

        accounts.state.value = AccountState.SignedIn(user, SyncStatus.MERGING)
        accounts.state.value = AccountState.SignedIn(user, SyncStatus.SYNCED)
        assertEquals(true, viewModel.merged.value)
    }

    private class System(
        private val answer: SystemAnswer,
        private val back: String? = null,
    ) : ProviderSignIn {
        override val providers = AccountProvider.entries

        override suspend fun token(
            provider: AccountProvider,
            nonce: String,
        ) = answer

        override suspend fun browse(page: String) = back
    }
}
