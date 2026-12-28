package com.haithamassoli.aywabayan.core.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/*
 * How a reader's devices keep the same data (docs/internals/sync.md).
 *
 * The data stays in the stores each app has. For the account it is seen as rows: a key, `star/2:255`, and a small JSON
 * value. Beside its data a device keeps what it last agreed on with the server for each row ([SyncState]), and compares:
 * a row that differs was changed here, a row that is gone was deleted here. So nothing that writes the data has to know
 * of the account, and no write can be forgotten.
 *
 * A row the server has changed since is never overwritten: the server refuses it, and the device merges the two changes
 * to the version both began from ([merged]).
 */

/**
 * Rows that are read and written together with their own [SyncState], in one transaction of one store. That is what
 * keeps a crash between the two from counting a change twice, so a space never spans two stores.
 */
@Serializable
enum class SyncSpace {
    /** Bookmarks, stars and notes. */
    @SerialName("library")
    LIBRARY,

    /** Highlights and notes on passages of the tafsirs. */
    @SerialName("passages")
    PASSAGES,

    /** What is memorized, the daily portions, the practice, where the reader stopped, and the starred voices. */
    @SerialName("record")
    RECORD,
}

/** What a device holds of a space: each row's value by its key. */
typealias SyncRows = Map<String, JsonElement>

/** What this device and the server last agreed on, for one space of one account. */
@Serializable
data class SyncState(
    /** Every change of the server up to this one is here. */
    val cursor: Long = 0,
    /** Which data of the account [cursor] and the revisions are of: [SyncAnswer.epoch]. */
    val epoch: String? = null,
    /** What the server remembers this device's last push by: given by the app, or else the id of the first push. */
    val device: String? = null,
    val rows: Map<String, SyncBase> = emptyMap(),
    /**
     * The device has met the account: everything of either is in the other. From then on a row with no [SyncBase] is new
     * on both sides (a day read on two phones); before, both may have it from one backup file, and adding up would count
     * it twice.
     */
    val met: Boolean = false,
    /**
     * What was sent and not answered yet. It is sent again exactly as it is, by its id, until it is: a phone that lost
     * the answer cannot tell whether its minutes were counted, and only the server can.
     */
    val pending: SyncPush? = null,
)

/** A row as both sides last had it. */
@Serializable
data class SyncBase(
    val rev: Long,
    /** [fingerprint] of the value here; `null` when both sides deleted it, [NOT_HELD] when this device has no place for it. */
    val hash: String?,
    /** The value itself, only for the rows whose merge has to know what each side added ([keepsBase]). */
    val value: JsonElement? = null,
)

@Serializable
data class SyncPush(
    val id: String,
    val device: String,
    val rows: List<SyncChange>,
)

/** [value] `null` deletes the row. [base] is the revision the change began from, 0 for a row the server never had. */
@Serializable
data class SyncChange(
    val key: String,
    val base: Long,
    val value: String?,
)

/** One space of the body of `sync:exchange`. */
@Serializable
data class SyncRequest(
    val space: SyncSpace,
    val cursor: Long,
    val epoch: String? = null,
    val push: SyncPush? = null,
)

/** The server's answer for one space. */
@Serializable
data class SyncAnswer(
    val space: SyncSpace,
    /** The new revisions of the pushed rows it took; the others are among [rows] as they are there now. */
    val accepted: Map<String, Long> = emptyMap(),
    val rows: List<SyncRemote> = emptyList(),
    /** The device is up to date with this revision. */
    val cursor: Long,
    /** There are more rows to ask for. */
    val more: Boolean = false,
    /** The id of the account's data; `null` before there is any. It changes when the data was deleted and began anew. */
    val epoch: String? = null,
    /** The device kept up with data that is gone: it has to meet the account again. */
    val restart: Boolean = false,
    /** Why the server took nothing of the push, `full` or `too-large`: it would refuse the same push for ever. */
    val limit: String? = null,
)

@Serializable
data class SyncRemote(
    val key: String,
    val rev: Long,
    val value: String?,
)

/** What [received] makes of an answer: the rows to write here (`null` deletes), and the state to store with them. */
data class SyncReceived(
    val changes: Map<String, JsonElement?>,
    val state: SyncState,
    /** [SyncAnswer.more]. */
    val more: Boolean,
)

/**
 * The version of the rows' format. A device sends its own and the server remembers the newest that wrote to the
 * account. An older app is then told to update rather than handed rows it would write back without what it does not know:
 * raise it with **every** field or kind of row added to what is synced.
 */
const val SYNC_VERSION = 5

/** The most rows sent at once. */
const val SYNC_BATCH = 200

/** The most characters sent at once; a longer row goes alone. */
internal const val SYNC_BATCH_CHARS = 512 * 1024

/** [SyncBase.hash] of a row the server has and this device cannot keep: neither sent back nor taken for deleted. */
internal const val NOT_HELD = "!"

/** Defaults are left out, so that a value reads the same from every platform. */
internal val syncJson =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    }

fun encodeSyncState(state: SyncState): String = syncJson.encodeToString(SyncState.serializer(), state)

/** `null` for a text no version wrote. The device then starts over: it merges as on the first day and loses nothing. */
fun decodeSyncState(text: String): SyncState? =
    try {
        syncJson.decodeFromString(SyncState.serializer(), text)
    } catch (_: IllegalArgumentException) {
        // SerializationException is one.
        null
    }

/** 64 bits of FNV-1a, in two halves of 32 because a Long is slow in JavaScript. Tells rows apart, protects nothing. */
internal fun fingerprint(value: JsonElement): String {
    var a = FNV_OFFSET
    var b = FNV_OTHER
    for (char in value.toString()) {
        a = (a xor char.code) * FNV_PRIME
        b = (b xor (char.code + 1)) * FNV_OTHER_PRIME
    }
    return a.toUInt().toString(HEX) + "-" + b.toUInt().toString(HEX)
}

private const val HEX = 16
private const val FNV_OFFSET = -2128831035
private const val FNV_PRIME = 16777619
private const val FNV_OTHER = 84696351
private const val FNV_OTHER_PRIME = 709607
