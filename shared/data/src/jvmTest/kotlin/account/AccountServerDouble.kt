package com.haithamassoli.aywabayan.data.account

import com.haithamassoli.aywabayan.core.sync.SyncAnswer
import com.haithamassoli.aywabayan.core.sync.SyncPush
import com.haithamassoli.aywabayan.core.sync.SyncRemote
import com.haithamassoli.aywabayan.core.sync.SyncRequest
import com.haithamassoli.aywabayan.core.sync.SyncSpace
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException

/**
 * The answers of `packages/backend/convex`, in memory. A reader's identity token is their id, and so is their session, and
 * the code the browser brings back.
 */
internal class AccountServerDouble {
    var offline = false

    /** The next push is taken and its answer lost on the way. */
    var losesAnswer = false

    /** What `sync:exchange` fails with. */
    var failure: String? = null
    var sessionsEnded = false
    val deleted = mutableListOf<String>()

    /** What `list-accounts` answers a reader. */
    var providers: suspend (user: String) -> List<String> = { listOf("apple", "credential") }

    /** How often `sync:exchange` was asked for. */
    var exchanges = 0
        private set

    /** What happens while the server has the request of a sync. */
    var exchanging: suspend () -> Unit = {}

    /** How long the app waits for the last answer of each address. */
    val limits = mutableMapOf<String, HttpTimeoutConfig?>()

    /** The accounts' data: by reader and space, then by key. */
    private val rows = mutableMapOf<Pair<String, SyncSpace>, MutableMap<String, SyncRemote>>()
    private val epochs = mutableMapOf<Pair<String, SyncSpace>, String>()

    /** The last push of each device, and what it was answered. */
    private val receipts = mutableMapOf<String, Pair<String, Map<String, Long>>>()
    private var rev = 0L

    /** The space the server has no more room for. */
    var full: SyncSpace? = null

    /** Which accounts went up in another, and in which. */
    val joined = mutableMapOf<String, String>()

    /** As a deletion of the account does that never came to its end. */
    fun wipe(user: String) {
        rows.keys.removeAll { it.first == user }
        epochs.keys.removeAll { it.first == user }
    }

    fun held(
        user: String,
        space: SyncSpace,
    ): Map<String, String> =
        rows[user to space].orEmpty().mapNotNull { (key, row) -> row.value?.let { key to it } }.toMap()

    fun api() =
        AccountApi(
            AccountServer(deployment = "test", scheme = "aywabayan"),
            lazyOf(HttpClient(MockEngine { answer(it) })),
        )

    private suspend fun MockRequestHandleScope.answer(request: HttpRequestData): HttpResponseData {
        if (offline) throw IOException("No route to host")
        val bearer = request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ").orEmpty()
        val text = request.body.toByteArray().decodeToString()
        val sent = if (text.isEmpty()) JsonObject(emptyMap()) else Json.parseToJsonElement(text).jsonObject
        val path = request.url.encodedPath
        limits[path] = request.getCapabilityOrNull(HttpTimeoutCapability)
        return when {
            path.endsWith("/sign-in/social") -> signIn(sent)
            path.endsWith("/phone/session") -> session(sent.text("code"))
            sessionsEnded -> respond("{}", HttpStatusCode.Unauthorized)
            path.endsWith("/join-account") -> join(bearer, sent.text("token"))
            path.endsWith("/convex/token") -> respond("""{"token":"$bearer"}""")
            path.endsWith("/list-accounts") -> accounts(bearer)
            path.endsWith("/api/mutation") -> mutation(bearer, sent)
            else -> respond("""{"success":true}""").also { if (path.endsWith("/delete-user")) delete(bearer) }
        }
    }

    private suspend fun MockRequestHandleScope.accounts(user: String) =
        respond(providers(user).joinToString(",", "[", "]") { """{"providerId":"$it"}""" })

    private fun MockRequestHandleScope.signIn(sent: JsonObject): HttpResponseData {
        val token = sent["idToken"] ?: return respond("""{"url":"https://provider.test"}""")
        return session(token.jsonObject.text("token"))
    }

    private fun MockRequestHandleScope.session(user: String) =
        respond("""{"token":"$user","user":{"id":"$user","name":"قارئ","email":"$user@test"}}""")

    private fun MockRequestHandleScope.join(
        bearer: String,
        other: String,
    ): HttpResponseData {
        if (rows.keys.any { it.first == other }) return respond("{}", HttpStatusCode.Conflict)
        joined[other] = bearer
        return respond("""{"joined":true}""")
    }

    private fun delete(user: String) {
        deleted += user
        wipe(user)
    }

    private suspend fun MockRequestHandleScope.mutation(
        bearer: String,
        sent: JsonObject,
    ): HttpResponseData {
        exchanges++
        exchanging()
        failure?.let { return respond("""{"status":"error","errorMessage":"","errorData":"$it"}""") }
        val spaces =
            sent
                .getValue("args")
                .jsonObject
                .getValue("spaces")
                .jsonArray
        val answers = spaces.map { exchange(bearer, Json.decodeFromJsonElement<SyncRequest>(it)) }
        if (losesAnswer) {
            losesAnswer = false
            throw IOException("Connection reset")
        }
        return respond("""{"status":"success","value":${Json.encodeToString(Json.encodeToString(answers))}}""")
    }

    private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content

    private fun exchange(
        user: String,
        request: SyncRequest,
    ): SyncAnswer {
        val whose = user to request.space
        if (epochs[whose] != request.epoch && (request.epoch != null || request.cursor > 0)) {
            return SyncAnswer(request.space, cursor = 0, more = true, epoch = epochs[whose], restart = true)
        }
        val limit = "full".takeIf { request.push != null && request.space == full }
        val accepted =
            request.push
                ?.takeIf { limit == null }
                ?.let { take(whose, it) }
                .orEmpty()
        val pushed = if (limit == null) request.push?.rows.orEmpty() else emptyList()
        val now = rows[whose].orEmpty()
        val news = now.values.filter { it.rev > request.cursor }
        val told = (news + pushed.mapNotNull { now[it.key] }).distinct().filter { accepted[it.key] != it.rev }
        val epoch = epochs[whose]
        return SyncAnswer(request.space, accepted, told, if (epoch == null) 0 else rev, epoch = epoch, limit = limit)
    }

    private fun take(
        whose: Pair<String, SyncSpace>,
        push: SyncPush,
    ): Map<String, Long> {
        val receipt = "${whose.second} ${push.device}"
        receipts[receipt]?.let { (id, accepted) -> if (id == push.id) return accepted }
        epochs.getOrPut(whose) { "epoch-${++rev}" }
        val held = rows.getOrPut(whose) { mutableMapOf() }
        val accepted =
            push.rows.filter { (held[it.key]?.rev ?: it.base) == it.base }.associate { change ->
                held[change.key] = SyncRemote(change.key, ++rev, change.value)
                change.key to rev
            }
        receipts[receipt] = push.id to accepted
        return accepted
    }
}
