package com.haithamassoli.aywabayan.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.account.AccountProvider
import com.haithamassoli.aywabayan.data.account.AccountRepository
import com.haithamassoli.aywabayan.data.account.AccountResult
import com.haithamassoli.aywabayan.data.account.AccountState
import com.haithamassoli.aywabayan.data.account.SyncStatus
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.uuid.Uuid

/** «الحساب والمزامنة»: what the reader asks of the account, one thing at a time. The sync goes on without it. */
internal class AccountViewModel(
    private val accounts: AccountRepository,
    returns: SignInReturns,
    logger: Logger,
) : ViewModel() {
    private val logger = logger.withTag("Account")

    val state: StateFlow<AccountState> = accounts.state

    private val mutableTask = MutableStateFlow<AccountTask?>(null)

    /** What is being done, which the buttons wait for. */
    val task: StateFlow<AccountTask?> = mutableTask.asStateFlow()

    private val mutableQuestion = MutableStateFlow<AccountQuestion?>(null)

    /** The dialog to show, `null` for none. */
    val question: StateFlow<AccountQuestion?> = mutableQuestion.asStateFlow()

    private val mutableMerged = MutableStateFlow(false)

    /** The first sync ended while the reader was here: they hear it once, in place of the time of the last one. */
    val merged: StateFlow<Boolean> = mutableMerged.asStateFlow()

    private val mutableNotices = Channel<AccountNotice>(Channel.BUFFERED)
    val notices: Flow<AccountNotice> = mutableNotices.receiveAsFlow()

    init {
        viewModelScope.launch { returns.results.collect(::say) }
        viewModelScope.launch {
            var before: SyncStatus? = null
            accounts.state.collect { state ->
                val sync = (state as? AccountState.SignedIn)?.sync
                if (sync == SyncStatus.SYNCED && before == SyncStatus.MERGING) mutableMerged.value = true
                if (sync == null) mutableMerged.value = false
                before = sync
            }
        }
    }

    /** Signs in with [provider], or links it to the account signed in to. */
    fun signIn(
        provider: AccountProvider,
        system: ProviderSignIn,
    ) = run(AccountTask.SignIn(provider)) {
        // Two random UUIDs: a token asked for by anyone else does not have it.
        val nonce = Uuid.random().toHexString() + Uuid.random().toHexString()
        when (val answer = system.token(provider, nonce)) {
            is SystemAnswer.Token -> accounts.signIn(provider, answer.token)
            SystemAnswer.Cancelled -> AccountResult.CANCELLED
            SystemAnswer.Unsupported -> browse(provider, system)
        }
    }

    private suspend fun browse(
        provider: AccountProvider,
        system: ProviderSignIn,
    ): AccountResult {
        val page = accounts.page(provider) ?: return AccountResult.OFFLINE
        return system.browse(page)?.let { accounts.finish(it) } ?: AccountResult.CANCELLED
    }

    fun sync() = accounts.sync()

    fun ask(question: AccountQuestion) {
        mutableQuestion.value = question
    }

    fun dismiss() {
        mutableQuestion.value = null
    }

    fun signOut(erase: Boolean) = run(AccountTask.Leave) { accounts.signOut(erase) }

    fun delete() =
        run(AccountTask.Leave) {
            accounts.delete().also { if (it == AccountResult.DONE) mutableNotices.send(AccountNotice.DELETED) }
        }

    fun takeOver(replaces: Boolean) =
        run(AccountTask.Leave) {
            accounts.takeOver(replaces)
            AccountResult.DONE
        }

    private fun run(
        task: AccountTask,
        block: suspend () -> AccountResult,
    ) {
        if (mutableTask.value != null) return
        mutableTask.value = task
        viewModelScope.launch {
            try {
                val result = attemptOrNull(block) { logger.w(it) { "Could not finish $task" } }
                mutableQuestion.value = null
                say(result ?: AccountResult.FAILED)
            } finally {
                mutableTask.value = null
            }
        }
    }

    private suspend fun say(result: AccountResult) {
        val notice =
            when (result) {
                AccountResult.DONE, AccountResult.CANCELLED -> return
                AccountResult.OFFLINE -> AccountNotice.OFFLINE
                AccountResult.FAILED -> AccountNotice.FAILED
                AccountResult.TAKEN -> AccountNotice.TAKEN
                AccountResult.UNSENT -> AccountNotice.UNSENT
            }
        mutableNotices.send(notice)
    }
}

internal sealed interface AccountTask {
    data class SignIn(
        val provider: AccountProvider,
    ) : AccountTask

    /** Signing out, deleting the account, or choosing whose data stays here. */
    data object Leave : AccountTask
}

internal enum class AccountQuestion { SIGN_OUT, DELETE }

internal enum class AccountNotice { OFFLINE, FAILED, TAKEN, UNSENT, DELETED }
