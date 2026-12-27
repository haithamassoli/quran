package com.haithamassoli.aywabayan.data.account

import com.haithamassoli.aywabayan.data.account.AccountFailure.Reason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.encodeUtf8
import kotlin.uuid.Uuid

/**
 * The ways into the account: with the token a sheet of the system gives, or by the provider's page in the browser. Signed
 * in already, either adds the provider to the account instead.
 *
 * In the browser that is a sign-in too, whose account then goes up in this one. An address that adds whoever signs in at
 * the end of it could be sent to someone else (packages/backend/convex/join.ts).
 */
internal class SignIns(
    private val api: AccountApi,
    private val sessions: Sessions,
    private val syncs: AccountSync,
    private val scope: CoroutineScope,
) {
    /** The session a request may be made with: one that ended is entered again rather than added to. */
    private val session get() = sessions.current.takeUnless { syncs.signedIn?.sync == SyncStatus.SESSION_ENDED }

    suspend fun signIn(
        provider: AccountProvider,
        token: SystemToken,
    ): AccountResult =
        trying {
            val current = session
            if (current == null) enter(api.signIn(provider, token)) else api.link(current, provider, token)
            token.appleCode?.let { code -> scope.launch { syncs.keepAppleCode(code) } }
            syncs.learnProviders(again = true)
            AccountResult.DONE
        }

    suspend fun page(provider: AccountProvider): String? {
        val secret = Uuid.random().toHexString() + Uuid.random().toHexString()
        val challenge =
            secret
                .encodeUtf8()
                .sha256()
                .base64Url()
                .trimEnd('=')
        return quietly {
            api.page(provider, challenge).also { sessions.begin(Sessions.Started(secret, session?.user?.id)) }
        }
    }

    suspend fun finish(address: String): AccountResult {
        val answer = address.substringAfter("://signed-in?", "")
        // Any app can open such an address: without a sign-in that began here it says nothing.
        val started = if (answer.isEmpty()) null else quietly { sessions.takeStarted() }
        return if (started == null || !answer.startsWith("code=")) {
            // The reader closed the provider's page, or it refused them.
            AccountResult.CANCELLED
        } else {
            entering(started, code = answer.removePrefix("code="))
        }
    }

    private suspend fun entering(
        started: Sessions.Started,
        code: String,
    ): AccountResult =
        trying {
            val entered = api.claim(code, started.secret)
            val current = session
            if (started.joins == null) {
                enter(entered)
                AccountResult.DONE
            } else if (current?.user?.id == started.joins) {
                join(current, entered)
                syncs.learnProviders(again = true)
                AccountResult.DONE
            } else {
                // The account it was for is no longer the one signed in to.
                quietly { api.leave(entered) }
                AccountResult.CANCELLED
            }
        }

    private suspend fun join(
        current: Session,
        entered: Session,
    ) = try {
        api.join(current, entered)
    } catch (error: AccountFailure) {
        // Nobody would know of the session it leaves.
        quietly { api.leave(entered) }
        throw error
    }

    private suspend fun enter(entered: Session) =
        withContext(NonCancellable) {
            syncs.lock.withLock {
                sessions.keep(entered)
                syncs.state.value = syncs.before(entered.user)
            }
            scope.launch { syncs.run() }
        }
}

/** What the reader asked for and is told about: never thrown, whatever failed. */
internal inline fun trying(block: () -> AccountResult): AccountResult =
    try {
        block()
    } catch (error: AccountFailure) {
        when (error.reason) {
            Reason.OFFLINE -> AccountResult.OFFLINE
            Reason.TAKEN -> AccountResult.TAKEN
            else -> AccountResult.FAILED
        }
    } catch (error: CancellationException) {
        throw error
    } catch (
        // The stores and the Keystore, each with errors of its own.
        @Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception,
    ) {
        AccountResult.FAILED
    }
