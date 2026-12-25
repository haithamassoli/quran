package com.haithamassoli.aywabayan.ui.account

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.data.account.AccountProvider
import com.haithamassoli.aywabayan.data.account.SystemToken

/** The device's own ways to sign in. They need its window, so the screen hands them to [AccountViewModel]. */
internal interface ProviderSignIn {
    /** The providers, the one readers of this system know best first. */
    val providers: List<AccountProvider>

    /** Asks through the system's own sheet, for an identity token that holds [nonce]. */
    suspend fun token(
        provider: AccountProvider,
        nonce: String,
    ): SystemAnswer

    /**
     * Opens the provider's page, and returns the address it came back to. `null` when the reader closed it, or when it
     * comes back through [SignInReturns], as Android's browsers do.
     */
    suspend fun browse(page: String): String?
}

internal sealed interface SystemAnswer {
    class Token(
        val token: SystemToken,
    ) : SystemAnswer

    /** The reader closed the sheet. */
    data object Cancelled : SystemAnswer

    /** The system has no sheet for this provider, or cannot show it on this device: the browser can. */
    data object Unsupported : SystemAnswer
}

@Composable
internal expect fun rememberProviderSignIn(): ProviderSignIn
