package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The fold of iPhone Duo's inner screen, reported from Swift. UIKit tells where the screen divides with
 * `UIView.reservedRegions(kind: .division)` (iOS 27.1), which the Kotlin bindings of UIKit do not have yet, so the
 * app's root view reads it on every layout pass and hands it here ([reportFold]).
 */
internal object IosFold {
    private val current = MutableStateFlow<Fold?>(null)
    val fold: StateFlow<Fold?> = current.asStateFlow()

    fun report(fold: Fold?) {
        current.value = fold
    }
}

@Composable
internal actual fun rememberFold(): Fold? {
    val fold by IosFold.fold.collectAsState()
    return fold
}
