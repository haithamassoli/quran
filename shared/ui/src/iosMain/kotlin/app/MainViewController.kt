package com.haithamassoli.aywabayan.ui.app

import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import com.haithamassoli.aywabayan.data.account.AccountServer
import com.haithamassoli.aywabayan.ui.designsystem.Fold
import com.haithamassoli.aywabayan.ui.designsystem.IosFold
import com.haithamassoli.aywabayan.ui.designsystem.awaitFullyDrawn
import com.haithamassoli.aywabayan.ui.listening.RecitationWidgetHost
import com.haithamassoli.aywabayan.ui.pack.prewarmFirstPage
import com.haithamassoli.aywabayan.ui.reader.RecitationHost
import com.haithamassoli.aywabayan.ui.reader.SystemBarsHost
import com.haithamassoli.aywabayan.ui.widgets.ReadingWidgetHost
import com.haithamassoli.aywabayan.ui.wird.WirdWidgetHost
import org.koin.dsl.module
import platform.Foundation.NSBundle
import platform.UIKit.UIDevice
import platform.UIKit.UITraitCollection
import platform.UIKit.UIUserInterfaceIdiomPad
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIViewController
import platform.UIKit.currentTraitCollection
import kotlin.coroutines.cancellation.CancellationException

/**
 * The view controller the SwiftUI app embeds; Swift sees it as
 * `MainViewControllerKt.MainViewController(onSystemBarsVisibilityChange:)`.
 *
 * @param onSystemBarsVisibilityChange called with `false` when the reader goes full screen and `true` when it
 *   comes back. Only the root view controller hides the status bar and the home indicator, and that is SwiftUI's,
 *   so the app applies the visibility there (`.statusBarHidden`, `.persistentSystemOverlays`).
 */
@Suppress("ktlint:standard:function-naming")
fun MainViewController(onSystemBarsVisibilityChange: (Boolean) -> Unit): UIViewController {
    trackFlingsOnScreen()
    val style = UITraitCollection.currentTraitCollection.userInterfaceStyle
    prewarmFirstPage(systemDark = style == UIUserInterfaceStyle.UIUserInterfaceStyleDark)
    val pad = UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPad
    val systemBars = SystemBarsHost(sameInEveryWindow = pad, onSystemBarsVisibilityChange)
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
 * `MainViewControllerKt.doInitKoin(recitation:widgets:reading:wird:)`.
 *
 * It also registers Compose's text and graphics engine, which Compose does by itself only when it creates a view
 * controller. CarPlay and the widgets can start the app without its window, and the surah's cover is drawn with
 * Compose: without this the car shows no cover. Registering it again, as the window does later, changes nothing.
 *
 * @param widgets the home-screen player widgets, which the shared listening code keeps up to date.
 * @param reading the widgets of the bookmarks, the daily plan and the ayah of the day.
 * @param wird the widget «وردي».
 */
@OptIn(InternalComposeUiApi::class)
fun initKoin(
    recitation: RecitationHost,
    widgets: RecitationWidgetHost,
    reading: ReadingWidgetHost,
    wird: WirdWidgetHost,
) {
    registerSkikoComposeImplementation()
    initKoin {
        modules(
            module {
                single { recitation }
                single { widgets }
                single { reading }
                single { wird }
                accountServer()?.let { server -> single { server } }
            },
        )
    }
}

/**
 * Returns once the app's first screen is drawn, for what the Swift app does at a launch that the reader does not wait
 * for; after two seconds in a process that shows none. Swift sees it as `MainViewControllerKt.firstScreenDrawn()`.
 */
@Throws(CancellationException::class)
suspend fun firstScreenDrawn() = awaitFullyDrawn()

/** The server of the build's configuration (`ACCOUNT_DEPLOYMENT`); `null` without one: the app then has no account. */
private fun accountServer(): AccountServer? {
    val bundle = NSBundle.mainBundle
    val deployment = bundle.objectForInfoDictionaryKey("AccountDeployment")?.toString().orEmpty()
    // The session of the system's browser takes the address itself, so both builds may share the scheme.
    return if (deployment.isEmpty()) null else AccountServer(deployment, "aywabayan", bundle.bundleIdentifier)
}

/**
 * Tells the shared UI where iPhone Duo's inner screen folds, in points from the top-left corner of the app's root
 * view, which Compose fills edge to edge. Swift sees it as
 * `MainViewControllerKt.reportFold(left:top:width:height:halfOpen:)` and calls it from the root view's layout pass
 * with the screen's division region (`UIView.reservedRegions(kind: .division)`); a region is reported while the
 * screen lies flat too, inactive, so the spine of a spread can follow it.
 *
 * @param halfOpen the region is active: the screen is bent, not flat.
 */
fun reportFold(
    left: Double,
    top: Double,
    width: Double,
    height: Double,
    halfOpen: Boolean,
) {
    val bounds = DpRect(left.dp, top.dp, (left + width).dp, (top + height).dp)
    IosFold.report(Fold(bounds, vertical = height > width, halfOpen = halfOpen))
}

/** Tells the shared UI the window does not cross a fold: the cover screen, or a device that does not fold. */
fun reportNoFold() {
    IosFold.report(null)
}
