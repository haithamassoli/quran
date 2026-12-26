package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

/**
 * Has the system's back (the button or the gesture on Android, the swipe from the edge on iOS) call [onBack] instead
 * of leaving the screen. With `null` it goes to whatever is behind this. Of two that would take it, the one composed
 * last does.
 */
@Composable
internal fun SystemBack(onBack: (() -> Unit)?) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = onBack != null,
        onBackCompleted = { onBack?.invoke() },
    )
}
