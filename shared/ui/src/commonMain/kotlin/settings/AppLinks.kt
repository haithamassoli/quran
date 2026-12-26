package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.haithamassoli.aywabayan.ui.designsystem.rememberTextSharer
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.share_app_text
import org.jetbrains.compose.resources.stringResource

/**
 * Where Ay wa Bayan can be had. «شارك التطبيق» sends [DOWNLOAD] alone, whatever device shares it: the person it reaches
 * may read on another one, and the site leads each to its own store.
 *
 * The App Store link names no storefront (the one the app was first published from is Jordan's), so Apple opens
 * the store of whoever taps it. The web app keeps the same links in `apps/web/src/lib/links.ts`.
 */
internal object AppLinks {
    const val WEB = "https://quran.assoli.site"
    const val PRIVACY = "$WEB/privacy"

    /** Sends a phone on to its own store, and shows both stores and a QR code in any other browser. */
    const val DOWNLOAD = "$WEB/app"
    const val APP_STORE_ID = 6846642919L
    const val APP_STORE = "https://apps.apple.com/app/id$APP_STORE_ID"

    /** The App Store page opened on its review form, for «قيّم التطبيق». */
    const val APP_STORE_REVIEW = "$APP_STORE?action=write-review"

    /**
     * The app on Google Play. Written out, not read from the running app: a debug build has another application id,
     * and «قيّم التطبيق» must still open the published app.
     */
    const val PLAY_PACKAGE = "com.haithamassoli.aywabayan"

    /** The published iOS app's bundle id: a debug build has another one, and is offered no update. */
    const val APP_STORE_BUNDLE = "com.haithamassoli.aywabayan"
    const val GOOGLE_PLAY = "https://play.google.com/store/apps/details?id=$PLAY_PACKAGE"
}

/** Returns what «شارك التطبيق» does: the system share sheet with a line about the app and its link. */
@Composable
internal fun rememberAppSharer(): () -> Unit {
    val share = rememberTextSharer()
    val text = stringResource(Res.string.share_app_text, AppLinks.DOWNLOAD)
    return remember(share, text) { { share(text) } }
}
