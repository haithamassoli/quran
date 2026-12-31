package com.haithamassoli.aywabayan.data.account

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * The account and the sync of a phone (docs/internals/sync.md). Whatever happens to a request, the reader's data is
 * already in its store, so nothing here is told as a failure but where the reader asked for it.
 */
internal class LocalAccountRepository(
    private val api: AccountApi,
    vault: Vault,
    device: DataStore<Preferences>,
    private val stores: List<SyncStore>,
    /** Outlives the screens: a sync goes on after the reader left the settings. */
    private val scope: CoroutineScope,
    /** Erases what the app keeps of the reader that no store of the sync has. */
    private val eraseRest: suspend () -> Unit,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    /** How long a reader who signs out waits for the rest to be sent. */
    private val sentWithin: Duration = 2.minutes,
) : AccountRepository {
    private val sessions = Sessions(api, vault, device, now)
    internal val syncs = AccountSync(api, sessions, stores, now)
    private val signIns = SignIns(api, sessions, syncs, scope)
    override val state: StateFlow<AccountState> = syncs.state.asStateFlow()

    private val front = MutableStateFlow(false)

    init {
        scope.launch {
            syncs.lock.withLock {
                val kept = quietly { sessions.load() }
                syncs.state.value = if (kept == null) AccountState.SignedOut else syncs.before(kept.user)
            }
            for (store in stores) launch { syncs.follow(store) }
            launch { syncs.retry(front) }
        }
    }

    // Signing in

    override suspend fun signIn(
        provider: AccountProvider,
        token: SystemToken,
    ): AccountResult = signIns.signIn(provider, token)

    override suspend fun page(provider: AccountProvider): String? = signIns.page(provider)

    override suspend fun finish(address: String): AccountResult = signIns.finish(address)

    override suspend fun takeOver(replaces: Boolean) {
        syncs.lock.withLock {
            val user = sessions.current?.user ?: return
            // Whatever could not be done is asked for again: the state is of what the stores say.
            quietly {
                for (store in stores) {
                    if (store.account() != user.id) {
                        if (replaces) store.erase() else store.forget()
                    }
                }
                if (replaces) eraseRest()
            }
            syncs.state.value = syncs.before(user)
        }
        sync()
    }

    // Leaving

    override suspend fun signOut(erase: Boolean): AccountResult =
        trying {
            if (erase) {
                // On a slow line it may take far longer than a dialog can wait, and goes on after it.
                val sending = scope.launch { syncs.run() }
                withTimeoutOrNull(sentWithin) { sending.join() } ?: return@trying AccountResult.UNSENT
            }
            // Half of it would leave a reader's data to the next one.
            withContext(NonCancellable) { syncs.leaving.insteadOfSync { sessions.current?.let { signOut(it, erase) } } }
                ?: AccountResult.DONE
        }

    private suspend fun signOut(
        leaving: Session,
        erase: Boolean,
    ): AccountResult {
        val synced = syncs.signedIn?.sync == SyncStatus.SYNCED
        if (erase && !(synced && syncs.eraseSent(leaving.user.id))) {
            sync()
            return AccountResult.UNSENT
        }
        if (erase) eraseRest()
        leave()
        // Here it is over either way.
        scope.launch { quietly { api.leave(leaving) } }
        return AccountResult.DONE
    }

    override suspend fun delete(): AccountResult =
        trying {
            withContext(NonCancellable) {
                syncs.leaving.insteadOfSync {
                    sessions.current?.let { leaving ->
                        api.leave(leaving, account = true)
                        stores.forEach { it.forget() }
                        leave()
                    }
                }
            }
            AccountResult.DONE
        }

    private suspend fun leave() {
        sessions.drop()
        syncs.state.value = AccountState.SignedOut
    }

    // The sync

    override fun sync() {
        scope.launch { syncs.run() }
    }

    override fun opened() {
        front.value = true
        scope.launch {
            // The app opens while the session is still being read, and with it when the last sync was.
            state.first { it != AccountState.Loading }
            val due: suspend () -> Boolean = {
                // Less than nothing once the clock was set back: how long ago the last sync was is not known then.
                val age = now() - (syncs.signedIn?.syncedAt ?: 0)
                // Where a process was ended as it erased the data to sign out, which the account then fills again.
                val halfErased = syncs.signedIn?.sync == SyncStatus.MERGING
                // What a process that was ended left unsent is no change to those who follow the stores.
                age !in 0..OPENED_AGAIN.inWholeMilliseconds || halfErased || syncs.hasNews()
            }
            when {
                due() -> syncs.run(due)

                // The settings show the providers, which the first sync of a process asks for.
                syncs.signedIn?.providers == null -> syncs.learnProviders()
            }
        }
    }

    override fun left() {
        front.value = false
        scope.launch { inBackgroundTime { if (syncs.hasNews()) syncs.run() } }
    }

    private companion object {
        val OPENED_AGAIN = 1.minutes
    }
}

/** For a build without a server: the settings show no account. */
internal object NoAccountRepository : AccountRepository {
    override val state: StateFlow<AccountState> = MutableStateFlow(AccountState.Unavailable)

    override suspend fun signIn(
        provider: AccountProvider,
        token: SystemToken,
    ) = AccountResult.FAILED

    override suspend fun page(provider: AccountProvider): String? = null

    override suspend fun finish(address: String) = AccountResult.FAILED

    override suspend fun takeOver(replaces: Boolean) = Unit

    override suspend fun signOut(erase: Boolean) = AccountResult.FAILED

    override suspend fun delete() = AccountResult.FAILED

    override fun sync() = Unit

    override fun opened() = Unit

    override fun left() = Unit
}

/** Runs [block] though the app went to the back, for as long as the system lets it. */
internal expect suspend fun inBackgroundTime(block: suspend () -> Unit)
