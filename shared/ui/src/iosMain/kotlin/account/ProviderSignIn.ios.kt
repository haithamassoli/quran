package com.haithamassoli.aywabayan.ui.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import com.haithamassoli.aywabayan.data.account.AccountProvider
import com.haithamassoli.aywabayan.data.account.AccountServer
import com.haithamassoli.aywabayan.data.account.SystemToken
import kotlinx.coroutines.CompletableDeferred
import org.koin.compose.getKoin
import platform.AuthenticationServices.ASAuthorization
import platform.AuthenticationServices.ASAuthorizationAppleIDCredential
import platform.AuthenticationServices.ASAuthorizationAppleIDProvider
import platform.AuthenticationServices.ASAuthorizationController
import platform.AuthenticationServices.ASAuthorizationControllerDelegateProtocol
import platform.AuthenticationServices.ASAuthorizationControllerPresentationContextProvidingProtocol
import platform.AuthenticationServices.ASAuthorizationErrorCanceled
import platform.AuthenticationServices.ASAuthorizationErrorDomain
import platform.AuthenticationServices.ASAuthorizationScopeEmail
import platform.AuthenticationServices.ASAuthorizationScopeFullName
import platform.AuthenticationServices.ASPresentationAnchor
import platform.AuthenticationServices.ASWebAuthenticationPresentationContextProvidingProtocol
import platform.AuthenticationServices.ASWebAuthenticationSession
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.darwin.NSObject

@Composable
internal actual fun rememberProviderSignIn(): ProviderSignIn {
    val controller = LocalUIViewController.current
    val koin = getKoin()
    return remember(controller, koin) {
        IosProviderSignIn({ controller.window() }, koin.getOrNull<AccountServer>()?.scheme.orEmpty())
    }
}

/** Apple through its own sheet; Google, and Apple on a device with no Apple Account, through the system's browser one. */
private class IosProviderSignIn(
    private val window: () -> UIWindow,
    private val scheme: String,
) : ProviderSignIn {
    override val providers = listOf(AccountProvider.APPLE, AccountProvider.GOOGLE)

    // The system holds its delegates weakly: these stay alive until the reader answers.
    private var sheet: AppleSheet? = null
    private var browser: ASWebAuthenticationSession? = null

    override suspend fun token(
        provider: AccountProvider,
        nonce: String,
    ): SystemAnswer {
        if (provider != AccountProvider.APPLE) return SystemAnswer.Unsupported
        val sheet = AppleSheet(nonce, window).also { sheet = it }
        val request = ASAuthorizationAppleIDProvider().createRequest()
        request.requestedScopes = listOf(ASAuthorizationScopeFullName, ASAuthorizationScopeEmail)
        request.nonce = nonce
        val controller = ASAuthorizationController(listOf(request))
        controller.delegate = sheet
        controller.presentationContextProvider = sheet
        controller.performRequests()
        return sheet.answer.await()
    }

    override suspend fun browse(page: String): String? {
        val address = CompletableDeferred<String?>()
        val session =
            ASWebAuthenticationSession(NSURL(string = page), callbackURLScheme = scheme) { url, _ ->
                address.complete(url?.absoluteString)
            }
        val anchor = BrowserAnchor(window)
        session.presentationContextProvider = anchor
        browser = session
        // False when another one is open, or the app is not in front.
        check(session.start()) { "The browser did not open" }
        // The anchor too is held weakly: naming it here keeps it until the answer.
        return address.await().also { anchor.close() }
    }
}

private class AppleSheet(
    private val nonce: String,
    private val window: () -> UIWindow,
) : NSObject(),
    ASAuthorizationControllerDelegateProtocol,
    ASAuthorizationControllerPresentationContextProvidingProtocol {
    val answer = CompletableDeferred<SystemAnswer>()

    override fun authorizationController(
        controller: ASAuthorizationController,
        didCompleteWithAuthorization: ASAuthorization,
    ) {
        val credential = didCompleteWithAuthorization.credential as? ASAuthorizationAppleIDCredential
        val token = credential?.identityToken?.text()
        answer.complete(
            if (token == null) {
                SystemAnswer.Unsupported
            } else {
                SystemAnswer.Token(
                    SystemToken(
                        token,
                        nonce,
                        credential.fullName?.givenName,
                        credential.fullName?.familyName,
                        credential.authorizationCode?.text(),
                    ),
                )
            },
        )
    }

    override fun authorizationController(
        controller: ASAuthorizationController,
        didCompleteWithError: NSError,
    ) {
        val cancelled =
            didCompleteWithError.domain == ASAuthorizationErrorDomain &&
                didCompleteWithError.code == ASAuthorizationErrorCanceled
        answer.complete(if (cancelled) SystemAnswer.Cancelled else SystemAnswer.Unsupported)
    }

    override fun presentationAnchorForAuthorizationController(
        controller: ASAuthorizationController,
    ): ASPresentationAnchor = window()
}

private class BrowserAnchor(
    private var window: (() -> UIWindow)?,
) : NSObject(),
    ASWebAuthenticationPresentationContextProvidingProtocol {
    override fun presentationAnchorForWebAuthenticationSession(
        session: ASWebAuthenticationSession,
    ): ASPresentationAnchor = window?.invoke() ?: UIWindow()

    fun close() {
        window = null
    }
}

private fun UIViewController.window(): UIWindow = view.window ?: UIWindow()

private fun NSData.text(): String? = NSString.create(data = this, encoding = NSUTF8StringEncoding)?.toString()
