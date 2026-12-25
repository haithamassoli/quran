package com.haithamassoli.aywabayan.ui.account

import android.content.Context
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import co.touchlab.kermit.Logger
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.haithamassoli.aywabayan.data.account.AccountProvider
import com.haithamassoli.aywabayan.data.account.AccountServer
import com.haithamassoli.aywabayan.data.account.SystemToken
import org.koin.compose.getKoin

@Composable
internal actual fun rememberProviderSignIn(): ProviderSignIn {
    // The activity: Google's sheet is drawn over it.
    val context = LocalContext.current
    val koin = getKoin()
    return remember(context, koin) { AndroidProviderSignIn(context, koin.getOrNull<AccountServer>()?.googleClient) }
}

/**
 * Google through its own sheet, where the phone has Google Play services; Apple, which has no sheet on Android, and a
 * phone without them through a browser tab, which comes back to the app's sign-in activity ([SignInReturns]).
 */
private class AndroidProviderSignIn(
    private val context: Context,
    private val googleClient: String?,
) : ProviderSignIn {
    override val providers = listOf(AccountProvider.GOOGLE, AccountProvider.APPLE)

    override suspend fun token(
        provider: AccountProvider,
        nonce: String,
    ): SystemAnswer {
        if (provider != AccountProvider.GOOGLE || googleClient == null) return SystemAnswer.Unsupported
        val option = GetSignInWithGoogleOption.Builder(googleClient).setNonce(nonce).build()
        return try {
            val request = GetCredentialRequest(listOf(option))
            val token =
                CredentialManager
                    .create(context)
                    .getCredential(context, request)
                    .credential
                    .googleToken()
            if (token == null) SystemAnswer.Unsupported else SystemAnswer.Token(SystemToken(token, nonce))
        } catch (_: GetCredentialCancellationException) {
            SystemAnswer.Cancelled
        } catch (error: GetCredentialException) {
            // No Play services, an old version of them or no Google account on the phone: the browser asks for one.
            Logger.i(error) { "Google's sheet did not open" }
            SystemAnswer.Unsupported
        }
    }

    override suspend fun browse(page: String): String? {
        CustomTabsIntent
            .Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, page.toUri())
        return null
    }
}

private fun Credential.googleToken(): String? {
    if (this !is CustomCredential || type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) return null
    return try {
        GoogleIdTokenCredential.createFrom(data).idToken
    } catch (error: GoogleIdTokenParsingException) {
        Logger.w(error) { "Google's token could not be read" }
        null
    }
}
