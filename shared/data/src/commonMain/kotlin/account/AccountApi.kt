package com.haithamassoli.aywabayan.data.account

import com.haithamassoli.aywabayan.core.sync.SYNC_VERSION
import com.haithamassoli.aywabayan.core.sync.SyncAnswer
import com.haithamassoli.aywabayan.core.sync.SyncRequest
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.retry
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.utils.unwrapCancellationException
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Why a request to the account's server came to nothing. */
internal class AccountFailure(
    val reason: Reason,
    cause: Throwable? = null,
) : Exception(reason.name, cause) {
    enum class Reason { OFFLINE, SIGNED_OUT, OUTDATED, TAKEN, SERVER }
}

@Serializable
internal data class Session(
    val token: String,
    val user: AccountUser,
)

/**
 * The requests of the sync (docs/internals/sync.md), each failing with an [AccountFailure].
 *
 * The [client] is opened by the first of them: the account is asked for while the app composes its first frame, and
 * most readers have none, so nothing would ever use it.
 */
internal class AccountApi(
    private val server: AccountServer,
    client: Lazy<HttpClient>,
) {
    private val client by client

    suspend fun signIn(
        provider: AccountProvider,
        token: SystemToken,
    ): Session = decode(client.postJson("$auth/sign-in/social") { signInBody(provider, token) })

    suspend fun link(
        session: Session,
        provider: AccountProvider,
        token: SystemToken,
    ) {
        client.postJson("$auth/link-social", session.token) { signInBody(provider, token) }
    }

    /** The provider's page, which comes back to the app with a code for whoever has the secret of [challenge]. */
    suspend fun page(
        provider: AccountProvider,
        challenge: String,
    ): String {
        val back = "${server.site}/phone/return?scheme=${server.scheme}&challenge=$challenge"
        val text =
            client.postJson("$auth/sign-in/social") {
                put("provider", provider.id)
                put("callbackURL", back)
                put("errorCallbackURL", back)
            }
        return decode<Page>(text).url
    }

    suspend fun claim(
        code: String,
        secret: String,
    ): Session =
        decode(
            client.postJson("${server.site}/phone/session") {
                put("code", code)
                put("secret", secret)
            },
        )

    /** The account of [other] goes up in the one of [session], if it has no data: what leads into it leads here then. */
    suspend fun join(
        session: Session,
        other: Session,
    ) {
        client.postJson("$auth/join-account", session.token) { put("token", other.token) }
    }

    /** What the functions of the server take for the session: good for an hour. */
    suspend fun jwt(session: Session): String =
        decode<Token>(call { client.get("$auth/convex/token") { bearerAuth(session.token) } }).token

    suspend fun exchange(
        jwt: String,
        spaces: List<SyncRequest>,
    ): List<SyncAnswer> {
        val text =
            client.postJson("${server.cloud}/api/mutation", jwt, HttpRequestBuilder::takesItsTime) {
                put("path", "sync:exchange")
                put("format", "json")
                putJsonObject("args") {
                    put("format", SYNC_VERSION)
                    put("spaces", json.encodeToJsonElement(spaces))
                }
            }
        val result = decode<Result>(text)
        if (result.value != null) return decode(result.value)
        throw AccountFailure(
            when ((result.errorData as? JsonPrimitive)?.content) {
                "signed-out" -> AccountFailure.Reason.SIGNED_OUT
                "outdated" -> AccountFailure.Reason.OUTDATED
                else -> AccountFailure.Reason.SERVER
            },
        )
    }

    suspend fun providers(session: Session): Set<AccountProvider> {
        val accounts: List<Linked> = decode(call { client.get("$auth/list-accounts") { bearerAuth(session.token) } })
        return accounts.mapNotNullTo(mutableSetOf()) { linked ->
            AccountProvider.entries.find { it.id == linked.providerId }
        }
    }

    suspend fun keepAppleCode(
        jwt: String,
        code: String,
    ) {
        val bundle = server.bundle ?: return
        client.postJson("${server.site}/phone/apple-code", jwt) {
            put("clientId", bundle)
            put("code", code)
        }
    }

    /** Ends the [session]; with [account] the account and all its data. */
    suspend fun leave(
        session: Session,
        account: Boolean = false,
    ) {
        client.postJson(if (account) "$auth/delete-user" else "$auth/sign-out", session.token)
    }

    private val auth get() = "${server.site}/api/auth"

    @Serializable
    private class Page(
        val url: String,
    )

    @Serializable
    private class Token(
        val token: String,
    )

    @Serializable
    private class Linked(
        val providerId: String,
    )

    @Serializable
    private class Result(
        val value: String? = null,
        val errorData: JsonElement? = null,
    )
}

