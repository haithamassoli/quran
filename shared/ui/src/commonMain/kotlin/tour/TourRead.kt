package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_reader_index
import com.haithamassoli.aywabayan.ui.resources.ic_search
import com.haithamassoli.aywabayan.ui.resources.ic_settings
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.reader_listen
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.reader_reading
import com.haithamassoli.aywabayan.ui.resources.search_open
import com.haithamassoli.aywabayan.ui.resources.tour_marks
import com.haithamassoli.aywabayan.ui.resources.tour_marks_add
import com.haithamassoli.aywabayan.ui.resources.tour_marks_body
import com.haithamassoli.aywabayan.ui.resources.tour_marks_colors
import com.haithamassoli.aywabayan.ui.resources.tour_marks_hint
import com.haithamassoli.aywabayan.ui.resources.tour_marks_number
import com.haithamassoli.aywabayan.ui.resources.tour_marks_task_bookmark
import com.haithamassoli.aywabayan.ui.resources.tour_marks_task_modes
import com.haithamassoli.aywabayan.ui.resources.tour_read
import com.haithamassoli.aywabayan.ui.resources.tour_read_body
import com.haithamassoli.aywabayan.ui.resources.tour_read_hint_page
import com.haithamassoli.aywabayan.ui.resources.tour_read_hint_search
import com.haithamassoli.aywabayan.ui.resources.tour_read_page
import com.haithamassoli.aywabayan.ui.resources.tour_read_place
import com.haithamassoli.aywabayan.ui.resources.tour_read_surah
import com.haithamassoli.aywabayan.ui.resources.tour_read_task_bars
import com.haithamassoli.aywabayan.ui.resources.tour_read_task_search
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Tap the page for the bars, then the magnifier for a page search, as in the reader. */
@Composable
internal fun ReadLesson(
    done: Set<TourTask>,
    complete: (TourTask) -> Unit,
) {
    StepColumn {
        LessonIntro(stringResource(Res.string.tour_read), stringResource(Res.string.tour_read_body))
        ReadCard(complete)
        TaskList(
            listOf(
                TourTask.SHOW_BARS to stringResource(Res.string.tour_read_task_bars),
                TourTask.SEARCH to stringResource(Res.string.tour_read_task_search),
            ),
            done,
        )
    }
}

// A card of its own: inside the lesson's column, AnimatedVisibility would resolve to the column's version.
@Composable
private fun ReadCard(complete: (TourTask) -> Unit) {
    var bars by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    val verses = rememberFatiha()
    PracticeCard(Modifier.height(CARD_HEIGHT)) {
        SamplePage(verses) {
            bars = !bars
            searched = false
            if (bars) complete(TourTask.SHOW_BARS)
        }
        AnimatedVisibility(bars, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
            ReaderTopBar(searched, onSearch = {
                searched = !searched
                complete(TourTask.SEARCH)
            })
        }
        AnimatedVisibility(
            bars,
            Modifier.align(Alignment.BottomCenter).padding(12.dp),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            ReaderToolbar()
        }
        AnimatedVisibility(
            searched,
            Modifier.align(Alignment.TopCenter).padding(top = 60.dp, start = 12.dp, end = 12.dp),
            enter = fadeIn() + scaleIn(initialScale = POP_SCALE),
            exit = fadeOut(),
        ) {
            SearchResult()
        }
        if (!searched) {
            HintBubble(
                stringResource(if (bars) Res.string.tour_read_hint_search else Res.string.tour_read_hint_page),
                if (bars) {
                    Modifier.align(Alignment.TopEnd).padding(top = 60.dp, end = 10.dp)
                } else {
                    Modifier.align(Alignment.Center)
                },
            )
        }
    }
}

/** The page itself: one tap anywhere toggles the bars, as in the reader. */
@Composable
private fun SamplePage(
    verses: Map<Int, String>,
    onTap: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val pageLabel = stringResource(Res.string.tour_read_page)
    Column(
        Modifier
            .fillMaxSize()
            .clickable(role = Role.Button, onClick = onTap)
            .semantics { contentDescription = pageLabel }
            .padding(start = 22.dp, end = 22.dp, top = 58.dp, bottom = 70.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(colors.quranSection, RoundedCornerShape(8.dp))
                .border(1.dp, colors.separator, RoundedCornerShape(8.dp))
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(Res.string.tour_read_surah), style = quranStyle(16.sp), color = colors.quranTint)
        }
        QuranLines(verses, from = 1, to = 5, Modifier.clearAndSetSemantics {}, quranStyle(18.sp))
    }
}

/** The reader's top bar in miniature: index and mode on the right, search and settings on the left. */
@Composable
private fun ReaderTopBar(
    searched: Boolean,
    onSearch: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(colors.quranBars)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                painterResource(Res.drawable.ic_reader_index),
                null,
                Modifier.padding(10.dp).size(22.dp),
                tint = colors.tint,
            )
            Text(
                stringResource(Res.string.reader_reading),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.tint,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onSearch,
                shapes = IconButtonDefaults.shapes(),
                modifier =
                    Modifier
                        .size(48.dp)
                        .then(if (searched) Modifier else Modifier.border(2.dp, colors.tint, CircleShape)),
                colors =
                    IconButtonDefaults.iconButtonColors(
                        containerColor = if (searched) colors.tintHighlight else colors.quranBars,
                        contentColor = colors.tint,
                    ),
            ) {
                Icon(painterResource(Res.drawable.ic_search), stringResource(Res.string.search_open))
            }
            Icon(
                painterResource(Res.drawable.ic_settings),
                null,
                Modifier.padding(12.dp).size(22.dp),
                tint = colors.tint,
            )
        }
    }
}

/** The floating toolbar: the page slider, the page number and «استماع». Decorative here. */
@Composable
private fun ReaderToolbar() {
    val colors = AyWaBayanThemeTokens.colors
    val shape = CircleShape
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(colors.quranSecondaryBackground, shape)
            .border(1.dp, colors.separator, shape)
            .padding(start = 14.dp, end = 6.dp)
            .clearAndSetSemantics {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.weight(1f).height(6.dp).background(colors.sliderTrack, CircleShape)) {
            Spacer(Modifier.fillMaxWidth(SLIDER_SHARE).height(6.dp).background(colors.tint, CircleShape))
        }
        Text(
            1.toArabicIndicDigits(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = colors.text,
        )
        Row(
            Modifier
                .height(36.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painterResource(Res.drawable.ic_headphones),
                null,
                Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
            Text(
                stringResource(Res.string.reader_listen),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
private fun SearchResult() {
    val colors = MaterialTheme.colorScheme
    val page = stringResource(Res.string.reader_page_number, EXAMPLE_PAGE.toArabicIndicDigits())
    val place = stringResource(Res.string.tour_read_place)
    PracticePanel(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                EXAMPLE_PAGE.toArabicIndicDigits(),
                Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainerHighest, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurface,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(page, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Text(place, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            }
        }
    }
}

private const val SLIDER_SHARE = 0.08f
private const val EXAMPLE_PAGE = 50
