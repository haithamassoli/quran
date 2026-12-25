package com.haithamassoli.aywabayan.data.account

import com.haithamassoli.aywabayan.core.sync.SyncAnswer
import com.haithamassoli.aywabayan.core.sync.SyncRequest
import com.haithamassoli.aywabayan.core.sync.SyncRows
import com.haithamassoli.aywabayan.core.sync.SyncSpace
import com.haithamassoli.aywabayan.core.sync.SyncState
import com.haithamassoli.aywabayan.core.sync.preparing
import com.haithamassoli.aywabayan.core.sync.received
import com.haithamassoli.aywabayan.core.sync.settled
import com.haithamassoli.aywabayan.core.sync.waiting
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonElement
import kotlin.uuid.Uuid

/** One [space] of the reader's data in the store that holds it, with its [SyncState] beside it. */
internal interface SyncStore {
    val space: SyncSpace

    /** Something in the space may have changed, by the reader or by the sync. */
    val changes: Flow<Unit>

    /** The account the data was last synced with; `null` when it never was. */
    suspend fun account(): String?

    /** Runs [block] with nothing else writing: all of it is kept, or none. */
    suspend fun <T> transaction(
        account: String,
        block: suspend SyncTransaction.() -> T,
    ): T

    /** The data stays and belongs to no account: the next one meets it anew. */
    suspend fun forget()

    /** Empties the space, as a new install has it. */
    suspend fun erase()
}

internal interface SyncTransaction {
    suspend fun held(): SyncRows

    suspend fun state(): SyncState

    suspend fun write(state: SyncState)

    /** `null` deletes the row. */
    suspend fun write(changes: Map<String, JsonElement?>)

    /** [SyncStore.erase]. */
    suspend fun erase()
}

/**
 * The state as this [install] may go on from it. A phone set up from another one's backup finds that one's, whose minutes
 * may have been sent after the backup was made: it meets the account anew, or they would count twice.
 */
private suspend fun SyncTransaction.stateOf(install: String): SyncState =
    state().let { if (it.device == install) it else SyncState(device = install) }

/** What to ask the server for this space, with what changed here when it [sends] too. */
internal suspend fun SyncStore.request(
    account: String,
    install: String,
    sends: Boolean,
): SyncRequest =
    transaction(account) {
        val before = stateOf(install)
        val state = if (sends) before.preparing(held()) { Uuid.random().toHexString() } else before
        if (state != state()) write(state)
        SyncRequest(space, state.cursor, state.epoch, state.pending)
    }

/** Takes the [answer]; true when this device has more to send. */
internal suspend fun SyncStore.receive(
    account: String,
    answer: SyncAnswer,
): Boolean =
    transaction(account) {
        val before = held()
        val received = state().received(before, answer)
        if (received.changes.isNotEmpty()) write(received.changes)
        // Read back rather than assumed: a store may keep a row otherwise than it came.
        val now = if (received.changes.isEmpty()) before else held()
        val state = received.settled(now)
        write(state)
        state.waiting(now)
    }

internal suspend fun SyncStore.waiting(
    account: String,
    install: String,
): Boolean = transaction(account) { stateOf(install).waiting(held()) }

/** Erases the space if the account has all of it, in one step: what the reader writes at that moment is kept. */
internal suspend fun SyncStore.eraseSent(
    account: String,
    install: String,
): Boolean =
    transaction(account) {
        val sent = !stateOf(install).waiting(held())
        if (sent) erase()
        sent
    }
