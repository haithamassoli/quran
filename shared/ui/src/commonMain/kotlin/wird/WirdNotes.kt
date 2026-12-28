package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdOutlook
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_note_changes
import com.haithamassoli.aywabayan.ui.resources.wird_note_drops
import com.haithamassoli.aywabayan.ui.resources.wird_note_keeps
import com.haithamassoli.aywabayan.ui.resources.wird_note_paused
import org.jetbrains.compose.resources.stringResource

// What a wird that is not begun yet changes of those there are.

/** What becomes of the wird the reader has, when this one takes its place. */
@Composable
internal fun WirdOutlook.note(): String? {
    val page = at
    val said =
        when {
            drops -> stringResource(Res.string.wird_note_drops)
            !changes -> null
            page != null -> stringResource(Res.string.wird_note_keeps, page.toArabicIndicDigits())
            else -> stringResource(Res.string.wird_note_changes)
        }
    return listOfNotNull(said, pausedNote()).joinToString("\n").ifEmpty { null }
}

/** A wird begun during a pause waits with the others. */
@Composable
internal fun WirdOutlook.pausedNote(): String? = if (paused) stringResource(Res.string.wird_note_paused) else null
