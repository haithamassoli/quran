package com.haithamassoli.aywabayan.ui.listening

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import platform.Foundation.NSNotificationCenter
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIBackgroundTaskIdentifier
import platform.UIKit.UIBackgroundTaskInvalid

internal actual suspend fun inBackgroundTime(work: suspend () -> Boolean): Boolean =
    inBackgroundTime(BackgroundTask {}, work)

/**
 * The time is granted once for a task, and a task that has used it up is over: each return to the app begins another
 * one, for the next time the reader leaves.
 */
internal suspend fun inBackgroundTime(
    task: BackgroundTask,
    work: suspend () -> Boolean,
): Boolean {
    val center = NSNotificationCenter.defaultCenter
    val away = MutableStateFlow(false)
    var left = false
    val leaving =
        center.addObserverForName(UIApplicationDidEnterBackgroundNotification, null, null) { _ ->
            left = true
            away.value = true
        }
    val back =
        center.addObserverForName(UIApplicationWillEnterForegroundNotification, null, null) { _ ->
            task.begin()
            away.value = false
        }
    try {
        task.begin()
        while (true) {
            left = away.value
            if (work()) return true
            // Each further try takes another time of leaving the app: a connection that is gone soon says so.
            if (!left) return false
            if (away.value) {
                task.end()
                away.first { !it }
            }
        }
    } finally {
        center.removeObserver(leaving)
        center.removeObserver(back)
        task.end()
    }
}

/**
 * Keeps the app running for a while after it left the screen or the phone was locked. When iOS ends that time first,
 * [onExpired] is told. A task not ended by then would cost the app its life, so [end] is due on every path.
 */
internal class BackgroundTask(
    private val request: (expired: () -> Unit) -> UIBackgroundTaskIdentifier = { expired ->
        UIApplication.sharedApplication.beginBackgroundTaskWithExpirationHandler(expired)
    },
    private val giveBack: (
        UIBackgroundTaskIdentifier,
    ) -> Unit = { UIApplication.sharedApplication.endBackgroundTask(it) },
    private val onExpired: () -> Unit,
) {
    private var id = UIBackgroundTaskInvalid

    fun begin() {
        end()
        id =
            request {
                end()
                onExpired()
            }
    }

    fun end() {
        if (id != UIBackgroundTaskInvalid) {
            giveBack(id)
            id = UIBackgroundTaskInvalid
        }
    }
}
