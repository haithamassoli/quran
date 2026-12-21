package com.haithamassoli.aywabayan.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import co.touchlab.kermit.Logger
import com.google.android.play.core.review.ReviewManagerFactory
import com.haithamassoli.aywabayan.ui.designsystem.findActivity

/**
 * Play In-App Review. It needs the Play Store on the device and an app installed from it: on a device without
 * Play, or an APK from the GitHub releases, the request fails and the reader sees nothing, which is all right.
 */
@Composable
internal actual fun rememberReviewRequester(): () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        {
            val activity = context.findActivity()
            if (activity != null) {
                val manager = ReviewManagerFactory.create(context)
                manager.requestReviewFlow().addOnCompleteListener { request ->
                    if (request.isSuccessful) {
                        manager.launchReviewFlow(activity, request.result)
                    } else {
                        Logger.i(request.exception) { "No review prompt from Play" }
                    }
                }
            }
        }
    }
}

@Composable
internal actual fun rememberStoreOpener(): () -> Unit {
    val context = LocalContext.current
    return remember(context) { { context.openStore() } }
}

/**
 * The Play Store app when there is one; `market://` alone could open another store, which does not have the app.
 * Without Play, the web page of the app on Google Play.
 */
private fun Context.openStore() {
    val play =
        Intent(Intent.ACTION_VIEW, "market://details?id=${AppLinks.PLAY_PACKAGE}".toUri())
            .setPackage(PLAY_STORE)
    val web = Intent(Intent.ACTION_VIEW, AppLinks.GOOGLE_PLAY.toUri())
    for (intent in listOf(play, web)) {
        // Starting an activity from a non-activity context needs a task of its own.
        if (findActivity() == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            continue
        }
    }
    Logger.w { "No app could open Google Play" }
}

private const val PLAY_STORE = "com.android.vending"
