package io.github.haithamassoli44.quran.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.haithamassoli44.quran.core.mushaf.Mushaf
import io.github.haithamassoli44.quran.core.toArabicIndicDigits
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.reader_page_slider
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * Ayah's page slider: a 20 dp round track in `sliderTrack` with no progress fill and a 40×20 dp stadium thumb
 * in `tint`, laid out right to left so page 1 is at the right end, like the mushaf itself.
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
    val colors = QuranThemeTokens.colors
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
            thumb = { Box(Modifier.size(40.dp, 20.dp).background(colors.tint, CircleShape)) },
            track = { Box(Modifier.fillMaxWidth().height(20.dp).background(colors.sliderTrack, CircleShape)) },
        )
    }
}

/** A page number in the digits of the UI language: Arabic-Indic in Arabic (as Ayah's `NumberFormat`). */
internal fun formatPageNumber(page: Int): String =
    if (Locale.current.language == "ar") page.toArabicIndicDigits() else page.toString()
