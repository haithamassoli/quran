package com.haithamassoli.aywabayan.core.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * The state with the next push in it, if this device changed anything. Store it before sending: what was sent has to be
 * known even if the app dies before the answer.
 */
fun SyncState.preparing(
    held: SyncRows,
    newId: () -> String,
): SyncState {
    if (pending != null) return this
    val changed =
        held.mapNotNull { (key, value) ->
            val base = rows[key]
            if (base?.hash == fingerprint(value)) null else SyncChange(key, base?.rev ?: 0, value.toString())
        }
    val gone =
        rows.mapNotNull { (key, base) ->
            if (key in held || base.hash == null || base.hash == NOT_HELD) null else SyncChange(key, base.rev, null)
        }
    val all = (changed + gone).sortedBy { it.key }
    return if (all.isEmpty()) this else copy(pending = SyncPush(newId(), all.take(SYNC_BATCH)))
}

/** Whether something here is not on the server yet. */
fun SyncState.waiting(held: SyncRows): Boolean = preparing(held) { "" }.pending != null

/**
 * What the [answer] changes here. [held] is the data as it is now, read in the transaction that writes the result: the
 * reader may have gone on while the request was under way, and what they did since is one more change to merge.
 */
fun SyncState.received(
    held: SyncRows,
    answer: SyncAnswer,
): SyncReceived = Receiving(this, held, answer).result()

private class Receiving(
    private val state: SyncState,
    held: SyncRows,
    private val answer: SyncAnswer,
) {
    private val bases = state.rows.toMutableMap()
    private val here = held.toMutableMap()
    private val changes = mutableMapOf<String, JsonElement?>()

    fun result(): SyncReceived {
        for (sent in state.pending?.rows.orEmpty()) {
            val rev = answer.accepted[sent.key]
            if (rev != null) bases[sent.key] = baseOf(sent.key, rev, sent.value?.let(::parsed))
        }
        for (row in answer.rows) {
            val known = bases[row.key]
            if (known == null || known.rev < row.rev) take(row, known)
        }
        return SyncReceived(changes, SyncState(answer.cursor, bases, state.met || !answer.more))
    }

    private fun take(
        row: SyncRemote,
        base: SyncBase?,
    ) {
        val remote = row.value?.let { readRow(row.key, it) }
        if (row.value != null && remote == null) {
            bases[row.key] = SyncBase(row.rev, NOT_HELD)
            return
        }
        bases[row.key] = baseOf(row.key, row.rev, remote)
        val local = here[row.key]
        if (local == remote || untouched(local, base)) {
            write(row.key, remote)
        } else {
            val merge = merged(row.key, MergeSides(state.met, base?.value, local, remote), here)
            write(row.key, merge.value)
            for ((key, value) in merge.others) write(key, value)
        }
    }

    /** Nothing was done to the row here since both sides had the [base]. */
    private fun untouched(
        local: JsonElement?,
        base: SyncBase?,
    ): Boolean = if (local == null) base?.hash.isNone else base?.hash == fingerprint(local)

    private fun write(
        key: String,
        value: JsonElement?,
    ) {
        if (value == here[key]) return
        if (value == null) here.remove(key) else here[key] = value
        changes[key] = value
    }
}

/**
 * The state once the changes are written and the data read again as [held]. A store may keep a row otherwise than it
 * came (a list it keeps short, a place it does not know); taken as the reader's change, that would travel between two
 * devices for ever.
 */
fun SyncReceived.settled(held: SyncRows): SyncState {
    // Only what was taken as it came: a merge of two changes still has to be sent.
    val taken = changes.filter { (key, value) -> value != null && state.rows[key]?.hash == fingerprint(value) }
    val kept =
        taken.mapValues { (key, _) ->
            state.rows.getValue(key).copy(hash = held[key]?.let(::fingerprint) ?: NOT_HELD)
        }
    return state.copy(rows = state.rows + kept)
}

private val String?.isNone: Boolean get() = this == null || this == NOT_HELD

private fun baseOf(
    key: String,
    rev: Long,
    value: JsonElement?,
) = SyncBase(rev, value?.let(::fingerprint), value.takeIf { keepsBase(key) })

private fun parsed(text: String): JsonElement = Json.parseToJsonElement(text)
