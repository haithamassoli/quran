package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.uikit.LocalUIViewController
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.update.AppStoreRelease
import com.haithamassoli.aywabayan.data.update.appStoreRelease
import com.haithamassoli.aywabayan.data.update.isNewerThan
import com.haithamassoli.aywabayan.data.update.runsOn
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import platform.Foundation.NSBundle
import platform.Foundation.NSLocale
import platform.Foundation.NSLocaleCountryCode
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.currentLocale
import platform.StoreKit.SKStoreProductParameterITunesItemIdentifier
import platform.StoreKit.SKStoreProductViewController
import platform.StoreKit.SKStoreProductViewControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Apple's lookup gives the store's version, compared with the one running; a newer one is offered in
 * [UpdateDialog], and «تحديث» opens the app's page of the App Store over the app ([StoreSheet]).
 *
 * Only the published app asks: a debug build has another bundle id, and a TestFlight build is newer than the store.
 * A release the device's iOS cannot run is not offered, nor one out for less than [SETTLING]: Apple's lookup can
 * name a version before every storefront has it, and the reader would find no Update button on the page.
 */
@Composable
internal actual fun AppUpdateEffect(settings: SettingsRepository) {
    val installed = appVersionName()
    var offer by remember { mutableStateOf<AppStoreRelease?>(null) }
    LaunchedEffect(settings, installed) {
        if (NSBundle.mainBundle.bundleIdentifier != AppLinks.APP_STORE_BUNDLE) return@LaunchedEffect
        val release = latestRelease() ?: return@LaunchedEffect
        val now = Clock.System.now()
        val settled = release.releasedAt.let { it == null || now - it >= SETTLING }
        if (!settled || !release.isNewerThan(installed) || !release.runsOn(UIDevice.currentDevice.systemVersion)) {
            return@LaunchedEffect
        }
        val record = attemptOrNull({ settings.updatePrompt.first() }) { Logger.w(it) { "No update record" } }
        if (record?.dueFor(release.version, now) == true) offer = release
    }

    val viewController = LocalUIViewController.current
    val store = remember(viewController) { StoreSheet(viewController) }
    val scope = rememberCoroutineScope()
    offer?.let { release ->
        // «تحديث» puts the version off too: a reader who opened the store and left without updating is not asked
        // again at the next launch. One who updated has nothing left to be offered.
        val answer = { update: Boolean ->
            offer = null
            scope.launch {
                attemptOrNull({ settings.updateUpdatePrompt { laterRecord(release.version, Clock.System.now()) } }) {
                    Logger.w(it) { "Could not remember the update put off" }
                }
            }
            if (update) store.show()
        }
        UpdateDialog(
            version = release.version.withArabicIndicDigits(),
            onUpdate = { answer(true) },
            onLater = { answer(false) },
        )
    }
}

private val SETTLING = 1.days

/**
 * The release in the reader's own country's store, or in the United States' when it has none there: the app is
 * not sold everywhere, and its version is the same in every store that has it. The region in the device settings
 * stands for the store's country, which Apple gives only to Swift (`Storefront`); a region whose store does not
 * sell the app falls back to the United States.
 */
private suspend fun latestRelease(): AppStoreRelease? {
    val region = (NSLocale.currentLocale.objectForKey(NSLocaleCountryCode) as? String)?.lowercase()
    val countries = listOfNotNull(region, FALLBACK_COUNTRY).distinct()
    for (country in countries) {
        appStoreRelease(AppLinks.APP_STORE_ID, country)?.let { return it }
    }
    return null
}

private const val FALLBACK_COUNTRY = "us"

/**
 * The app's App Store page shown over the app (`SKStoreProductViewController`), with its Update button. It is
 * shown at once and fills in as the store answers; if it cannot load, it closes and the App Store app opens
 * instead. Kept by the composition that shows it: the page holds its delegate weakly.
 */
private class StoreSheet(
    private val host: UIViewController,
) : NSObject(),
    SKStoreProductViewControllerDelegateProtocol {
    fun show() {
        val page = SKStoreProductViewController()
        page.delegate = this
        val product =
            mapOf<Any?, Any>(SKStoreProductParameterITunesItemIdentifier to NSNumber(longLong = AppLinks.APP_STORE_ID))
        page.loadProductWithParameters(product) { loaded, error ->
            if (!loaded) {
                Logger.w { "The App Store page did not load: ${error?.localizedDescription}" }
                // StoreKit does not promise the main queue; UIKit needs it.
                dispatch_async(dispatch_get_main_queue()) {
                    page.dismissViewControllerAnimated(true) { openAppStore() }
                }
            }
        }
        host.presentViewController(page, animated = true, completion = null)
    }

    override fun productViewControllerDidFinish(viewController: SKStoreProductViewController) {
        viewController.dismissViewControllerAnimated(true, completion = null)
    }
}

private fun openAppStore() {
    val url = NSURL.URLWithString(AppLinks.APP_STORE) ?: return
    UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>()) { opened ->
        if (!opened) Logger.w { "The App Store did not open" }
    }
}
