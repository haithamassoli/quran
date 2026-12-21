package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.VerticalSlider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.traceSection
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.reader_page_slider
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * Material's slider lays out both its active track and its handle right to left, starting at page 1. A [vertical]
 * one, in a side rail, runs from page 1 at the top to page 604 at the bottom, the way the pages of a book are read
 * down a list.
 *
 * Dragging only previews ([onPreview] with the page under the thumb, then `null`); the page is opened when the
 * finger lifts ([onPageSelected]), so the pager does not decode every page the thumb passes over.
 */
@Composable
internal fun PageSlider(
    page: Int,
    onPreview: (Int?) -> Unit,
    onPageSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
) {
    val colors = AyWaBayanThemeTokens.colors
    val state = remember { SliderState(page.toFloat(), 0, 1f..Mushaf.PAGE_COUNT.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    // Follow the pager, except while the reader holds the thumb.
    LaunchedEffect(page) { if (!dragging) state.value = page.toFloat() }
    val description = stringResource(Res.string.reader_page_slider)
    // «الصفحة ٢٩٣» instead of a percentage: a screen reader names the page the thumb is on.
    // Read through derivedStateOf: the slider recomposes when the page changes, not on every frame of a drag.
    val shownPage by remember { derivedStateOf { state.value.roundToInt() } }
    val shown = stringResource(Res.string.reader_page_number, shownPage.toArabicIndicDigits())
    val onValueChange = { value: Float ->
        dragging = true
        state.value = value
        onPreview(value.roundToInt())
    }
    val onValueChangeFinished = {
        // The start of a jump for SliderBenchmark: from here to the target page's stackLines is lift-to-drawn.
        if (dragging) traceSection("pageSliderLift") { onPageSelected(state.value.roundToInt()) }
        dragging = false
        onPreview(null)
    }
    val described =
        Modifier.semantics {
            contentDescription = description
            stateDescription = shown
        }
    val sliderColors = SliderDefaults.colors(inactiveTrackColor = colors.sliderTrack)
    if (vertical) {
        // Left to right, so that nothing of the vertical track or its handle follows the mirrored RTL layout.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            VerticalSlider(
                state = state,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                topToBottom = true,
                modifier = modifier.fillMaxHeight().then(described),
                colors = sliderColors,
                thumb = { PageThumb() },
            )
        }
    } else {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Slider(
                state = state,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                modifier = modifier.fillMaxWidth().then(described),
                colors = sliderColors,
                thumb = { PageThumb() },
            )
        }
    }
}

/**
 * A round handle, ringed in the colour of the bar it stands on. Material's handle is a thin bar across the track,
 * which over the vertical slider of a rail read as a line under the page number rather than as something to drag.
 */
@Composable
private fun PageThumb() {
    Box(
        Modifier
            .size(ThumbSize)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .border(ThumbRing, AyWaBayanThemeTokens.colors.quranBars, CircleShape),
    )
}

private val ThumbSize = 24.dp
private val ThumbRing = 3.dp
