package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdItem
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_ahead_page
import com.haithamassoli.aywabayan.ui.resources.wird_ahead_pages
import com.haithamassoli.aywabayan.ui.resources.wird_left
import com.haithamassoli.aywabayan.ui.resources.wird_offer_open_line
import com.haithamassoli.aywabayan.ui.resources.wird_rest
import org.jetbrains.compose.resources.stringResource

/**
 * What a wird asks of its day, and the pages it is read from: «٢٠ صفحة · ص ٣٦٢–٣٨١». Of one that was begun, what is
 * left of it: its pages are those still to read.
 */
@Composable
internal fun WirdItem.portion(): String =
    with(stand) {
        when {
            state == WirdState.OPEN && value > 0 -> counted(value, formsOf(pages))

            state == WirdState.OPEN -> stringResource(Res.string.wird_offer_open_line)

            // A pause on a day of rest.
            target == 0 -> stringResource(Res.string.wird_rest)

            state == WirdState.PART && surah == null -> progressText(value, target, pages)

            else -> pagesAsked()
        }
    }

@Composable
private fun WirdItem.pagesAsked(): String {
    val begun = stand.run { pending && pages && value > 0 } && first != null
    val amount =
        when {
            stand.state == WirdState.DONE -> maxOf(stand.value, stand.target)
            begun -> stand.left
            else -> stand.target
        }
    val said = counted(amount, formsOf(stand.pages))
    return listOfNotNull(
        if (begun) stringResource(Res.string.wird_left, said) else said,
        rangeText(first, last, amount),
    ).joinToString(" · ")
}

/** «ص ٣٦٢–٣٨١»; `null` when some between the two were read already, as the range would ask for them again. */
@Composable
internal fun rangeText(
    first: Int?,
    last: Int?,
    amount: Int,
): String? =
    when {
        first == null || last == null || amount <= last - first -> null
        first == last -> stringResource(Res.string.wird_ahead_page, first.toArabicIndicDigits())
        else -> stringResource(Res.string.wird_ahead_pages, first.toArabicIndicDigits(), last.toArabicIndicDigits())
    }
