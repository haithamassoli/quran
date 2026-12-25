package com.haithamassoli.aywabayan.data.account

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.haithamassoli.aywabayan.data.account.AccountFailure.Reason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.encodeUtf8
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.uuid.Uuid

/**
 * The account and the sync of a phone (docs/sync.md). Whatever happens to a request, the reader's data is already in its
 * store, so nothing here is told as a failure but where the reader asked for it.
 */
internal class LocalAccountRepository(
    private val api: AccountApi,
    vault: Vault,
    device: DataStore<Preferences>,
    private val stores: List<SyncStore>,
    /** Outlives the screens: a sync goes on after the reader left the settings. */
    private val scope: CoroutineScope,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : AccountRepository {
    private val sessions = Sessions(api, vault, device, now)
    internal val syncs = AccountSync(api, sessions, stores, now)
    override val state: StateFlow<AccountState> = syncs.state.asStateFlow()

    private val front = MutableStateFlow(false)

    /** The session a request may be made with: one that ended is entered again rather than added to. */
    private val session get() = sessions.current.takeUnless { syncs.signedIn?.sync == SyncStatus.SESSION_ENDED }

    init {
        scope.launch {
            syncs.lock.withLock {
                val kept = sessions.load()
                syncs.state.value = if (kept == null) AccountState.SignedOut else syncs.before(kept.user)
            }
            for (store in stores) launch { syncs.follow(store) }
            launch { syncs.retry(front) }
            syncs.run()
        }
    }

    // Signing in

    override suspend fun signIn(
        provider: AccountProvider,
        token: SystemToken,
    ): AccountResult =
        trying {
            val current = session
            if (current == null) enter(api.signIn(provider, token)) else api.link(current, provider, token)
            token.appleCode?.let { code -> scope.launch { quietly { api.keepAppleCode(sessions.jwt(), code) } } }
            syncs.learnProviders()
        }

    override suspend fun page(provider: AccountProvider): String? {
        val secret = Uuid.random().toHexString() + Uuid.random().toHexString()
        val challenge =
            secret
                .encodeUtf8()
                .sha256()
                .base64Url()
                .trimEnd('=')
        return quietly { api.page(provider, challenge, session) }?.also { sessions.begin(secret) }
    }

    override suspend fun finish(address: String): AccountResult {
        val answer = address.substringAfter("://signed-in?", "")
        // Any app can open such an address: without a sign-in that began here it says nothing.
        val secret = if (answer.isEmpty()) null else sessions.takeSecret()
        return when {
            secret == null -> AccountResult.CANCELLED

            answer == "linked=1" -> trying { syncs.learnProviders() }

            answer == "error=taken" -> AccountResult.TAKEN

            answer.startsWith("code=") -> trying { enter(api.claim(answer.removePrefix("code="), secret)) }

            // The reader closed the provider's page, or it refused them.
            else -> AccountResult.CANCELLED
        }
    }

    private suspend fun enter(entered: Session) =
        withContext(NonCancellable) {
            syncs.lock.withLock {
                sessions.keep(entered)
                syncs.state.value = syncs.before(entered.user)
            }
            sync()
        }

    override suspend fun takeOver(replaces: Boolean) {
        syncs.lock.withLock {
            val user = sessions.current?.user ?: return
            for (store in stores) {
                if (store.account() != user.id) {
                    if (replaces) store.erase() else store.forget()
                }
            }
            syncs.show { it.copy(sync = SyncStatus.MERGING) }
        }
        sync()
    }

    // Leaving

    override suspend fun signOut(erase: Boolean): AccountResult =
        trying {
            if (erase) syncs.run()
            syncs.lock.withLock {
                val leaving = sessions.current ?: return@trying
                val synced = syncs.signedIn?.sync == SyncStatus.SYNCED
                if (erase && (!synced || stores.any { it.waiting(leaving.user.id) })) return AccountResult.UNSENT
                quietly { api.signOut(leaving) }
                if (erase) stores.forEach { it.erase() }
                leave()
            }
        }

    override suspend fun delete(): AccountResult =
        trying {
            syncs.lock.withLock {
                val leaving = sessions.current ?: return@trying
                api.delete(leaving)
                stores.forEach { it.forget() }
                leave()
            }
        }

    private suspend fun leave() =
        withContext(NonCancellable) {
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
            val last = syncs.signedIn?.syncedAt ?: 0
            if (now() - last > OPENED_AGAIN.inWholeMilliseconds) syncs.run()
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

private inline fun trying(block: () -> Unit): AccountResult =
    try {
        block()
        AccountResult.DONE
    } catch (error: AccountFailure) {
        when (error.reason) {
            Reason.OFFLINE -> AccountResult.OFFLINE
            Reason.TAKEN -> AccountResult.TAKEN
            else -> AccountResult.FAILED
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
