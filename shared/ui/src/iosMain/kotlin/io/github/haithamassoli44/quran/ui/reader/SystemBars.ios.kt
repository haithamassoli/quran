package io.github.haithamassoli44.quran.ui.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable

// UIKit hides the status bar only through the hosting view controller (`prefersStatusBarHidden`), which the
// iOS app shell owns; until it exposes that, the reader's own bars toggle and the system bars stay.
@Composable
internal actual fun SystemBarsVisibilityEffect(visible: Boolean) = Unit

// The system bars never hide on iOS (see above), so their insets are stable as they are.
internal actual val WindowInsets.Companion.stableStatusBars: WindowInsets
    @Composable get() = WindowInsets.statusBars

internal actual val WindowInsets.Companion.stableNavigationBars: WindowInsets
    @Composable get() = WindowInsets.navigationBars