private val json = Json { ignoreUnknownKeys = true }

private suspend fun HttpClient.postJson(
    url: String,
    bearer: String? = null,
    limits: HttpRequestBuilder.(body: String) -> Unit = {},
    body: JsonObjectBuilder.() -> Unit = {},
): String =
    call {
        post(url) {
            val text = buildJsonObject(body).toString()
            if (bearer != null) bearerAuth(bearer)
            contentType(ContentType.Application.Json)
            setBody(text)
            limits(text)
        }
    }

/**
 * For a sync: an answer has up to about a megabyte, and one cut off is asked for again from its beginning. So the request
 * ends when the line is silent, not after a time of its own; [LONGEST] is for one that never quite falls silent.
 *
 * Nothing comes while the [body] is on its way. The engines only see it leave for the system's buffers, which a slow line
 * takes long to empty, so a long one gets more time.
 */
private fun HttpRequestBuilder.takesItsTime(body: String) {
    val more = body.length / CHARS_IN_SILENCE
    timeout {
        requestTimeoutMillis = LONGEST.inWholeMilliseconds
        connectTimeoutMillis = SILENCE.inWholeMilliseconds
        socketTimeoutMillis = (SILENCE * (1 + more)).inWholeMilliseconds
    }
    retry {
        retryOnServerErrors(RETRIES)
        retryOnExceptionIf(RETRIES) { _, error ->
            when (error.unwrapCancellationException()) {
                // After [LONGEST] the line is too slow, and the same again would keep the radio on for as long.
                is HttpRequestTimeoutException, is CancellationException -> false

                // Another try may find a line where the last one held on to a dead one. A long body has waited long
                // enough by then.
                is SocketTimeoutException, is ConnectTimeoutException -> more == 0

                else -> true
            }
        }
        exponentialDelay()
    }
}

private val SILENCE = 30.seconds
private val LONGEST = 10.minutes

/** About 128 KB of Arabic. */
private const val CHARS_IN_SILENCE = 64 * 1024
private const val RETRIES = 2

private suspend fun call(request: suspend () -> HttpResponse): String {
    val response = answered(request)
    if (response.status.isSuccess()) return response.bodyAsText()
    throw AccountFailure(
        when (response.status) {
            HttpStatusCode.Unauthorized -> AccountFailure.Reason.SIGNED_OUT
            HttpStatusCode.Conflict -> AccountFailure.Reason.TAKEN
            else -> AccountFailure.Reason.SERVER
        },
    )
}

private suspend fun answered(request: suspend () -> HttpResponse): HttpResponse =
    try {
        request()
    } catch (error: CancellationException) {
        throw error
    } catch (
        // Each engine throws its own errors for a connection it could not make or lost.
        @Suppress("TooGenericExceptionCaught") error: Exception,
    ) {
        throw AccountFailure(AccountFailure.Reason.OFFLINE, error)
    }

private inline fun <reified T> decode(text: String): T =
    try {
        json.decodeFromString<T>(text)
    } catch (error: IllegalArgumentException) {
        // SerializationException is one: a hotel's sign-in page in place of the answer, for one.
        throw AccountFailure(AccountFailure.Reason.SERVER, error)
    }

private fun JsonObjectBuilder.signInBody(
    provider: AccountProvider,
    token: SystemToken,
) {
    put("provider", provider.id)
    putJsonObject("idToken") {
        put("token", token.token)
        put("nonce", token.nonce)
        if (token.firstName != null || token.lastName != null) name(token)
    }
}

private fun JsonObjectBuilder.name(token: SystemToken) {
    putJsonObject("user") {
        putJsonObject("name") {
            token.firstName?.let { put("firstName", it) }
            token.lastName?.let { put("lastName", it) }
        }
    }
}
