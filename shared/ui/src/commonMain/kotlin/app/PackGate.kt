package com.haithamassoli.mathani.ui.app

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.mathani.data.pack.DataPackState
import com.haithamassoli.mathani.ui.designsystem.components.localizedNumber
import com.haithamassoli.mathani.ui.designsystem.theme.MathaniThemeTokens
import com.haithamassoli.mathani.ui.resources.Res
import com.haithamassoli.mathani.ui.resources.pack_failed_title
import com.haithamassoli.mathani.ui.resources.pack_missing_body
import com.haithamassoli.mathani.ui.resources.pack_missing_title
import com.haithamassoli.mathani.ui.resources.pack_preparing
import com.haithamassoli.mathani.ui.resources.pack_progress
import com.haithamassoli.mathani.ui.resources.pack_retry
import org.jetbrains.compose.resources.stringResource

/**
 * Shows [content] once the data pack is [DataPackState.Ready], and a full-screen status on the mushaf
 * background until then: progress while it is checked or copied, an explanation when this build has no pack,
 * and the error with a retry button when installing failed. Every screen reads the pack databases, so none
 * of them can be shown earlier.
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
                .background(MathaniThemeTokens.colors.quranBackground)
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
                    Preparing(progress = null)
                }

                is DataPackState.Installing -> {
                    Preparing(progress = state.progress)
                }

                DataPackState.Missing -> {
                    Problem(stringResource(Res.string.pack_missing_title), stringResource(Res.string.pack_missing_body))
                }

                is DataPackState.Failed -> {
                    Problem(stringResource(Res.string.pack_failed_title), state.message)
                    Button(
                        onClick = onRetry,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MathaniThemeTokens.colors.tint,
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

/** [progress] `null` while the pack is only being checked, which is usually too quick to show a number for. */
@Composable
private fun Preparing(progress: Float?) {
    val tint = MathaniThemeTokens.colors.tint
    val track = MathaniThemeTokens.colors.sliderTrack
    if (progress == null) {
        CircularProgressIndicator(color = tint, trackColor = track)
    } else {
        CircularProgressIndicator(progress = { progress }, color = tint, trackColor = track)
    }
    Text(
        text = stringResource(Res.string.pack_preparing),
        color = MathaniThemeTokens.colors.text,
        fontSize = 18.sp,
        textAlign = TextAlign.Center,
    )
    if (progress != null) {
        Text(
            text = stringResource(Res.string.pack_progress, localizedNumber((progress * 100).toInt())),
            color = MathaniThemeTokens.colors.secondaryText,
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
        color = MathaniThemeTokens.colors.text,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
    Text(text = body, color = MathaniThemeTokens.colors.secondaryText, fontSize = 15.sp, textAlign = TextAlign.Center)
}
