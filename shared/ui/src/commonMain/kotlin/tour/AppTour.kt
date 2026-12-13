package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.ReportFullyDrawnWhen
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.app_name
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.tour_done
import com.haithamassoli.aywabayan.ui.resources.tour_next
import com.haithamassoli.aywabayan.ui.resources.tour_previous
import com.haithamassoli.aywabayan.ui.resources.tour_progress
import com.haithamassoli.aywabayan.ui.resources.tour_skip
import com.haithamassoli.aywabayan.ui.resources.tour_start
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The pack gate owns the first visit. A replay is a regular destination, with Settings underneath it. */
@Composable
internal fun AppTour(
    onClose: () -> Unit,
    replay: Boolean = false,
) {
    if (!replay) ReportFullyDrawnWhen(true)
    val pager = rememberPagerState { Lesson.entries.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val last = page == Lesson.entries.lastIndex

    val motion = MaterialTheme.motionScheme

    fun move(delta: Int) {
        if (!pager.isScrollInProgress) {
            scope.launch {
                pager.animateScrollToPage(page + delta, animationSpec = motion.defaultSpatialSpec())
            }
        }
    }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = page > 0,
        onBackCompleted = { move(-1) },
    )
    Box(
        Modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.quranBackground).safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxSize()) {
            TourHeader(onClose)
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
                LessonContent(Lesson.entries[index])
            }
            Progress(page)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (page > 0) {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = { move(-1) }) {
                        Text(stringResource(Res.string.tour_previous), fontSize = 17.sp)
                    }
                }
                val finish = if (replay) Res.string.tour_done else Res.string.tour_start
                Button(
                    onClick = { if (last) onClose() else move(1) },
                    modifier = Modifier.weight(1f).heightIn(min = ButtonDefaults.MediumContainerHeight),
                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                    contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                ) {
                    Text(stringResource(if (last) finish else Res.string.tour_next), fontSize = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun TourHeader(onClose: () -> Unit) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(Res.drawable.ic_menu_book), null, tint = colors.tint)
        Text(
            stringResource(Res.string.app_name),
            Modifier.padding(start = 8.dp).weight(1f),
            color = colors.text,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
        )
        TextButton(shapes = ButtonDefaults.shapes(), onClick = onClose) {
            Text(stringResource(Res.string.tour_skip), fontSize = 15.sp)
        }
    }
}

@Composable
private fun LessonContent(lesson: Lesson) {
    val colors = AyWaBayanThemeTokens.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        TourExample(lesson)
        Spacer(Modifier.height(28.dp))
        Text(
            stringResource(lesson.title),
            Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
            style = MaterialTheme.typography.headlineSmallEmphasized,
            color = colors.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(lesson.body),
            color = colors.text.copy(alpha = 0.85f),
            fontSize = 18.sp,
            lineHeight = 30.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Progress(page: Int) {
    val colors = AyWaBayanThemeTokens.colors
    val description =
        stringResource(
            Res.string.tour_progress,
            (page + 1).toArabicIndicDigits(),
            Lesson.entries.size.toArabicIndicDigits(),
        )
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
    ) {
        repeat(Lesson.entries.size) { index ->
            val selected = index == page
            val motion = MaterialTheme.motionScheme
            val width by animateDpAsState(if (selected) 24.dp else 7.dp, motion.fastSpatialSpec())
            val color by animateColorAsState(if (selected) colors.tint else colors.separator, motion.fastEffectsSpec())
            Spacer(Modifier.size(width, 7.dp).background(color, CircleShape))
        }
    }
}
