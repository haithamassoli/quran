package io.github.haithamassoli44.quran.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.data.pack.DataPackState
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.reader_pack_failed
import io.github.haithamassoli44.quran.ui.resources.reader_pack_missing
import io.github.haithamassoli44.quran.ui.resources.reader_preparing
import io.github.haithamassoli44.quran.ui.resources.reader_retry
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the reader shows instead of pages while the data pack is not [DataPackState.Ready]: a progress bar while
 * the databases are copied on first start, a message when the pack is missing or broken. Nothing is shown while
 * the pack is checked, which takes a moment and would only flash.
 */
@Composable
internal fun PackStatusView(
    state: DataPackState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        DataPackState.Checking, DataPackState.Ready -> {
            Unit
        }

        is DataPackState.Installing -> {
            StatusColumn(Res.string.reader_preparing, modifier) { InstallProgress(state) }
        }

        DataPackState.Missing -> {
            StatusColumn(Res.string.reader_pack_missing, modifier)
        }

        is DataPackState.Failed -> {
            StatusColumn(Res.string.reader_pack_failed, modifier) {
                TextButton(onClick = onRetry) {
                    Text(stringResource(Res.string.reader_retry), color = QuranThemeTokens.colors.tint)
                }
            }
        }
    }
}

@Composable
private fun InstallProgress(state: DataPackState.Installing) {
    val colors = QuranThemeTokens.colors
    LinearProgressIndicator(
        progress = { state.progress },
        modifier = Modifier.width(200.dp),
        color = colors.tint,
        trackColor = colors.sliderTrack,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
private fun StatusColumn(
    message: StringResource,
    modifier: Modifier,
    extra: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(message),
            color = QuranThemeTokens.colors.text,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
        )
        extra()
    }
}
