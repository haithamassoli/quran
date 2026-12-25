package com.haithamassoli.aywabayan.data.account

import com.haithamassoli.aywabayan.core.sync.SYNC_VERSION
import com.haithamassoli.aywabayan.core.sync.SyncAnswer
import com.haithamassoli.aywabayan.core.sync.SyncRequest
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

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

/** The requests of docs/sync.md, each failing with an [AccountFailure]. */
internal class AccountApi(
    private val server: AccountServer,
    private val client: HttpClient,
) {
    suspend fun signIn(
        provider: AccountProvider,
        token: SystemToken,
    ): Session = decode(call { client.post("$auth/sign-in/social") { json(signInBody(provider, token)) } })

    suspend fun link(
        session: Session,
        provider: AccountProvider,
        token: SystemToken,
    ) {
        call {
            client.post("$auth/link-social") {
                bearerAuth(session.token)
                json(signInBody(provider, token))
            }
        }
    }

    /** The provider's page, which comes back to the app with a code for whoever has the secret of [challenge]. */
    suspend fun page(
        provider: AccountProvider,
        challenge: String,
    ): String {
        val back = "${server.site}/phone/return?scheme=${server.scheme}&challenge=$challenge"
        val text =
            call {
                client.post("$auth/sign-in/social") {
                    json(
                        buildJsonObject {
                            put("provider", provider.id)
                            put("callbackURL", back)
                            put("errorCallbackURL", back)
                        },
                    )
                }
            }
        return decode<Page>(text).url
    }

    suspend fun claim(
        code: String,
        secret: String,
    ): Session =
        decode(
            call {
                client.post("${server.site}/phone/session") {
                    json(
                        buildJsonObject {
                            put("code", code)
                            put("secret", secret)
                        },
                    )
                }
            },
        )

    /** The account of [other] goes up in the one of [session], if it has no data: what leads into it leads here then. */
    suspend fun join(
        session: Session,
        other: Session,
    ) {
        call {
            client.post("$auth/join-account") {
                bearerAuth(session.token)
                json(buildJsonObject { put("token", other.token) })
            }
        }
    }

    /** What the functions of the server take for the session: good for an hour. */
    suspend fun jwt(session: Session): String =
        decode<Token>(call { client.get("$auth/convex/token") { bearerAuth(session.token) } }).token

    suspend fun exchange(
        jwt: String,
        spaces: List<SyncRequest>,
    ): List<SyncAnswer> {
        val text =
            call {
                client.post("${server.cloud}/api/mutation") {
                    bearerAuth(jwt)
                    json(
                        buildJsonObject {
                            put("path", "sync:exchange")
                            put("format", "json")
                            putJsonObject("args") {
                                put("format", SYNC_VERSION)
                                put("spaces", json.encodeToJsonElement(spaces))
                            }
                        },
                    )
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
        call {
            client.post("${server.site}/phone/apple-code") {
                bearerAuth(jwt)
                json(
                    buildJsonObject {
                        put("clientId", bundle)
                        put("code", code)
                    },
                )
            }
        }
    }

    /** Ends the [session]; with [account] the account and all its data. */
    suspend fun leave(
        session: Session,
        account: Boolean = false,
    ) {
        call {
            client.post(if (account) "$auth/delete-user" else "$auth/sign-out") {
                bearerAuth(session.token)
                json(JsonObject(emptyMap()))
            }
        }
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

private fun HttpRequestBuilder.json(body: JsonObject) {
    contentType(ContentType.Application.Json)
    setBody(body.toString())
}

private fun signInBody(
    provider: AccountProvider,
    token: SystemToken,
) = buildJsonObject {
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
