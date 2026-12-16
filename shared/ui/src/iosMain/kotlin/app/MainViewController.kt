package com.haithamassoli.aywabayan.ui.app

import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.window.ComposeUIViewController
import com.haithamassoli.aywabayan.ui.reader.RecitationHost
import com.haithamassoli.aywabayan.ui.reader.SystemBarsHost
import com.haithamassoli.aywabayan.ui.reader.VerticalBarHost
import org.koin.dsl.module
import platform.UIKit.UIViewController

/**
 * The view controller the SwiftUI app embeds; Swift sees it as
 * `MainViewControllerKt.MainViewController(onSystemBarsVisibilityChange:verticalBar:)`.
 *
 * @param onSystemBarsVisibilityChange called with `false` when the reader goes full screen and `true` when it
 *   comes back. Only the root view controller hides the status bar and the home indicator, and that is SwiftUI's,
 *   so the app applies the visibility there (`.statusBarHidden`, `.persistentSystemOverlays`).
 * @param verticalBar where the iPhone Duo puts the app's bars, which the app measures and reports there.
 */
@Suppress("ktlint:standard:function-naming")
fun MainViewController(
    onSystemBarsVisibilityChange: (Boolean) -> Unit,
    verticalBar: VerticalBarHost,
): UIViewController {
    trackFlingsOnScreen()
    val systemBars = SystemBarsHost(onSystemBarsVisibilityChange, verticalBar)
    return ComposeUIViewController { systemBars.Provide { App() } }
}

/**
 * Makes drags measure their release velocity on the screen rather than in the dragged element, so that what moves
 * with the finger, such as the study sheets, settles where the finger sent it.
 *
 * Compose Multiplatform 1.13.0 tracks iOS touch velocity from positions local to the element that receives the
 * drag (CMP-10830), while Draggable and Scrollable now assume screen positions and no longer add the element's own
 * movement. A modal bottom sheet moves with the finger, so the finger hardly moves within it: the sheet sees a
 * velocity near zero, often pointing up as the drag slows, and settles back open however far it was pulled. With
 * both flags off, Draggable adds the element's movement on screen to the local positions again, which is the right
 * correction for this tracker. For elements that stay put, such as the reader's pager, that correction is zero;
 * they go back to the tracking of earlier Compose versions, which follows one finger per drag.
 *
 * Remove this when Compose Multiplatform ships the fix (it tracks the original event position), or flings would
 * count the movement twice.
 */
@OptIn(ExperimentalFoundationApi::class)
private fun trackFlingsOnScreen() {
    ComposeFoundationFlags.isDraggableVelocityTrackerFixEnabled = false
    ComposeFoundationFlags.isDragNodeOffsetDoubleCountingFixEnabled = false
}

/**
 * Starts dependency injection on iOS. Call it once from the initialiser of the SwiftUI `App`; Swift sees it as
 * `MainViewControllerKt.doInitKoin(recitation:)`.
 */
fun initKoin(recitation: RecitationHost) {
    initKoin { modules(module { single { recitation } }) }
}
