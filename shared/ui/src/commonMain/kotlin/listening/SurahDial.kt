package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The surahs of the voice being heard. The dial may scroll independently of the audio. Padding lets even the first and last station stop at centre. */
@Composable
internal fun SurahDial(
    surahs: List<Int>,
    playing: Int,
    select: (Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val index = surahs.indexOf(playing).coerceAtLeast(0)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = index)
    val scope = rememberCoroutineScope()
    DialDetents(list)
    LaunchedEffect(surahs, index) { list.animateScrollToItem(index) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        val spacing = 90.dp
        // One choice out of them all: a screen reader hears each station as an option, and which one plays.
        LazyRow(
            state = list,
            modifier = Modifier.selectableGroup(),
            flingBehavior = rememberSnapFlingBehavior(list),
            contentPadding = PaddingValues(horizontal = ((maxWidth - spacing) / 2).coerceAtLeast(0.dp)),
        ) {
            items(surahs, key = { it }) { number ->
                val surah = Surahs.all[number - 1]
                val current = playing == surah.number
                Column(
                    modifier =
                        Modifier.width(spacing).selectable(current, role = Role.RadioButton) {
                            if (current) scope.launch { list.animateScrollToItem(index) }
                            if (!current) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            select(surah.number)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Ticks(current)
                    Text(
                        surah.nameArabic,
                        color = if (current) Gold else Pearl,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // Bolder as well as golden: the colour is not the only sign of the surah that plays.
                        style = with(MaterialTheme.typography) { if (current) titleSmallEmphasized else titleSmall },
                    )
                    Text(
                        surah.number.toArabicIndicDigits(),
                        color = if (current) Gold else Pearl.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(26.dp)) {
            drawLine(Gold, Offset(center.x, 0f), Offset(center.x, size.height), 2.dp.toPx(), StrokeCap.Round)
            drawCircle(Gold, 3.dp.toPx(), Offset(center.x, 0f))
        }
    }
}

/** A light tick for each surah the finger turns past, its fling included. The dial following the audio is silent. */
@Composable
internal fun DialDetents(list: LazyListState) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(list, haptics) {
        var byHand = false
        launch { list.interactionSource.interactions.collect { if (it is DragInteraction.Start) byHand = true } }
        launch { snapshotFlow { list.isScrollInProgress }.collect { if (!it) byHand = false } }
        snapshotFlow { list.centred() }.distinctUntilChanged().drop(1).collect {
            if (byHand) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }
}

/** The station nearest the needle. The content padding puts offset 0 at the first one's start. */
private fun LazyListState.centred(): Int {
    val stations = layoutInfo.visibleItemsInfo
    return stations.minByOrNull { abs(it.offset) }?.index ?: firstVisibleItemIndex
}

@Composable
private fun Ticks(selected: Boolean) {
    Canvas(Modifier.fillMaxWidth().height(30.dp)) {
        for (i in -MINOR_TICKS..MINOR_TICKS) {
            val x = center.x + i * size.width / (MINOR_TICKS * 2 + 1)
            val height = if (i == 0) 17.dp else 7.dp
            val color = if (selected && i == 0) Gold else Pearl.copy(alpha = 0.58f)
            drawLine(color, Offset(x, center.y - height.toPx() / 2), Offset(x, center.y + height.toPx() / 2))
        }
    }
}

private const val MINOR_TICKS = 4
