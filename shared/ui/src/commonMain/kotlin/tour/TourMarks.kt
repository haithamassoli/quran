package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.bookmark
import com.haithamassoli.aywabayan.ui.reader.ReaderMode
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_blue
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_green
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_orange
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_red
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.reader_reading
import com.haithamassoli.aywabayan.ui.resources.tour_marks
import com.haithamassoli.aywabayan.ui.resources.tour_marks_add
import com.haithamassoli.aywabayan.ui.resources.tour_marks_body
import com.haithamassoli.aywabayan.ui.resources.tour_marks_bookmarked
import com.haithamassoli.aywabayan.ui.resources.tour_marks_colors
import com.haithamassoli.aywabayan.ui.resources.tour_marks_hint
import com.haithamassoli.aywabayan.ui.resources.tour_marks_modes_closed
import com.haithamassoli.aywabayan.ui.resources.tour_marks_modes_open
import com.haithamassoli.aywabayan.ui.resources.tour_marks_number
import com.haithamassoli.aywabayan.ui.resources.tour_marks_task_bookmark
import com.haithamassoli.aywabayan.ui.resources.tour_marks_task_modes
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private class Swatch(
    val color: BookmarkColor,
    val name: StringResource,
)

private val swatches =
    listOf(
        Swatch(BookmarkColor.RED, Res.string.bookmark_color_red),
        Swatch(BookmarkColor.BLUE, Res.string.bookmark_color_blue),
        Swatch(BookmarkColor.GREEN, Res.string.bookmark_color_green),
        Swatch(BookmarkColor.ORANGE, Res.string.bookmark_color_orange),
    )

/** Tap or hold the ayah number for a bookmark colour, then open the modes from «وضع القراءة». */
@Composable
internal fun MarksLesson(
    done: Set<TourTask>,
    complete: (TourTask) -> Unit,
) {
    StepColumn {
        LessonIntro(stringResource(Res.string.tour_marks), stringResource(Res.string.tour_marks_body))
        MarksCard(complete)
        TaskList(
            listOf(
                TourTask.BOOKMARK to stringResource(Res.string.tour_marks_task_bookmark),
                TourTask.MODES to stringResource(Res.string.tour_marks_task_modes),
            ),
            done,
        )
    }
}

@Composable
private fun MarksCard(complete: (TourTask) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    var color by remember { mutableStateOf<BookmarkColor?>(null) }
    var modes by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf(false) }
    val verses = rememberFatiha()
    // At least as tall as the mockup's card, and taller when large text needs it, so no ayah is cut off.
    PracticeCard(Modifier.heightIn(min = CARD_HEIGHT)) {
        Column(Modifier.fillMaxWidth().heightIn(min = CARD_HEIGHT)) {
            ModeButton(modes) {
                modes = !modes
                picking = false
                complete(TourTask.MODES)
            }
            BookmarkedAyah(
                verses,
                color,
                onMissNumber = { hint = true },
                onOpenNumber = {
                    picking = true
                    modes = false
                    hint = false
                },
            )
        }
        AnimatedVisibility(
            picking,
            Modifier.align(Alignment.Center).padding(top = 40.dp),
            enter = fadeIn() + scaleIn(initialScale = POP_SCALE),
            exit = fadeOut(),
        ) {
            SwatchPicker(color) {
                color = it
                picking = false
                complete(TourTask.BOOKMARK)
            }
        }
        AnimatedVisibility(
            modes,
            Modifier.align(Alignment.TopStart).padding(top = 56.dp, start = 10.dp),
            enter = fadeIn() + scaleIn(initialScale = POP_SCALE),
            exit = fadeOut(),
        ) {
            ModeList()
        }
        if (hint && !picking) {
            HintBubble(
                stringResource(Res.string.tour_marks_hint),
                Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
            )
        }
    }
}

/**
 * The ayah takes the light colour of its bookmark, and its number the strong one. A tap on the words instead of the
 * number points to the number ([onMissNumber]), as the page would give them to the study of a word.
 */
@Composable
private fun BookmarkedAyah(
    verses: Map<Int, String>,
    color: BookmarkColor?,
    onMissNumber: () -> Unit,
    onOpenNumber: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val tint by animateColorAsState(
            color?.let { colors.bookmark(it).selection } ?: colors.quranBackground,
            MaterialTheme.motionScheme.defaultEffectsSpec(),
        )
        FlowRow(
            Modifier.background(tint, RoundedCornerShape(14.dp)).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.Center,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            val ayah = verses[BOOKMARKED_AYAH]
            if (ayah != null) {
                val missed by rememberUpdatedState(onMissNumber)
                Text(
                    ayah,
                    // Screen readers go straight to the number, which names its action.
                    Modifier.clearAndSetSemantics {}.pointerInput(Unit) { detectTapGestures { missed() } },
                    style = quranStyle(),
                )
            } else {
                SampleLines(1, Modifier.width(150.dp).height(34.dp))
            }
            val colorName = swatches.firstOrNull { it.color == color }?.let { stringResource(it.name) }
            AyahNumberButton(
                ring = color?.let { colors.bookmark(it).icon },
                state = colorName?.let { stringResource(Res.string.tour_marks_bookmarked, it) },
                onOpen = onOpenNumber,
            )
        }
        QuranLines(verses, from = BOOKMARKED_AYAH + 1, to = BOOKMARKED_AYAH + 2, Modifier.clearAndSetSemantics {})
    }
}

