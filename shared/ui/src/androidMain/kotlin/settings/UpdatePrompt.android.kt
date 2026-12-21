package com.haithamassoli.aywabayan.ui.settings

import android.app.Activity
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
 * again and offers it again while the download waits. An update the reader does not install, Play installs the
 * next time the app is in the background.
 *
 * Play answers only for an app it installed: a debug or beta build (another application id), an APK from GitHub, a
 * device without Play, all get an error and nothing is shown.
 */
@Composable
internal actual fun AppUpdateEffect(settings: SettingsRepository) {
    val context = LocalContext.current
    val manager = remember(context) { AppUpdateManagerFactory.create(context) }
    val notices = LocalNotices.current
    val scope = rememberCoroutineScope()
    val downloaded = stringResource(Res.string.update_downloaded)
    val restart = stringResource(Res.string.update_restart)
    // The version offered in this launch, kept across a rotation: once is enough, whatever the reader answered.
    var offered by rememberSaveable { mutableStateOf<Int?>(null) }

    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            val version = offered
            // RESULT_OK means the download started; a failure says nothing about what the reader wants.
            if (version != null && result.resultCode == Activity.RESULT_CANCELED) {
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

                offered == null && info.offersFlexibleUpdate() -> {
                    val version = info.availableVersionCode()
                    val record =
                        attemptOrNull({ settings.updatePrompt.first() }) { Logger.w(it) { "No update record" } }
                    if (record?.dueFor(version.toString(), Clock.System.now()) == true) {
                        offered = version
                        manager.startUpdateFlowForResult(
                            info,
                            launcher,
                            AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE),
                        )
                    }
                }
            }
        }
    }
}

private fun AppUpdateInfo.offersFlexibleUpdate(): Boolean =
    updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)

/** What Play knows of the update, or `null` when it does not answer (not installed from Play, no Play, offline). */
private suspend fun AppUpdateManager.updateInfo(): AppUpdateInfo? =
    suspendCancellableCoroutine { continuation ->
        appUpdateInfo.addOnCompleteListener { request ->
            if (!request.isSuccessful) Logger.i(request.exception) { "No update information from Play" }
            // A continuation already cancelled ignores this.
            continuation.resume(if (request.isSuccessful) request.result else null)
        }
    }
