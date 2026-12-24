package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.hifz.HifzStep

/**
 * Room around the page: in the tabletop pose all of the lower half, below the fold, where the toolbar stands
 * ([ReaderChrome.TABLETOP]); elsewhere room for the controls that stay docked ([dockedBarPadding]); null for none.
 *
 * Where no top bar covers the head of the page ([ReaderChrome.BARS] alone has one), the status bar would show over
 * the names of the juz and the surah, so the page starts below it. It keeps that room while the bars are hidden: it
 * must not move when they show. The tafsir and text pages keep their own room.
 */
@Composable
internal fun pagePadding(
    practice: Memorization?,
    tafsir: Boolean,
    docked: Boolean,
    portion: HifzStep? = null,
): PaddingValues? {
    val shape = LocalWindowShape.current
    val split = tabletopSplit(shape)
    if (practice == null && split != null) {
        return PaddingValues(top = statusBarRoom(tafsir), bottom = shape.size.height - split.pageEnd)
    }
    return when {
        docked -> dockedBarPadding(practice, tafsir, portion)
        tafsir || readerChrome(shape) == ReaderChrome.BARS -> null
        else -> PaddingValues(top = statusBarRoom(tafsir = false))
    }
}

/**
 * Room around the page for a bar that never hides: the controls of a running session below it, and the status bar
 * above it. The page is centred in the height it gets, so once the bar takes the bottom its top would climb to the
 * edge of the screen, under the notch or the Dynamic Island and the rounded corners. The tafsir list keeps its own
 * room for the bars ([TafsirMode]). The memorization has controls of its own
 * ([practicePadding]).
 */
@Composable
private fun dockedBarPadding(
    practice: Memorization?,
    tafsir: Boolean,
    portion: HifzStep?,
): PaddingValues {
    if (practice != null) return practicePadding(portion)
    val density = LocalDensity.current
    val bottom = with(density) { WindowInsets.stableNavigationBars.getBottom(this).toDp() }
    return PaddingValues(top = statusBarRoom(tafsir), bottom = bottom + sessionBarHeight() + FloatingBarMargin)
}

/** The status bar's height above a mushaf page, shown or hidden; none over the [tafsir] list, which pads itself. */
@Composable
private fun statusBarRoom(tafsir: Boolean): Dp =
    if (tafsir) 0.dp else with(LocalDensity.current) { WindowInsets.stableStatusBars.getTop(this).toDp() }