/** «وضع القراءة» on the reader's top bar, the way to the other modes. */
@Composable
private fun ModeButton(
    open: Boolean,
    onClick: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(colors.quranBars)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeToggle(open, onClick)
    }
}

@Composable
private fun ModeToggle(
    open: Boolean,
    onClick: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val state = stringResource(if (open) Res.string.tour_marks_modes_open else Res.string.tour_marks_modes_closed)
    TextButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        // The chevron turns, but a screen reader needs the open or closed list in words.
        modifier = Modifier.heightIn(min = 48.dp).semantics { stateDescription = state },
        colors =
            ButtonDefaults.textButtonColors(
                containerColor = if (open) colors.tintHighlight else colors.quranBars,
                contentColor = colors.tint,
            ),
    ) {
        Icon(painterResource(Res.drawable.ic_menu_book), null, Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text(stringResource(Res.string.reader_reading), fontWeight = FontWeight.Bold)
        Icon(
            painterResource(Res.drawable.ic_study_chevron),
            null,
            Modifier.size(16.dp).rotate(if (open) UP else DOWN),
        )
    }
}

/**
 * The ayah number opens the colours on a tap or a long press, as on the page. Screen readers hear the bookmark's
 * colour as the number's [state], since the ring only shows it.
 */
@Composable
private fun AyahNumberButton(
    ring: Color?,
    state: String?,
    onOpen: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val add = stringResource(Res.string.tour_marks_add)
    val label = stringResource(Res.string.tour_marks_number, BOOKMARKED_AYAH.toArabicIndicDigits())
    Box(
        Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(2.dp, ring ?: colors.separator, CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = add,
                onLongClickLabel = add,
                onLongClick = onOpen,
                onClick = onOpen,
            ).semantics {
                contentDescription = label
                if (state != null) stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        AyahMedallion(BOOKMARKED_AYAH, colors.quranTint)
    }
}

/** The chosen colour also squares off and gets a ring, so it does not rest on hue alone. */
@Composable
private fun SwatchPicker(
    selected: BookmarkColor?,
    choose: (BookmarkColor) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val groupLabel = stringResource(Res.string.tour_marks_colors)
    PracticePanel(shape = RoundedCornerShape(32.dp)) {
        Row(Modifier.selectableGroup().semantics { contentDescription = groupLabel }) {
            swatches.forEach { swatch ->
                val chosen = swatch.color == selected
                val corner by animateDpAsState(
                    if (chosen) 9.dp else 16.dp,
                    MaterialTheme.motionScheme.fastSpatialSpec(),
                )
                val name = stringResource(swatch.name)
                val icon = colors.bookmark(swatch.color).icon
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .selectable(chosen, role = Role.RadioButton) { choose(swatch.color) }
                        .semantics { contentDescription = name },
                    contentAlignment = Alignment.Center,
                ) {
                    val shape = RoundedCornerShape(corner)
                    Box(
                        Modifier
                            .size(36.dp)
                            .then(if (chosen) Modifier.border(2.dp, icon, shape) else Modifier)
                            .padding(if (chosen) 4.dp else 2.dp)
                            .background(icon, shape),
                    )
                }
            }
        }
    }
}

/** The six modes of the reader, «وضع القراءة» current. Shown, not chosen: the tour has no reader to switch. */
@Composable
private fun ModeList() {
    val colors = AyWaBayanThemeTokens.colors
    PracticePanel(Modifier.widthIn(min = 200.dp, max = 240.dp)) {
        ReaderMode.entries.forEachIndexed { index, mode ->
            val current = index == 0
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .background(
                        if (current) colors.tintHighlight else MaterialTheme.colorScheme.surfaceContainerHigh,
                        RoundedCornerShape(if (current) 16.dp else 12.dp),
                    ).padding(horizontal = 14.dp)
                    .semantics(mergeDescendants = true) { selected = current },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painterResource(mode.icon),
                    null,
                    Modifier.size(20.dp).then(if (mode.directional) Modifier.mirroredInRtl() else Modifier),
                    tint = if (current) colors.tint else colors.text,
                )
                Text(
                    stringResource(mode.label),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                    color = if (current) colors.tint else colors.text,
                )
            }
        }
    }
}

private const val BOOKMARKED_AYAH = 2
private const val DOWN = 90f
private const val UP = -90f
