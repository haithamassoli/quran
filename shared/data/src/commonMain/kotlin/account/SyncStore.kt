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
}

/** What to ask the server for this space, with what changed here. */
internal suspend fun SyncStore.request(account: String): SyncRequest =
    transaction(account) {
        val before = state()
        val state = before.preparing(held()) { Uuid.random().toHexString() }
        if (state != before) write(state)
        SyncRequest(space, state.cursor, state.pending)
    }

/** Takes the [answer]; true when the server has more, or this device has. */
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
        answer.more || state.waiting(now)
    }

internal suspend fun SyncStore.waiting(account: String): Boolean = transaction(account) { state().waiting(held()) }
