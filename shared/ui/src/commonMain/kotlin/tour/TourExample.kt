package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.ReaderMode
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_other
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark
import com.haithamassoli.aywabayan.ui.resources.ic_more_horiz
import com.haithamassoli.aywabayan.ui.resources.ic_reader_index
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.ic_search
import com.haithamassoli.aywabayan.ui.resources.ic_settings
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.reader_reading
import com.haithamassoli.aywabayan.ui.resources.tour_example_word
import com.haithamassoli.aywabayan.ui.resources.tour_marked
import com.haithamassoli.aywabayan.ui.resources.tour_review
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The sample page has no reader state, pack text or microphone access. All its gestures are optional. */
@Composable
internal fun TourExample(lesson: Lesson) {
    val colors = AyWaBayanThemeTokens.colors
    var active by remember(lesson) { mutableStateOf(false) }
    var marked by remember(lesson) { mutableStateOf(false) }
    val practice = lesson == Lesson.PRACTICE
    val bookmark = lesson == Lesson.BOOKMARK
    LaunchedEffect(active) {
        if (practice && active) {
            delay(PEEK_MILLIS)
            active = false
        }
    }
    val prompt = stringResource(lesson.prompt)
    val caption =
        when {
            active -> stringResource(lesson.result)
            marked -> stringResource(Res.string.tour_marked)
            else -> prompt
        }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(288.dp), contentAlignment = Alignment.Center) {
            TourOrnament()
            val shape = RoundedCornerShape(18.dp)
            Surface(
                modifier =
                    Modifier
                        .size(236.dp, 254.dp)
                        .clip(shape)
                        .semantics { contentDescription = prompt }
                        .combinedClickable(
                            role = Role.Button,
                            onClick = { if (!bookmark || active) active = !active },
                            onLongClickLabel = if (bookmark) prompt else null,
                            onLongClick = if (bookmark) ({ active = true }) else null,
                            onDoubleClick = if (practice) ({ marked = !marked }) else null,
                        ),
                shape = shape,
                color = colors.secondaryGroupedBackground,
                border = BorderStroke(1.dp, colors.separator),
            ) {
                Crossfade(
                    active,
                    Modifier.clearAndSetSemantics {},
                    MaterialTheme.motionScheme.defaultEffectsSpec(),
                ) { shown ->
                    ExamplePage(lesson, shown, marked)
                }
            }
        }
        Text(
            caption,
            Modifier.padding(top = 18.dp).semantics { liveRegion = LiveRegionMode.Polite },
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = colors.tint,
            fontSize = 16.sp,
        )
    }
}

@Composable
private fun ExamplePage(
    lesson: Lesson,
    active: Boolean,
    marked: Boolean,
) {
    val bars = if (lesson == Lesson.READ) active else lesson == Lesson.FIND || lesson == Lesson.STUDY
    val practice = lesson == Lesson.PRACTICE || lesson == Lesson.RECITE
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (bars) ReaderHeader(lesson, active) else PageHeading()
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            SampleLines(hidden = practice && !(active && lesson == Lesson.RECITE))
            ExampleAction(lesson, active, marked)
        }
        if (practice) PracticeControls(lesson == Lesson.RECITE && !active) else PageFooter(bars)
    }
}

@Composable
private fun ExampleAction(
    lesson: Lesson,
    active: Boolean,
    marked: Boolean,
) {
    when (lesson) {
        Lesson.READ -> if (!active) TouchTarget { TouchPoint() }
        Lesson.FIND -> if (active) SearchExample()
        Lesson.BOOKMARK -> BookmarkExample(active)
        Lesson.STUDY -> if (active) ModeExample()
        Lesson.PRACTICE -> WordExample(active, marked)
        Lesson.RECITE -> if (active) ReviewExample()
    }
}

