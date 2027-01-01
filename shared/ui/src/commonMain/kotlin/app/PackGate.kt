package com.haithamassoli.aywabayan.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.ui.designsystem.ReportFullyDrawnWhen
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.secondaryInk
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.pack_failed_title
import com.haithamassoli.aywabayan.ui.resources.pack_missing_body
import com.haithamassoli.aywabayan.ui.resources.pack_missing_title
import com.haithamassoli.aywabayan.ui.resources.pack_preparing
import com.haithamassoli.aywabayan.ui.resources.pack_progress
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

/**
 * Shows [content] once the data pack is [DataPackState.Ready], and a full-screen status on the mushaf
 * background until then: progress while it is checked or copied, an explanation when this build has no pack,
 * and the error with a retry button when installing failed. Every screen reads the database of the pages, so none
 * of them can be shown earlier. What only the studies and the tafsirs read may come later
 * ([com.haithamassoli.aywabayan.ui.study.StudyLoading]).
 */
@Composable
internal fun PackGate(
    state: DataPackState,
    onRetry: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (state == DataPackState.Ready) {
        content()
        return
    }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(AyWaBayanThemeTokens.colors.quranBackground)
                .safeDrawingPadding()
                .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 480.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state) {
                DataPackState.Checking -> {
                    // Mostly over before the first frame is on screen, and then nothing should come and go.
                    val slow by produceState(false) {
                        delay(CHECK_SHOWN_AFTER)
                        value = true
                    }
                    if (slow) Preparing(progress = null)
                }

                is DataPackState.Installing -> {
                    Preparing(progress = state.progress)
                }

                // The two states that do not change by themselves end the startup, as the first page does.
                DataPackState.Missing -> {
                    ReportFullyDrawnWhen(true)
                    Problem(stringResource(Res.string.pack_missing_title), stringResource(Res.string.pack_missing_body))
                }

                is DataPackState.Failed -> {
                    ReportFullyDrawnWhen(true)
                    Problem(stringResource(Res.string.pack_failed_title), state.message)
                    Button(
                        shapes = ButtonDefaults.shapes(),
                        onClick = onRetry,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = AyWaBayanThemeTokens.colors.tint,
                                contentColor = MaterialTheme.colorScheme.background,
                            ),
                    ) {
                        Text(stringResource(Res.string.pack_retry))
                    }
                }

                DataPackState.Ready -> {}
            }
        }
    }
}

private val CHECK_SHOWN_AFTER = 300.milliseconds

/** [progress] `null` while the pack is only being checked, which is usually too quick to show a number for. */
@Composable
private fun Preparing(progress: Float?) {
    val tint = AyWaBayanThemeTokens.colors.tint
    val track = AyWaBayanThemeTokens.colors.sliderTrack
    if (progress == null) {
        ContainedLoadingIndicator()
    } else {
        CircularWavyProgressIndicator(progress = { progress }, color = tint, trackColor = track)
    }
    Text(
        text = stringResource(Res.string.pack_preparing),
        color = AyWaBayanThemeTokens.colors.text,
        fontSize = 18.sp,
        textAlign = TextAlign.Center,
    )
    if (progress != null) {
        Text(
            text = stringResource(Res.string.pack_progress, (progress * 100).toInt().toArabicIndicDigits()),
            color = secondaryInk(),
            fontSize = 14.sp,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun Problem(
    title: String,
    body: String,
) {
    Text(
        text = title,
        color = AyWaBayanThemeTokens.colors.text,
        style = MaterialTheme.typography.titleLargeEmphasized,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
    Text(
        text = body,
        color = secondaryInk(),
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
}
