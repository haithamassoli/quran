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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.study.WordStudy
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.data.settings.WordMark
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkDot
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkSwatches
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.practice_coach_ayah_hint
import com.haithamassoli.aywabayan.ui.resources.practice_coach_ayah_title
import com.haithamassoli.aywabayan.ui.resources.practice_coach_mark_hint
import com.haithamassoli.aywabayan.ui.resources.practice_coach_mark_title
import com.haithamassoli.aywabayan.ui.resources.practice_coach_peek_hint
import com.haithamassoli.aywabayan.ui.resources.practice_coach_peek_title
import com.haithamassoli.aywabayan.ui.resources.practice_coach_step_hint
import com.haithamassoli.aywabayan.ui.resources.practice_coach_step_title
import com.haithamassoli.aywabayan.ui.resources.practice_coach_step_word_hint
import com.haithamassoli.aywabayan.ui.resources.practice_mark_label
import com.haithamassoli.aywabayan.ui.resources.practice_marks
import com.haithamassoli.aywabayan.ui.resources.practice_no_marks
import com.haithamassoli.aywabayan.ui.resources.practice_skip
import com.haithamassoli.aywabayan.ui.resources.practice_unmark
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/*
 * What the memorization mode shows over the page: the colour popover next to a long-pressed word, the tour card
 * above the bar and the sheet of marked words. Each one is small and sits where the reader is already looking.
 */

/**
 * The colours of a mark, in a pill just above the long-pressed word (below it near the top of the screen). The
 * word stays visible meanwhile ([Memorization.choosingColor]), so the reader sees what they are marking.
 */
@Composable
internal fun MarkPopover(
    page: MushafPage?,
    geometry: PageGeometry,
    practice: Memorization?,
) {
    val word = practice?.choosingColor ?: return
    val anchor = page?.takeIf { it.number == practice.page }?.wordRect(word, geometry) ?: return
    val margin = with(LocalDensity.current) { POPOVER_MARGIN.roundToPx() }
    val provider = remember(anchor, margin) { NextToWord(anchor, margin) }
    val marked = practice.marks.color(word)
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = { practice.choosingColor = null },
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, AyWaBayanThemeTokens.colors.pillBorder),
            shadowElevation = 6.dp,
        ) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                MarkSwatches(marked, choose = { color ->
                    practice.marks.set(word, color)
                    practice.choosingColor = null
                })
                if (marked != null) {
                    IconButton(onClick = {
                        practice.marks.remove(word.toString())
                        practice.choosingColor = null
                    }) {
                        Icon(
                            painterResource(Res.drawable.ic_study_close),
                            stringResource(Res.string.practice_unmark),
                            tint = AyWaBayanThemeTokens.colors.secondaryText,
                        )
                    }
                }
            }
        }
    }
}

/** The word's box on the page, in the page's own pixels. */
internal fun MushafPage.wordRect(
    word: WordRef,
    geometry: PageGeometry,
): IntRect? {
    for (line in lines) {
        val box = line.words.firstOrNull { it.word == word } ?: continue
        val top = geometry.imageTop + geometry.rowTop(line.number)
        return IntRect(
            left = geometry.imageLeft + (box.left * geometry.imageWidth).toInt(),
            top = top,
            right = geometry.imageLeft + (box.right * geometry.imageWidth).toInt(),
            bottom = top + geometry.rowPitch,
        )
    }
    return null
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
        return IntOffset(x, if (above >= margin) above else target.bottom + margin)
    }
}

/**
 * The first-visit tour, taught on the real page: each card names one gesture and moves on once the reader has
 * done it ([PracticeTour]). Nothing covers the page but this card, so every gesture can be tried at once.
 */
