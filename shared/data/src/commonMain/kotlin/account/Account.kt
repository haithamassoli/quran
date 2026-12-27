package com.haithamassoli.aywabayan.data.account

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/**
 * The Convex deployment a build talks to (docs/operations/accounts-server.md). The app gives one to Koin; a build
 * without it has no account and makes none of its requests.
 */
data class AccountServer(
    /** `aromatic-blackbird-787`: public, it is in every address. */
    val deployment: String,
    /** What the browser returns to, `aywabayan`; debug and beta builds have their own, for all may be installed. */
    val scheme: String,
    /** The app as Apple knows it, on iOS. */
    val bundle: String? = null,
    /** The web client of the Google project, whose identity tokens the server takes; `null` where the browser signs in. */
    val googleClient: String? = null,
) {
    internal val site get() = "https://$deployment.convex.site"
    internal val cloud get() = "https://$deployment.convex.cloud"
}

enum class AccountProvider(
    val id: String,
) {
    APPLE("apple"),
    GOOGLE("google"),
}

@Serializable
data class AccountUser(
    val id: String,
    val name: String = "",
    val email: String = "",
)

/** What the system's own sign-in gave. */
class SystemToken(
    val token: String,
    /** What the app asked for it with: a token taken from another request does not have it. */
    val nonce: String,
    /** Apple tells the app the name, once, and never the server. */
    val firstName: String? = null,
    val lastName: String? = null,
    /** Apple's, which the server needs to give up its access when the account is deleted. */
    val appleCode: String? = null,
)

sealed interface AccountState {
    /** Not read from the device yet. */
    data object Loading : AccountState

    /** This build has no server. */
    data object Unavailable : AccountState

    data object SignedOut : AccountState

    data class SignedIn(
        val user: AccountUser,
        val sync: SyncStatus,
        /** When this device and the account last held the same, in milliseconds since the Unix epoch. */
        val syncedAt: Long? = null,
        /** `null` until the server told. */
        val providers: Set<AccountProvider>? = null,
    ) : AccountState
}

enum class SyncStatus {
    SYNCED,
    SYNCING,

    /** The first time, which joins what is here with what the account has. */
    MERGING,
    OFFLINE,

    /** The server failed, or this app did: tried again by itself. */
    FAILED,

    /** The reader has to sign in again; the data here is whole and goes on changing. */
    SESSION_ENDED,

    /** A newer version of the app wrote to the account, and this one would lose what it does not know. */
    OUTDATED,

    /** What is here belongs to another account: nothing is sent before the reader chose ([AccountRepository.takeOver]). */
    OTHER_ACCOUNT,
}

enum class AccountResult {
    DONE,
    CANCELLED,
    OFFLINE,
    FAILED,

    /** The provider's account is linked to another reader's. */
    TAKEN,

    /** Something here has not reached the account, so it was not erased. */
    UNSENT,
}

/** The reader's account, which is optional, and the sync with it. */
interface AccountRepository {
    val state: StateFlow<AccountState>

    /** Signs in with what the system gave, or adds [provider] to the account signed in to. */
    suspend fun signIn(
        provider: AccountProvider,
        token: SystemToken,
    ): AccountResult

    /**
     * The address of [provider]'s page, to open in the browser where the system has no sign-in of its own; `null` when
     * it cannot be reached. The browser comes back to an address [finish] takes.
     */
    suspend fun page(provider: AccountProvider): String?

    /** [address] as the browser returned to the app. Kept through the end of the process: the reader may take a while. */
    suspend fun finish(address: String): AccountResult

    /**
     * For [SyncStatus.OTHER_ACCOUNT]: the account takes in the data of this device too, or it [replaces] it.
     */
    suspend fun takeOver(replaces: Boolean)

    /** Leaves the data here, or [erase]s it once all of it is in the account. */
    suspend fun signOut(erase: Boolean): AccountResult

    /** Deletes the account and everything it has on the server. What is on this device stays. */
    suspend fun delete(): AccountResult

    /** Now, because the reader asked. */
    fun sync()

    /** The app came to the front. */
    fun opened()

    /** The app went to the back, where the system may end it. */
    fun left()
}
