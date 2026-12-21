package com.haithamassoli.aywabayan.ui.settings

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import co.touchlab.kermit.Logger
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.update_downloaded
import com.haithamassoli.aywabayan.ui.resources.update_restart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jetbrains.compose.resources.stringResource
import kotlin.coroutines.resume
import kotlin.time.Clock

/**
 * Play's flexible update. Play shows its own sheet («تحديث» or «لا، شكرًا»), so the app adds no dialog of its own:
 * two questions in a row about the same update would be one too many. «لا، شكرًا» counts as «لاحقًا».
 *
 * The download goes on while the reader reads; when it is done, a message offers «أعد التشغيل», which installs it
 * and opens the app again. The message goes after a while like the others, so every return to the front asks Play
 * again and offers it again while the download waits.
 *
 * Only an app Play installed asks Play. An APK from GitHub is signed like the Play one, and Play would offer it an
 * update too for a reader who once had the app from Play: it updates the way it was installed. A debug or beta
 * build (another application id) and a device without Play get an error from Play, and nothing is shown.
 */
@Composable
internal actual fun AppUpdateEffect(settings: SettingsRepository) {
    val context = LocalContext.current
    if (!remember(context) { context.installedFromPlay() }) return
    val manager = remember(context) { AppUpdateManagerFactory.create(context) }
    val notices = LocalNotices.current
    val scope = rememberCoroutineScope()
    val downloaded = stringResource(Res.string.update_downloaded)
    val restart = stringResource(Res.string.update_restart)
    // The version whose sheet is open, kept across a rotation, so a return to the front does not open a second one.
    // Whether it may be offered again is the record's to say.
    var pending by rememberSaveable { mutableStateOf<Int?>(null) }

    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            val version = pending
            pending = null
            // OK: the download started, and Play no longer offers the version. CANCELED: «لا، شكرًا», unless the sheet
            // never opened. A failure of Play waits as long, rather than coming back at every return to the front.
            val unseen =
                result.data?.hasExtra(ActivityResultContracts.StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION) ==
                    true
            if (version != null && result.resultCode != Activity.RESULT_OK && !unseen) {
                scope.launch {
                    attemptOrNull(
                        { settings.updateUpdatePrompt { laterRecord(version.toString(), Clock.System.now()) } },
                    ) {
                        Logger.w(it) { "Could not remember the update put off" }
                    }
                }
            }
        }

    val offerRestart by rememberUpdatedState<() -> Unit> {
        notices?.say(downloaded, restart) { manager.completeUpdate() }
    }
    DisposableEffect(manager) {
        val listener =
            InstallStateUpdatedListener { state ->
                if (state.installStatus() == InstallStatus.DOWNLOADED) offerRestart()
            }
        manager.registerListener(listener)
        onDispose { manager.unregisterListener(listener) }
    }

    val owner = LocalLifecycleOwner.current
    LaunchedEffect(manager, owner, settings) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val info = manager.updateInfo() ?: return@repeatOnLifecycle
            when {
                info.installStatus() == InstallStatus.DOWNLOADED -> {
                    offerRestart()
                }

                pending == null && info.offersFlexibleUpdate() -> {
                    val version = info.availableVersionCode()
                    val record =
                        attemptOrNull({ settings.updatePrompt.first() }) { Logger.w(it) { "No update record" } }
                    if (record?.dueFor(version.toString(), Clock.System.now()) == true) {
                        pending = version
                        val options = AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE)
                        if (!manager.startUpdateFlowForResult(info, launcher, options)) pending = null
                    }
                }
            }
        }
    }
}

private fun AppUpdateInfo.offersFlexibleUpdate(): Boolean =
    updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)

/** Whether Play installed this app, rather than an APK from GitHub or a build from Android Studio. */
private fun Context.installedFromPlay(): Boolean {
    val installer =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                packageManager.getInstallSourceInfo(packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION") // The only way before Android 11.
                packageManager.getInstallerPackageName(packageName)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    return installer == PLAY_STORE_PACKAGE
}

private const val PLAY_STORE_PACKAGE = "com.android.vending"

/** What Play knows of the update, or `null` when it does not answer (a debug build, a device without Play, offline). */
private suspend fun AppUpdateManager.updateInfo(): AppUpdateInfo? =
    suspendCancellableCoroutine { continuation ->
        appUpdateInfo.addOnCompleteListener { request ->
            if (!request.isSuccessful) Logger.i(request.exception) { "No update information from Play" }
            // A continuation already cancelled ignores this.
            continuation.resume(if (request.isSuccessful) request.result else null)
        }
    }
