package com.haithamassoli.aywabayan.ui.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.secondaryInk
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.study_texts_failed_body
import com.haithamassoli.aywabayan.ui.resources.study_texts_failed_title
import com.haithamassoli.aywabayan.ui.resources.study_texts_preparing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * In place of texts of the studies and the tafsirs that are still read: mostly a spinner. On Android their database may
 * still be on its way out of the app's file ([DataPack.study]), which is said, and so is a copy that failed, with the
 * way to try again. The texts wait for the copy, so whoever shows this has nothing to ask for again afterwards.
 */
@Composable
internal fun StudyLoading(modifier: Modifier = Modifier) {
    val pack = koinInject<DataPack>()
    val state by pack.study.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val colors = AyWaBayanThemeTokens.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (state) {
            DataPackState.Ready, DataPackState.Checking -> {
                LoadingIndicator(color = colors.tint)
            }

            is DataPackState.Installing -> {
                LoadingIndicator(color = colors.tint)
                Line(stringResource(Res.string.study_texts_preparing))
            }

            DataPackState.Missing, is DataPackState.Failed -> {
                Line(stringResource(Res.string.study_texts_failed_title))
                Text(
                    text = stringResource(Res.string.study_texts_failed_body),
                    color = secondaryInk(),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 480.dp).padding(horizontal = 24.dp),
                )
                Button(
                    onClick = { scope.launch { pack.ensureInstalled() } },
                    shapes = ButtonDefaults.shapes(),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colors.tint,
                            contentColor = MaterialTheme.colorScheme.background,
                        ),
                ) {
                    Text(stringResource(Res.string.pack_retry))
                }
            }
        }
    }
}

@Composable
private fun Line(text: String) {
    Text(
        text = text,
        color = AyWaBayanThemeTokens.colors.text,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}
