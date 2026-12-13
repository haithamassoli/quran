package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reader_page_slider
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * Material's slider lays out both its active track and its handle right to left, starting at page 1.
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
) {
    val colors = AyWaBayanThemeTokens.colors
    val state = remember { SliderState(page.toFloat(), 0, 1f..Mushaf.PAGE_COUNT.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    // Follow the pager, except while the reader holds the thumb.
    LaunchedEffect(page) { if (!dragging) state.value = page.toFloat() }
    val description = stringResource(Res.string.reader_page_slider)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Slider(
            state = state,
            onValueChange = { value: Float ->
                dragging = true
                state.value = value
                onPreview(value.roundToInt())
            },
            onValueChangeFinished = {
                if (dragging) onPageSelected(state.value.roundToInt())
                dragging = false
                onPreview(null)
            },
            modifier = modifier.fillMaxWidth().semantics { contentDescription = description },
            colors = SliderDefaults.colors(inactiveTrackColor = colors.sliderTrack),
        )
    }
}
