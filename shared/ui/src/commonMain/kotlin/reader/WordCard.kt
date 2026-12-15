package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.study.WordStudy
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.data.settings.WordMark
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledMarkSwatches
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkDot
import com.haithamassoli.aywabayan.ui.designsystem.components.label
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_similar
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.ic_visibility
import com.haithamassoli.aywabayan.ui.resources.practice_mark_for_review
import com.haithamassoli.aywabayan.ui.resources.practice_mark_label
import com.haithamassoli.aywabayan.ui.resources.practice_marks
import com.haithamassoli.aywabayan.ui.resources.practice_no_marks
import com.haithamassoli.aywabayan.ui.resources.practice_show_ayah
import com.haithamassoli.aywabayan.ui.resources.practice_similar
import com.haithamassoli.aywabayan.ui.resources.practice_unmark
import com.haithamassoli.aywabayan.ui.resources.practice_word_hint
import com.haithamassoli.aywabayan.ui.resources.practice_word_marked
import com.haithamassoli.aywabayan.ui.resources.practice_word_place
import com.haithamassoli.aywabayan.ui.resources.study_close
import com.haithamassoli.aywabayan.ui.resources.tools_review
import com.haithamassoli.aywabayan.ui.study.panel.displayText
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The card of a long-pressed word, next to it (above, or below near the top of the screen): the word in the Hafs
 * font and where it is, its mark for review, and the ayah or its similar passages. The word stays visible meanwhile
 * ([Memorization.choosingColor]), so the reader sees what they act on.
 *
 * The page is drawn on a canvas, without a node per word, so a screen reader cannot reach a word to open this
 * card: marking a word and these actions stay gesture-only there. The weak spots, the similar passages and the
 * whole page are reachable from the tools sheet.
 */
@Composable
internal fun WordActionsCard(
    page: MushafPage?,
    geometry: PageGeometry,
    practice: Memorization?,
) {
    val word = practice?.choosingColor ?: return
    val anchor = page?.takeIf { it.number == practice.page }?.wordRect(word, geometry) ?: return
    val margin = with(LocalDensity.current) { POPOVER_MARGIN.roundToPx() }
    val provider = remember(anchor, margin) { NextToWord(anchor, margin) }
    val close = { practice.choosingColor = null }
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = close,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            modifier = Modifier.fadesIn(POPOVER_MARGIN).padding(horizontal = 8.dp).widthIn(max = CardMaxWidth),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, AyWaBayanThemeTokens.colors.pillBorder),
            shadowElevation = 8.dp,
        ) {
            WordActions(practice, word, close)
        }
    }
}

@Composable
private fun WordActions(
    practice: Memorization,
    word: WordRef,
    close: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val study = koinInject<StudyRepository>()
    val text by produceState<String?>(null, word) { value = study.displayTextOf(word) }
    val marked = practice.marks.color(word)
    val place =
        stringResource(
            Res.string.practice_word_place,
            word.ayah.ayah.toArabicIndicDigits(),
            word.word.toArabicIndicDigits(),
        )
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        WordHeader(text, place, close)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(Res.string.practice_mark_for_review),
                Modifier.semantics { heading() },
                color = colors.text,
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
            LabelledMarkSwatches(marked, choose = { practice.marks.choose(word, it) })
        }
        WordButtons(practice, word, close)
        Text(
            if (marked != null) {
                stringResource(Res.string.practice_word_marked)
            } else {
                stringResource(Res.string.practice_word_hint, stringResource(practice.options.defaultColor.label))
            },
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            color = colors.secondaryText,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

/** The word in the Hafs font over «الآية ٥٦ · الكلمة ٣», as the card's heading, and the close button. */
@Composable
private fun WordHeader(
    text: String?,
    place: String,
    close: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            text?.let {
                Text(
                    it,
                    fontFamily = rememberPackFont(PackFont.HAFS),
                    fontSize = 26.sp,
                    lineHeight = 44.sp,
                    color = colors.text,
                )
            }
            Text(place, color = colors.secondaryText, style = MaterialTheme.typography.bodyMedium)
        }
        FilledTonalIconButton(onClick = close, shapes = IconButtonDefaults.shapes()) {
            Icon(painterResource(Res.drawable.ic_study_close), stringResource(Res.string.study_close))
        }
    }
}

@Composable
private fun WordButtons(
    practice: Memorization,
    word: WordRef,
    close: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = {
                practice.showAyah(word.ayah)
                close()
            },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
        ) {
            Icon(painterResource(Res.drawable.ic_visibility), null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.practice_show_ayah))
        }
        FilledTonalButton(
            onClick = {
                close()
                practice.compare(word.ayah)
            },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
        ) {
            Icon(painterResource(Res.drawable.ic_similar), null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.practice_similar))
        }
    }
}

/** Centred over [word] (relative to the page the popup is placed in), kept inside the window. */
private class NextToWord(
    private val word: IntRect,
    private val margin: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val target = word.translate(anchorBounds.topLeft)
        val widest = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
        val x = (target.center.x - popupContentSize.width / 2).coerceIn(margin, widest)
        val above = target.top - popupContentSize.height - margin
        // A card taller than the room on either side of a word in the middle stays on screen, over the page.
        val lowest = (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin)
        val y = if (above >= margin) above else (target.bottom + margin).coerceAtMost(lowest)
        return IntOffset(x, y)
    }
}

/** The word as the Hafs font draws it, for the card of a long-pressed word; see [textOf]. */
private suspend fun StudyRepository.displayTextOf(word: WordRef): String? =
    try {
        word(word)?.displayText
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // The card still says the ayah and the word's number.
        null
    }

private val POPOVER_MARGIN = 8.dp
private val CardMaxWidth = 400.dp
