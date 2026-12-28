package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens

/**
 * Keeps what scrolls from running through the clock beside the rails, where no top bar stands behind it: the page's own
 * colour over the height of the status bar, while that shows. The mushaf's own pages begin below it and need none.
 */
@Composable
internal fun BehindStatusBar(
    shown: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    if (readerChrome(LocalWindowShape.current) != ReaderChrome.RAILS || !shown()) return
    Box(modifier.height(railEdges().top).background(AyWaBayanThemeTokens.colors.quranBackground))
}
