package io.github.haithamassoli44.quran.ui.study.actions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import platform.UIKit.UIActivityViewController
import platform.UIKit.popoverPresentationController

@Composable
internal actual fun rememberTextSharer(): (text: String) -> Unit {
    val viewController = LocalUIViewController.current
    return remember(viewController) {
        { text ->
            val activity = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
            // On iPad the share sheet is a popover and needs an anchor, or UIKit throws.
            activity.popoverPresentationController?.sourceView = viewController.view
            viewController.presentViewController(activity, animated = true, completion = null)
        }
    }
}