@Composable
internal fun PracticeCoach(
    practice: Memorization,
    modifier: Modifier = Modifier,
) {
    // While the words reveal themselves the ＋ the last card names is not on the bar.
    val step = practice.tour.step?.takeUnless { practice.playing } ?: return
    val (title, hint) =
        when (step) {
            CoachStep.PEEK -> {
                Res.string.practice_coach_peek_title to Res.string.practice_coach_peek_hint
            }

            CoachStep.AYAH -> {
                Res.string.practice_coach_ayah_title to Res.string.practice_coach_ayah_hint
            }

            CoachStep.MARK -> {
                Res.string.practice_coach_mark_title to Res.string.practice_coach_mark_hint
            }

            CoachStep.STEP -> {
                val byWord = practice.options.byWord
                Res.string.practice_coach_step_title to
                    (if (byWord) Res.string.practice_coach_step_word_hint else Res.string.practice_coach_step_hint)
            }
        }
    Surface(
        modifier.padding(horizontal = 16.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = 6.dp,
    ) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(title),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "‎${(step.ordinal + 1).toArabicIndicDigits()} / ${CoachStep.entries.size.toArabicIndicDigits()}",
                    style = MaterialTheme.typography.labelMedium,
                )
                TextButton(onClick = practice.tour::finish) {
                    Text(stringResource(Res.string.practice_skip), color = MaterialTheme.colorScheme.inversePrimary)
                }
            }
            Text(
                stringResource(hint),
                Modifier.padding(end = 12.dp, bottom = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/**
 * Every marked word of the mushaf, in reading order. A row names the word itself (from the study data, when it
 * has it), its surah, ayah and page; a tap opens the page, the cross removes the mark.
 */
@Composable
internal fun MarksSheet(
    practice: Memorization,
    navigate: (Int) -> Unit,
    close: () -> Unit,
) {
    val study = koinInject<StudyRepository>()
    val marks =
        practice.options.marks.entries
            .mapNotNull { (key, mark) -> MarkedWord.of(key, mark) }
            .sortedWith(compareBy({ it.word.ayah.surah }, { it.word.ayah.ayah }, { it.word.word }))
    val texts by produceState(emptyMap<WordRef, String>(), marks.map { it.word }) {
        value = marks.mapNotNull { marked -> study.textOf(marked.word)?.let { marked.word to it } }.toMap()
    }
    val colors = AyWaBayanThemeTokens.colors
    ModalBottomSheet(onDismissRequest = close) {
        Column(Modifier.padding(bottom = 16.dp)) {
            Text(
                stringResource(Res.string.practice_marks),
                Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            if (marks.isEmpty()) {
                Text(
                    stringResource(Res.string.practice_no_marks),
                    Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    color = colors.secondaryText,
                )
            }
            LazyColumn(Modifier.heightIn(max = MARKS_MAX_HEIGHT)) {
                items(marks, key = { it.key }) { marked ->
                    MarkRow(marked, texts[marked.word], remove = { practice.marks.remove(marked.key) }) {
                        close()
                        navigate(marked.page)
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkRow(
    marked: MarkedWord,
    text: String?,
    remove: () -> Unit,
    open: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = open)
            .padding(start = 24.dp, end = 8.dp)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MarkDot(marked.color)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            text?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            Text(
                stringResource(
                    Res.string.practice_mark_label,
                    marked.word.ayah.surahInfo.nameArabic,
                    marked.word.ayah.ayah
                        .toArabicIndicDigits(),
                    marked.page.toArabicIndicDigits(),
                ),
                color = colors.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        IconButton(onClick = remove) {
            Icon(
                painterResource(Res.drawable.ic_study_close),
                stringResource(Res.string.practice_unmark),
                Modifier.size(20.dp),
                tint = colors.secondaryText,
            )
        }
    }
}

private class MarkedWord(
    val key: String,
    val word: WordRef,
    val page: Int,
    val color: MarkColor,
) {
    companion object {
        fun of(
            key: String,
            mark: WordMark,
        ): MarkedWord? {
            val ayah = AyahKey.parse(key.substringBeforeLast(':'))
            val word = key.substringAfterLast(':').toIntOrNull()?.takeIf { it >= 1 }
            return if (ayah == null ||
                word == null
            ) {
                null
            } else {
                MarkedWord(key, WordRef(ayah, word), mark.page, mark.color)
            }
        }
    }
}

internal suspend fun StudyRepository.textOf(word: WordRef): String? =
    try {
        word(word)?.let(WordStudy::text)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // The list still names the surah, ayah and page; the word itself is only a convenience.
        null
    }

private val POPOVER_MARGIN = 8.dp
private val MARKS_MAX_HEIGHT = 420.dp
