package com.haithamassoli.aywabayan.data.account

import com.haithamassoli.aywabayan.core.sync.SyncAnswer
import com.haithamassoli.aywabayan.core.sync.SyncRequest
import com.haithamassoli.aywabayan.core.sync.SyncSpace
import com.haithamassoli.aywabayan.data.account.AccountFailure.Reason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The syncs of the account signed in to, and the [state] they leave it in. */
internal class AccountSync(
    private val api: AccountApi,
    private val sessions: Sessions,
    private val stores: List<SyncStore>,
    private val now: () -> Long,
) {
    val state = MutableStateFlow<AccountState>(AccountState.Loading)

    /** One at a time: signing in or out, and each sync. */
    val lock = Mutex()

    val signedIn get() = state.value as? AccountState.SignedIn

    /** The account before a sync ran, with what is known of the last one. */
    suspend fun before(user: AccountUser): AccountState.SignedIn {
        val accounts = stores.map { it.account() }
        val status =
            when {
                accounts.any { it != null && it != user.id } -> SyncStatus.OTHER_ACCOUNT
                accounts.any { it == null } -> SyncStatus.MERGING
                else -> SyncStatus.SYNCED
            }
        return AccountState.SignedIn(user, status, sessions.syncedAt())
    }

    /** Sends what changes in [store], a while after the first of the changes: a recitation makes many. */
    suspend fun follow(store: SyncStore) {
        store.changes.conflate().collect {
            delay(store.patience)
            if (hasNews(store)) run()
        }
    }

    /** Tries a sync that failed again, as long as the app is in [front]: the connection may be back. */
    suspend fun retry(front: StateFlow<Boolean>) {
        while (true) {
            state.first { it is AccountState.SignedIn && it.sync in TRIED_AGAIN }
            front.first { it }
            delay(RETRY_AFTER)
            if (front.value && signedIn?.sync in TRIED_AGAIN) run()
        }
    }

    suspend fun hasNews(vararg of: SyncStore = stores.toTypedArray()): Boolean {
        val user = sessions.current?.user ?: return false
        return quietly { of.any { it.account() == user.id && it.waiting(user.id) } } ?: false
    }

    /** One sync, whole; what became of it is in [state]. */
    suspend fun run() =
        lock.withLock {
            val shown = signedIn ?: return@withLock
            if (shown.sync in WAITS_FOR_READER) return@withLock
            val first = stores.any { it.account() == null } || shown.sync == SyncStatus.MERGING
            show { it.copy(sync = if (first) SyncStatus.MERGING else SyncStatus.SYNCING) }
            try {
                exchange(shown.user.id)
                val at = now()
                sessions.synced(at)
                show { it.copy(sync = SyncStatus.SYNCED, syncedAt = at) }
                if (shown.providers == null) learnProviders()
            } catch (error: CancellationException) {
                throw error
            } catch (
                // The server's answers, Room and DataStore each fail in their own way. The data is in its store either
                // way, and the next sync goes on from what was agreed.
                @Suppress("TooGenericExceptionCaught") error: Exception,
            ) {
                show { it.copy(sync = statusOf(error)) }
            }
        }

    private suspend fun exchange(account: String) {
        var asking = stores
        // Each round takes a batch off what is left on one side; a bound all the same, against two that never agree.
        repeat(MAX_ROUNDS) {
            val requests = asking.map { it.request(account) }
            val answers = answersTo(requests).associateBy { it.space }
            asking =
                asking.filter { store ->
                    store.receive(account, answers[store.space] ?: throw AccountFailure(Reason.SERVER))
                }
            if (asking.isEmpty()) return
        }
        throw AccountFailure(Reason.SERVER)
    }

    private suspend fun answersTo(requests: List<SyncRequest>): List<SyncAnswer> =
        try {
            api.exchange(sessions.jwt(), requests)
        } catch (error: AccountFailure) {
            if (error.reason != Reason.SIGNED_OUT) throw error
            // It may be the hour that ended rather than the session, which only the request for another tells.
            sessions.forgetJwt()
            api.exchange(sessions.jwt(), requests)
        }

    suspend fun learnProviders() {
        val current = sessions.current ?: return
        quietly { api.providers(current) }?.let { found -> show { it.copy(providers = found) } }
    }

    fun show(change: (AccountState.SignedIn) -> AccountState.SignedIn) =
        state.update { if (it is AccountState.SignedIn) change(it) else it }

    private companion object {
        val WAITS_FOR_READER = setOf(SyncStatus.OTHER_ACCOUNT, SyncStatus.SESSION_ENDED, SyncStatus.OUTDATED)
        val TRIED_AGAIN = setOf(SyncStatus.OFFLINE, SyncStatus.FAILED)
        val RETRY_AFTER = 1.minutes
        const val MAX_ROUNDS = 500
    }
}

/**
 * The record changes with every page and every half minute of reading; what it holds is worth sending when the reader
 * leaves, and in between only against a phone that dies.
 */
private val SyncStore.patience: Duration
    get() = if (space == SyncSpace.RECORD) 10.minutes else 5.seconds

private fun statusOf(error: Exception): SyncStatus =
    when ((error as? AccountFailure)?.reason) {
        Reason.OFFLINE -> SyncStatus.OFFLINE
        Reason.SIGNED_OUT -> SyncStatus.SESSION_ENDED
        Reason.OUTDATED -> SyncStatus.OUTDATED
        else -> SyncStatus.FAILED
    }

/** For what the reader did not ask for: `null` when it failed. */
internal inline fun <T> quietly(block: () -> T): T? =
    try {
        block()
    } catch (_: AccountFailure) {
        null
    }