@Composable
private fun ReaderHeader(
    lesson: Lesson,
    active: Boolean,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.quranBars)
            .padding(horizontal = 10.dp)
            .height(54.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The index at the right edge, then the mode, as the reader's top bar has them.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(painterResource(Res.drawable.ic_reader_index), null, Modifier.size(20.dp), tint = colors.tint)
            TouchTarget(lesson == Lesson.STUDY && !active) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.reader_reading), fontSize = 13.sp, color = colors.text)
                    Icon(
                        painterResource(Res.drawable.ic_study_chevron),
                        null,
                        Modifier.size(16.dp).rotate(DOWN),
                        tint = colors.tint,
                    )
                }
            }
        }
        TouchTarget(lesson == Lesson.FIND && !active) {
            Icon(painterResource(Res.drawable.ic_search), null, tint = colors.tint)
        }
        Icon(painterResource(Res.drawable.ic_settings), null, Modifier.size(20.dp), tint = colors.tint)
    }
}

@Composable
private fun SearchExample() {
    val colors = AyWaBayanThemeTokens.colors
    ExamplePanel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(Res.drawable.ic_search), null, tint = colors.tint)
            Text(EXAMPLE_PAGE.toArabicIndicDigits(), color = colors.text)
        }
        Text(stringResource(Res.string.reader_page_number, EXAMPLE_PAGE.toArabicIndicDigits()), color = colors.tint)
    }
}

@Composable
private fun BookmarkExample(active: Boolean) {
    val colors = AyWaBayanThemeTokens.colors
    if (active) {
        ExamplePanel {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(colors.bookmarkRed, colors.bookmarkBlue, colors.bookmarkGreen, colors.bookmarkOrange).forEach {
                    Icon(painterResource(Res.drawable.ic_bookmark), null, tint = it.icon)
                }
            }
            Text(stringResource(Res.string.bookmark_other), color = colors.text)
        }
    } else {
        TouchTarget {
            Text(
                1.toArabicIndicDigits(),
                Modifier.border(1.dp, colors.tint, CircleShape).size(26.dp),
                textAlign = TextAlign.Center,
                color = colors.tint,
            )
        }
    }
}

@Composable
private fun ModeExample() {
    val colors = AyWaBayanThemeTokens.colors
    ExamplePanel {
        ReaderMode.entries.forEach { mode ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    painterResource(mode.icon),
                    null,
                    if (mode.directional) Modifier.mirroredInRtl() else Modifier,
                    tint = colors.tint,
                )
                Text(stringResource(mode.label), fontSize = 15.sp, color = colors.text)
            }
        }
    }
}

@Composable
private fun ExamplePanel(content: @Composable () -> Unit) {
    val colors = AyWaBayanThemeTokens.colors
    Surface(shape = RoundedCornerShape(12.dp), shadowElevation = 5.dp, color = colors.secondaryGroupedBackground) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) { content() }
    }
}

@Composable
private fun WordExample(
    active: Boolean,
    marked: Boolean,
) {
    val colors = AyWaBayanThemeTokens.colors
    TouchTarget(!active && !marked) {
        val background = if (marked) colors.bookmarkOrange.selection else colors.secondaryGroupedBackground
        Box(
            Modifier.background(background, RoundedCornerShape(8.dp)).size(66.dp, 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (active) {
                Text(stringResource(Res.string.tour_example_word), color = colors.tint, fontWeight = FontWeight.Bold)
            } else {
                Spacer(Modifier.size(50.dp, 2.dp).background(colors.groupedAccessory))
            }
        }
    }
}

@Composable
private fun ReviewExample() {
    val colors = AyWaBayanThemeTokens.colors
    ExamplePanel {
        Text(stringResource(Res.string.tour_review), color = colors.text)
        Spacer(Modifier.size(100.dp, 2.dp).background(colors.redText))
    }
}

@Composable
private fun PracticeControls(focus: Boolean) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier.fillMaxWidth().background(colors.quranBars).height(54.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(Res.drawable.ic_add), null, tint = colors.tint)
        Icon(painterResource(Res.drawable.ic_remove), null, tint = colors.tint)
        TouchTarget(focus) { Icon(painterResource(Res.drawable.ic_recite), null, tint = colors.tint) }
        Icon(painterResource(Res.drawable.ic_study_play), null, tint = colors.tint)
        Icon(painterResource(Res.drawable.ic_more_horiz), null, tint = colors.tint)
    }
}

private const val DOWN = 90f
private const val EXAMPLE_PAGE = 50
private const val PEEK_MILLIS = 2000L
