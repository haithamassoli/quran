package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import org.jetbrains.compose.resources.stringResource

/**
 * Scrolls a step that is taller than a small phone, and lets [arrangement] place it when it is not.
 *
 * @param focusable whether the keyboard's focus may enter the step.
 */
@Composable
internal fun StepColumn(
    arrangement: Arrangement.Vertical = Arrangement.spacedBy(18.dp),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    focusable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                // Inside the scroll, which is a focus target itself: the controls ask no further than the nearest one.
                .focusProperties { if (!focusable) canFocus = false }
                .heightIn(min = maxHeight)
                .fillMaxWidth(),
            verticalArrangement = arrangement,
            horizontalAlignment = horizontalAlignment,
            content = content,
        )
    }
}

/** The title of a step and the two lines under it. */
@Composable
internal fun StepWords(step: TourStep) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(step.title),
            Modifier.semantics { heading() },
            style =
                if (step == TourStep.WELCOME) {
                    MaterialTheme.typography.headlineLargeEmphasized
                } else {
                    MaterialTheme.typography.headlineMediumEmphasized
                },
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(step.body),
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.7.em),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** The page-coloured card the feature pictures are drawn on. */
@Composable
internal fun PracticeCard(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .fillMaxWidth()
            // Clipped, so a bar drawn across the top keeps the rounded corners.
            .clip(shape)
            .background(AyWaBayanThemeTokens.colors.quranBackground, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        content = content,
    )
}
