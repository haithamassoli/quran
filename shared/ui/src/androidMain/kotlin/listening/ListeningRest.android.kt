package com.haithamassoli.aywabayan.ui.listening

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext

/**
 * "Time to take action" of Android's settings, and whether TalkBack explores by touch or a service listens to the keys,
 * as Switch Access does. The recommended time alone does not tell: since Android 10 it can be a few seconds with
 * TalkBack on.
 */
@Composable
internal actual fun rememberAssistance(): Assistance {
    val context = LocalContext.current
    val timeouts = LocalAccessibilityManager.current
    return remember(context, timeouts) {
        val system = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        object : Assistance {
            // Endless with TalkBack before Android 10, where it would outlast TalkBack itself: [needsControls] answers
            // for TalkBack, and two minutes is the longest time the setting offers.
            override fun patience(millis: Long) =
                (timeouts?.calculateRecommendedTimeoutMillis(millis, containsControls = true) ?: millis)
                    .coerceAtMost(LONGEST_PATIENCE_MILLIS)

            override fun needsControls() =
                system.isTouchExplorationEnabled ||
                    system
                        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                        .any { it.flags and AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS != 0 }
        }
    }
}

private const val LONGEST_PATIENCE_MILLIS = 120_000L
