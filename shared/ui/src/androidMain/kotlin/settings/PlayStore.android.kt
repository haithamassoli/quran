package com.haithamassoli.aywabayan.ui.settings

import co.touchlab.kermit.Logger
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** The package of the Play Store app, which is also the installer of the apps it installed. */
internal const val PLAY_STORE = "com.android.vending"

/** What Play answers, or `null` with [failure] in the log when it does not. */
internal suspend fun <T> Task<T>.awaitOrNull(failure: String): T? =
    suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { request ->
            if (!request.isSuccessful) Logger.i(request.exception) { failure }
            // A continuation already cancelled ignores this.
            continuation.resume(if (request.isSuccessful) request.result else null)
        }
    }
