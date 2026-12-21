package com.haithamassoli.aywabayan.ui.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import co.touchlab.kermit.Logger
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManager
import com.google.android.play.core.review.ReviewManagerFactory
import com.haithamassoli.aywabayan.ui.designsystem.findActivity
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Play In-App Review. It needs the Play Store on the device and an app installed from it: on a device without
 * Play, or an APK from the GitHub releases, the request fails and the reader sees nothing, which is all right.
 *
 * Play answers the request later. A caller cancelled meanwhile (the reader left, opened the search, started
 * memorizing) gets nothing shown, and the flow starts only on an activity still in front.
 */
@Composable
internal actual fun rememberReviewRequester(): suspend () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        {
            val activity = context.findActivity()
            if (activity != null) {
                val manager = ReviewManagerFactory.create(context)
                val info = manager.reviewInfo()
                if (info != null && activity.inFront()) manager.launchReviewFlow(activity, info)
            }
        }
    }
}

/** The review Play has ready, or `null` when it has none to give (no Play, an app not installed from it). */
private suspend fun ReviewManager.reviewInfo(): ReviewInfo? =
    suspendCancellableCoroutine { continuation ->
        requestReviewFlow().addOnCompleteListener { request ->
            if (!request.isSuccessful) Logger.i(request.exception) { "No review prompt from Play" }
            // A continuation already cancelled ignores this.
            continuation.resume(if (request.isSuccessful) request.result else null)
        }
    }

private fun Activity.inFront(): Boolean =
    !isFinishing &&
        !isDestroyed &&
        (this as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) != false

@Composable
internal actual fun rememberStoreOpener(): (opened: () -> Unit) -> Unit {
    val context = LocalContext.current
    return remember(context) { { opened -> if (context.openStore()) opened() } }
}

/**
 * The Play Store app when there is one; `market://` alone could open another store, which does not have the app.
 * Without Play, the web page of the app on Google Play. Returns whether one of them opened.
 */
private fun Context.openStore(): Boolean {
    val play =
        Intent(Intent.ACTION_VIEW, "market://details?id=${AppLinks.PLAY_PACKAGE}".toUri())
            .setPackage(PLAY_STORE)
    val web = Intent(Intent.ACTION_VIEW, AppLinks.GOOGLE_PLAY.toUri())
    for (intent in listOf(play, web)) {
        // Starting an activity from a non-activity context needs a task of its own.
        if (findActivity() == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
            return true
        } catch (_: ActivityNotFoundException) {
            continue
        }
    }
    Logger.w { "No app could open Google Play" }
    return false
}

private const val PLAY_STORE = "com.android.vending"
