package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import co.touchlab.kermit.Logger
import platform.Foundation.NSURL
import platform.StoreKit.SKStoreReviewController
import platform.UIKit.UIApplication
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIWindowScene

/**
 * `SKStoreReviewController` in the scene in front. Apple's newer `AppStore.requestReview` is Swift only; this one
 * still works and shows the same prompt, under the same quota.
 */
@Composable
internal actual fun rememberReviewRequester(): suspend () -> Unit =
    remember {
        {
            val scene =
                UIApplication.sharedApplication.connectedScenes
                    .filterIsInstance<UIWindowScene>()
                    .firstOrNull { it.activationState == UISceneActivationStateForegroundActive }
            if (scene != null) SKStoreReviewController.requestReviewInScene(scene)
        }
    }

/**
 * The App Store app opens `apps.apple.com` links itself, on the review form with `action=write-review`. UIKit calls
 * back on the main queue, so `opened` runs where Compose expects it.
 */
@Composable
internal actual fun rememberStoreOpener(): (opened: () -> Unit) -> Unit =
    remember {
        { opened ->
            val url = NSURL.URLWithString(AppLinks.APP_STORE_REVIEW)
            if (url != null) {
                UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>()) { success ->
                    if (success) opened() else Logger.w { "The App Store did not open" }
                }
            }
        }
    }
