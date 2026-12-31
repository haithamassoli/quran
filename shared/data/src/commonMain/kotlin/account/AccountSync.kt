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
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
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

    val leaving = Leaving(lock)

    val signedIn get() = state.value as? AccountState.SignedIn

    /** The account before a sync ran, with what is known of the last one. */
    suspend fun before(user: AccountUser): AccountState.SignedIn {
        val accounts = quietly { stores.map { it.account() } }
        val status =
            when {
                accounts == null -> SyncStatus.FAILED
                accounts.any { it != null && it != user.id } -> SyncStatus.OTHER_ACCOUNT
                accounts.any { it == null } -> SyncStatus.MERGING
                else -> SyncStatus.SYNCED
            }
        return AccountState.SignedIn(user, status, quietly { sessions.syncedAt() })
    }

    /** Sends what changes in [store], a while after the first of the changes: a recitation makes many. */
    suspend fun follow(store: SyncStore) {
        // A store that cannot be watched any more is still synced when the app opens and when the reader asks.
        quietly {
            store.changes.conflate().collect {
                delay(store.patience)
                if (hasNews(store)) run()
            }
        }
    }

    /**
     * Tries a sync that failed again, as long as the app is in [front]. The connection may be back at any minute; what the
     * server or a store refused is refused again most often, so that is asked ever more rarely.
     */
    suspend fun retry(front: StateFlow<Boolean>) {
        var wait = RETRY_AFTER
        while (true) {
            state.first { it is AccountState.SignedIn && it.sync in TRIED_AGAIN }
            front.first { it }
            delay(wait)
            if (front.value && signedIn?.sync in TRIED_AGAIN) run()
            wait = if (signedIn?.sync == SyncStatus.FAILED) (wait * 2).coerceAtMost(RETRY_AT_LAST) else RETRY_AFTER
        }
    }

    suspend fun hasNews(vararg of: SyncStore = stores.toTypedArray()): Boolean {
        val user = sessions.current?.user ?: return false
        return quietly { of.any { it.account() == user.id && it.waiting(user.id, sessions.install()) } } ?: false
    }

    /**
     * One sync, whole; what became of it is in [state]. It waits for the one before it, which may leave nothing that this
     * one was [due] for.
     */
    suspend fun run(due: suspend () -> Boolean = { true }) =
        lock.withLock {
            val shown = signedIn ?: return@withLock
            if (shown.sync in WAITS_FOR_READER || !due()) return@withLock
            try {
                val first = stores.any { it.account() == null } || shown.sync == SyncStatus.MERGING
                show { it.copy(sync = if (first) SyncStatus.MERGING else SyncStatus.SYNCING) }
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
        // What the server took nothing of still gets what is new there, and does not hold up the others.
        val refused = mutableSetOf<SyncStore>()
        var rounds = 0
        // Each round takes a batch off what is left on one side; a bound all the same, against two that never agree.
        while (asking.isNotEmpty() && rounds++ < MAX_ROUNDS) {
            val requests = asking.map { it.request(account, sessions.install(), sends = it !in refused) }
            val answers = leaving.unlessWaiting { answersTo(requests) }.associateBy { it.space }
            asking =
                asking.filter { store ->
                    val answer = answers[store.space] ?: throw AccountFailure(Reason.SERVER)
                    val waits = store.receive(account, answer)
                    if (answer.limit != null) refused += store
                    answer.more || (waits && store !in refused)
                }
        }
        if (asking.isNotEmpty() || refused.isNotEmpty()) throw AccountFailure(Reason.SERVER)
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

    /**
     * Erases what the stores have, all of which is in [account]; false when something was written just now. Each looks
     * again as it erases: one that was erased before another refused is filled from the account.
     */
    suspend fun eraseSent(account: String): Boolean =
        sessions.install().let { install ->
            stores.none { it.waiting(account, install) } && stores.all { it.eraseSent(account, install) }
        }

    /** Apple's code is good for five minutes, and without it the deletion of the account cannot end Apple's access. */
    suspend fun keepAppleCode(code: String) {
        for (wait in APPLE_CODE_WAITS) {
            delay(wait)
            if (quietly { api.keepAppleCode(sessions.jwt(), code) } != null) return
        }
    }

    /**
     * Asks for the ways into the account.
     *
     * @param again the reader has just added one. An answer from before that must not hide it, so any other is only taken
     *   while there is none.
     */
    suspend fun learnProviders(again: Boolean = false) {
        val current = sessions.current ?: return
        val found = quietly { api.providers(current) } ?: return
        show {
            // Another reader may have signed in before the answer came.
            if (it.user.id == current.user.id && (again || it.providers == null)) it.copy(providers = found) else it
        }
    }

    fun show(change: (AccountState.SignedIn) -> AccountState.SignedIn) =
        state.update { if (it is AccountState.SignedIn) change(it) else it }

    private companion object {
        val WAITS_FOR_READER = setOf(SyncStatus.OTHER_ACCOUNT, SyncStatus.SESSION_ENDED, SyncStatus.OUTDATED)
        val TRIED_AGAIN = setOf(SyncStatus.OFFLINE, SyncStatus.FAILED)
        val RETRY_AFTER = 1.minutes
        val RETRY_AT_LAST = 30.minutes
        val APPLE_CODE_WAITS = listOf(0.seconds, 5.seconds, 30.seconds, 2.minutes)
        const val MAX_ROUNDS = 500
    }
}

/** What a reader leaves the account with does not wait for a sync, which on a slow line can go on for many minutes. */
internal class Leaving(
    private val lock: Mutex,
) {
    private val waiting = MutableStateFlow(0)

    /**
     * Runs [block] once no sync does. One that waits for the server gives up, as if the connection were lost: what it was
     * sending is sent again by the next.
     */
    suspend fun <T> insteadOfSync(block: suspend () -> T): T {
        waiting.update { it + 1 }
        try {
            return lock.withLock { block() }
        } finally {
            waiting.update { it - 1 }
        }
    }

    /** The answer to [request], unless somebody waits in [insteadOfSync] or begins to. */
    suspend fun <T : Any> unlessWaiting(request: suspend () -> T): T =
        merge(flow<T?> { emit(request()) }, waiting.filter { it > 0 }.map { null }).first()
            ?: throw AccountFailure(Reason.OFFLINE)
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

/**
 * For what the reader did not ask for: `null` when it failed. The stores and the Keystore throw as well as the server's
 * requests, and nothing about the account may take the app down.
 */
internal inline fun <T> quietly(block: () -> T): T? =
    try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (
        // Each store has errors of its own.
        @Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception,
    ) {
        null
    }
