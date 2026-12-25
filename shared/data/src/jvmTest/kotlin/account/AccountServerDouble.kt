package com.haithamassoli.aywabayan.data.account

import com.haithamassoli.aywabayan.core.sync.SyncAnswer
import com.haithamassoli.aywabayan.core.sync.SyncRemote
import com.haithamassoli.aywabayan.core.sync.SyncRequest
import com.haithamassoli.aywabayan.core.sync.SyncSpace
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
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

/** The answers of `packages/backend/convex`, in memory. A reader's identity token is their id, and so is their session. */
internal class AccountServerDouble {
    var offline = false

    /** The next push is taken and its answer lost on the way. */
    var losesAnswer = false

    /** What `sync:exchange` fails with. */
    var failure: String? = null
    var sessionsEnded = false
    val deleted = mutableListOf<String>()

    /** The accounts' data: by reader and space, then by key. */
    private val rows = mutableMapOf<Pair<String, SyncSpace>, MutableMap<String, SyncRemote>>()
    private val receipts = mutableMapOf<String, Map<String, Long>>()
    private var rev = 0L

    fun held(
        user: String,
        space: SyncSpace,
    ): Map<String, String> =
        rows[user to space].orEmpty().mapNotNull { (key, row) -> row.value?.let { key to it } }.toMap()

    fun api() =
        AccountApi(
            AccountServer(deployment = "test", scheme = "aywabayan"),
            HttpClient(MockEngine { answer(it) }),
        )

    private suspend fun MockRequestHandleScope.answer(request: HttpRequestData): HttpResponseData {
        if (offline) throw IOException("No route to host")
        val bearer = request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")
        val body by lazy { request.body }
        val path = request.url.encodedPath
        return when {
            path.endsWith("/sign-in/social") -> {
                val sent = Json.parseToJsonElement(body.toByteArray().decodeToString()).jsonObject
                val user =
                    sent
                        .getValue("idToken")
                        .jsonObject
                        .getValue("token")
                        .jsonPrimitive.content
                respond(
                    """{"redirect":false,"token":"$user","user":{"id":"$user","name":"قارئ","email":"$user@test"}}""",
                )
            }

            sessionsEnded -> {
                respond("{}", HttpStatusCode.Unauthorized)
            }

            path.endsWith("/convex/token") -> {
                respond("""{"token":"$bearer"}""")
            }

            path.endsWith("/list-accounts") -> {
                respond("""[{"providerId":"apple"},{"providerId":"credential"}]""")
            }

            path.endsWith("/delete-user") -> {
                deleted += bearer!!
                rows.keys.removeAll { it.first == bearer }
                respond("""{"success":true}""")
            }

            path.endsWith("/api/mutation") -> {
                val sent = Json.parseToJsonElement(body.toByteArray().decodeToString()).jsonObject
                val spaces = (sent.getValue("args") as JsonObject).getValue("spaces").jsonArray
                failure?.let { return respond("""{"status":"error","errorMessage":"","errorData":"$it"}""") }
                val answers = spaces.map { exchange(bearer!!, Json.decodeFromJsonElement<SyncRequest>(it)) }
                if (losesAnswer) {
                    losesAnswer = false
                    throw IOException("Connection reset")
                }
                val value = Json.encodeToString(Json.encodeToString(answers))
                respond("""{"status":"success","value":$value}""")
            }

            else -> {
                respond("""{"success":true}""")
            }
        }
    }

    private fun exchange(
        user: String,
        request: SyncRequest,
    ): SyncAnswer {
        val held = rows.getOrPut(user to request.space) { mutableMapOf() }
        val accepted =
            request.push?.let { push ->
                receipts.getOrPut(push.id) {
                    push.rows
                        .filter { (held[it.key]?.rev ?: it.base) == it.base }
                        .associate { change ->
                            held[change.key] = SyncRemote(change.key, ++rev, change.value)
                            change.key to rev
                        }
                }
            }
        val refused =
            request.push
                ?.rows
                .orEmpty()
                .mapNotNull { held[it.key] }
        val news = held.values.filter { it.rev > request.cursor }
        val told = (news + refused).distinct().filter { accepted?.get(it.key) != it.rev }
        return SyncAnswer(request.space, accepted.orEmpty(), told, maxOf(rev, request.cursor))
    }
}
