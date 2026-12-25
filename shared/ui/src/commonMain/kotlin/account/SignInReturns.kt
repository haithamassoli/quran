package com.haithamassoli.aywabayan.ui.account

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.account.AccountRepository
import com.haithamassoli.aywabayan.data.account.AccountResult
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/**
 * The end of a sign-in in the browser, where the system hands its address to an activity rather than to the screen that
 * began it: the reader may take a while, and the process may be a new one by then.
 */
class SignInReturns internal constructor(
    private val accounts: AccountRepository,
    logger: Logger,
) {
    private val logger = logger.withTag("Account")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutableResults = MutableSharedFlow<AccountResult>(extraBufferCapacity = 1)

    /** For the screen, if it is still there to say what went wrong. */
    internal val results: SharedFlow<AccountResult> = mutableResults.asSharedFlow()

    fun returned(address: String) {
        scope.launch {
            val result = attemptOrNull({ accounts.finish(address) }) { logger.w(it) { "Could not finish signing in" } }
            mutableResults.emit(result ?: AccountResult.FAILED)
        }
    }
}
