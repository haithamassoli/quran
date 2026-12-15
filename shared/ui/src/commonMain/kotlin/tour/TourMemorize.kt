package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.DeepInk
import com.haithamassoli.aywabayan.ui.listening.Gold
import com.haithamassoli.aywabayan.ui.listening.ListeningBackdrop
import com.haithamassoli.aywabayan.ui.listening.ListeningBackground
import com.haithamassoli.aywabayan.ui.listening.Pearl
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.tour_listen
import com.haithamassoli.aywabayan.ui.resources.tour_listen_alafasy
import com.haithamassoli.aywabayan.ui.resources.tour_listen_body
import com.haithamassoli.aywabayan.ui.resources.tour_listen_husary
import com.haithamassoli.aywabayan.ui.resources.tour_listen_mic
import com.haithamassoli.aywabayan.ui.resources.tour_listen_mic_stop
import com.haithamassoli.aywabayan.ui.resources.tour_listen_minshawi
import com.haithamassoli.aywabayan.ui.resources.tour_listen_missed
import com.haithamassoli.aywabayan.ui.resources.tour_listen_pause
import com.haithamassoli.aywabayan.ui.resources.tour_listen_play
import com.haithamassoli.aywabayan.ui.resources.tour_listen_position
import com.haithamassoli.aywabayan.ui.resources.tour_listen_privacy
import com.haithamassoli.aywabayan.ui.resources.tour_listen_recite
import com.haithamassoli.aywabayan.ui.resources.tour_listen_reciter
import com.haithamassoli.aywabayan.ui.resources.tour_listen_task_mic
import com.haithamassoli.aywabayan.ui.resources.tour_listen_task_play
import com.haithamassoli.aywabayan.ui.resources.tour_listen_task_reciter
import com.haithamassoli.aywabayan.ui.resources.tour_memorize
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_body
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_hidden
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_hidden_feedback
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_hide
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_hide_ayah
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_last_hidden
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_mark
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_marked
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_marked_feedback
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_next
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_next_feedback
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_peek
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_peeked
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_show_ayah
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_shown
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_task_mark
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_task_peek
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_task_reveal
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_unmark
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_unmarked_feedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Hidden words, as in «وضع الحفظ»: tap a word for a two-second peek, tap twice to mark it, tap the ayah number to
 * show the whole ayah, and ＋/− to show or hide the next one. Nothing here is saved.
 */
