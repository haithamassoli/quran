package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIActivityViewController
import platform.UIKit.popoverPresentationController

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun rememberTextSharer(): (text: String) -> Unit {
    val viewController = LocalUIViewController.current
    return remember(viewController) {
        { text ->
            val activity = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
            // On iPad the share sheet is a popover and needs an anchor, or UIKit throws. The button that shares (the
            // ayah sheet's share row, the Settings row) is Compose, which UIKit cannot see, so the popover sits
            // arrowless in the middle of the screen rather than pointing at the view's top-left corner.
            activity.popoverPresentationController?.let { popover ->
                val view = viewController.view
                popover.sourceView = view
                popover.sourceRect = view.bounds.useContents { CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
                popover.permittedArrowDirections = 0u
            }
            viewController.presentViewController(activity, animated = true, completion = null)
        }
    }
}
