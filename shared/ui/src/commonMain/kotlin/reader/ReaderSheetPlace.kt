package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.BesidePageScrim
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetPlace
import com.haithamassoli.aywabayan.ui.designsystem.components.sheetIn

/**
 * The half of a wide window a sheet over the reader opens in, so that it does not cover the ayah it is about; `null`
 * where the window holds one page's width, and the sheet opens at its foot as on a phone. The left half, where the
 * tafsir and the text mushaf have their text and the page beside it shows the ayah too; the right one for an ayah
 * of the left page of a [spread]. Where one page stands [alone] in the middle, the sheet keeps to the left edge and is
 * as narrow as on a phone: a line is read from its right end, which stays clear.
 *
 * @param page the printed page the sheet was opened on, `null` for one about the reader as a whole («العرض»). The study
 *   of a word stays there when its arrows lead over to the other page: the next arrow would leave the finger, and the
 *   page still points at the word it was opened on.
 * @param sizesText the sheet sets the size of the text in the left half, which has to stay in sight.
 */
internal fun readerSheetPane(
    shape: WindowShape,
    spread: Boolean,
    alone: Boolean,
    page: Int?,
    sizesText: Boolean = false,
): ClosedRange<Dp>? {
    val panes = shape.panes
    return when {
        panes == null || !fitsSpread(shape) -> null
        alone -> EdgeSheet.start..minOf(EdgeSheet.endInclusive, panes.leftEnd)
        sizesText || (spread && page != null && page % 2 == 0) -> panes.rightStart..shape.size.width
        else -> 0.dp..panes.leftEnd
    }
}

/** Where a sheet opened from the reader stands ([readerSheetPane]); over the panel while memorizing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun readerSheetPlace(
    position: ReaderPosition,
    practicing: Boolean,
    page: Int? = null,
    sizesText: Boolean = false,
): SheetPlace {
    if (practicing) return practiceSheetPlace()
    val shape = LocalWindowShape.current
    val pane = readerSheetPane(shape, position.spread, alone = position.list != null, page, sizesText)
    return when (pane) {
        null -> SheetPlace()
        else -> sheetIn(pane, shape.size.width, BottomSheetDefaults.SheetMaxWidth, BesidePageScrim)
    }
}

/** At the left edge, beside a page in the middle of a window that has room for two. */
private val EdgeSheet = 16.dp..456.dp