@Composable
internal fun MemorizeLesson(
    done: Set<TourTask>,
    complete: (TourTask) -> Unit,
) {
    val verses = rememberFatiha()
    val card = remember { MemorizeCard() }
    LaunchedEffect(card.peek) {
        if (card.peek != null) {
            delay(PEEK_MILLIS)
            card.endPeek()
        }
    }
    StepColumn(arrangement = Arrangement.spacedBy(16.dp)) {
        LessonIntro(stringResource(Res.string.tour_memorize), stringResource(Res.string.tour_memorize_body))
        PracticeCard {
            Column(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                QuranLines(verses, from = 1, to = 1, Modifier.clearAndSetSemantics {}, quranStyle(20.sp))
                HiddenAyahs(verses, card, complete)
                Text(
                    card.feedback?.let { stringResource(it) } ?: "",
                    Modifier.fillMaxWidth().heightIn(min = 22.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
                RevealButtons(onShow = card::showNext, onHide = card::hideLast)
            }
        }
        TaskList(
            listOf(
                TourTask.PEEK to stringResource(Res.string.tour_memorize_task_peek),
                TourTask.REVEAL to stringResource(Res.string.tour_memorize_task_reveal),
                TourTask.MARK to stringResource(Res.string.tour_memorize_task_mark),
            ),
            done,
        )
    }
}

@Composable
private fun HiddenAyahs(
    verses: Map<Int, String>,
    card: MemorizeCard,
    complete: (TourTask) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        MemorizeCard.AYAHS.forEach { ayah ->
            val words = verses[ayah]?.split(' ') ?: List(PLACEHOLDER_WORDS) { "" }
            words.forEachIndexed { index, text ->
                val key = WordKey(ayah, index)
                HiddenWord(
                    text = text,
                    ayah = ayah,
                    shown = card.isShown(key),
                    peeking = card.isPeeking(key),
                    marked = key in card.marked,
                    onPeek = {
                        card.peek(key)
                        complete(TourTask.PEEK)
                    },
                    onMark = {
                        card.toggleMark(key)
                        complete(TourTask.MARK)
                    },
                )
            }
            AyahPin(ayah, ayah in card.pinned) {
                card.togglePin(ayah)
                complete(TourTask.REVEAL)
            }
        }
    }
}

/**
 * A word the reader recalls. Hidden, it keeps its width and a line under it; a peek shows it in the tint colour,
 * a mark gives it the orange highlight and an orange line. Double tap marks; screen readers mark with an action.
 */
@Composable
private fun HiddenWord(
    text: String,
    ayah: Int,
    shown: Boolean,
    peeking: Boolean,
    marked: Boolean,
    onPeek: () -> Unit,
    onMark: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val swatch = colors.bookmarkOrange
    val hiddenLabel = stringResource(Res.string.tour_memorize_hidden, ayah.toArabicIndicDigits())
    val peekLabel = stringResource(Res.string.tour_memorize_peek)
    val markLabel = stringResource(if (marked) Res.string.tour_memorize_unmark else Res.string.tour_memorize_mark)
    val markedState = stringResource(Res.string.tour_memorize_marked)
    val background by animateColorAsState(
        if (marked) swatch.selection else Color.Transparent,
        MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    val line = if (marked) swatch.icon else colors.separator
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 36.dp + (text.length * LETTER_WIDTH).dp)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .drawBehind {
                if (!shown || text.isEmpty()) {
                    val y = size.height - 2.dp.toPx()
                    drawLine(line, Offset(4.dp.toPx(), y), Offset(size.width - 4.dp.toPx(), y), 3.dp.toPx())
                }
            }.combinedClickable(
                role = Role.Button,
                onClickLabel = peekLabel,
                onClick = onPeek,
                onDoubleClick = onMark,
            ).semantics {
                contentDescription = if (shown && text.isNotEmpty()) text else hiddenLabel
                if (marked) stateDescription = markedState
                customActions =
                    listOf(
                        CustomAccessibilityAction(markLabel) {
                            onMark()
                            true
                        },
                    )
            }.padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (shown && text.isNotEmpty()) {
            Text(
                text,
                style = quranStyle(20.sp),
                color = if (peeking) MaterialTheme.colorScheme.primary else colors.quranText,
            )
        }
    }
}

/** The ayah number pins the whole ayah open, and unpins it. */
@Composable
private fun AyahPin(
    ayah: Int,
    pinned: Boolean,
    onToggle: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val digits = ayah.toArabicIndicDigits()
    val label =
        stringResource(if (pinned) Res.string.tour_memorize_hide_ayah else Res.string.tour_memorize_show_ayah, digits)
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (pinned) colors.tintHighlight else MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(2.dp, if (pinned) colors.tint else colors.separator, CircleShape)
            .toggleable(pinned, role = Role.Switch, onValueChange = { onToggle() })
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(digits, style = quranStyle(18.sp), color = colors.quranTint)
    }
}

/** ＋ and − side by side as connected buttons: rounded on the outside, tighter where they meet. */
@Composable
private fun RevealButtons(
    onShow: () -> Unit,
    onHide: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onShow,
            modifier = Modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 10.dp, bottomEnd = 10.dp),
        ) {
            Icon(painterResource(Res.drawable.ic_add), null, Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(Res.string.tour_memorize_next), fontWeight = FontWeight.Bold)
        }
        FilledTonalButton(
            onClick = onHide,
            modifier = Modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 24.dp, bottomEnd = 24.dp),
        ) {
            Icon(painterResource(Res.drawable.ic_remove), null, Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(Res.string.tour_memorize_hide), fontWeight = FontWeight.Bold)
        }
    }
}

private const val PLACEHOLDER_WORDS = 3
private const val LETTER_WIDTH = 4
private const val PEEK_MILLIS = 2_000L
