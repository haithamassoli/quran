package com.haithamassoli.aywabayan.ui.study.share

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.links.LinkMode
import com.haithamassoli.aywabayan.data.settings.ShareFormat
import com.haithamassoli.aywabayan.data.settings.SharePreferences
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.rememberCopier
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.share_link_copied
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The share page of the sheet of [ayah], in the sheet's [owner] so that going back to the ayah's actions and in again
 * keeps the chosen range. [mode] is the one the reader is in. Shares the text through [shareText], and the image, made from what the preview recorded,
 * through the platform's share UI or into the photos.
 */
@Composable
internal fun ColumnScope.AyahSharePage(
    ayah: AyahKey,
    owner: ViewModelStoreOwner,
    mode: LinkMode?,
    shareText: (String) -> Unit,
    onBack: () -> Unit,
) {
    val viewModel =
        koinViewModel<AyahShareViewModel>(viewModelStoreOwner = owner, key = "share:$ayah") { parametersOf(ayah, mode) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val images = rememberImageSharer()
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val logger = koinInject<Logger>()
    var busy by remember { mutableStateOf(false) }
    var saveState by remember { mutableStateOf<SaveState>(SaveState.Idle) }
    val currentShareText by rememberUpdatedState(shareText)
    // «حُفظت» and a failure are about the picture that was saved: a new picture starts over. A save still running
    // keeps its state, so that «حفظ» cannot start a second one meanwhile.
    LaunchedEffect(state.range, state.preferences) { if (saveState is SaveState.Done) saveState = SaveState.Idle }
    // «حُفظت» for a moment, without holding the buttons back meanwhile.
    LaunchedEffect(saveState) {
        if (saveState == SaveState.Done(SaveResult.SAVED)) {
            delay(SAVED_SHOWN_MS)
            saveState = SaveState.Idle
        }
    }
    val copy = rememberCopier()
    val linkCopied = stringResource(Res.string.share_link_copied)
    val actions =
        remember(viewModel, images, layer, copy, linkCopied) {
            object : AyahShareActions {
                override fun setFirst(ayah: Int) = viewModel.setFirst(ayah)

                override fun setLast(ayah: Int) = viewModel.setLast(ayah)

                override fun update(transform: (SharePreferences) -> SharePreferences) = viewModel.update(transform)

                override fun openSameMode(same: Boolean) = viewModel.openSameMode(same)

                override fun copyLink() = copy(viewModel.state.value.url, linkCopied)

                override fun share() {
                    val current = viewModel.state.value
                    if (current.preferences.format == ShareFormat.TEXT) {
                        current.message?.let(currentShareText)
                        return
                    }
                    scope.launch {
                        withImage(
                            "share",
                        ) { png -> images.share(png, current.fileName(), current.caption) }
                    }
                }

                override fun save() {
                    val current = viewModel.state.value
                    saveState = SaveState.Saving
                    scope.launch {
                        val result = withImage("save") { png -> images.save(png, current.fileName()) }
                        saveState = SaveState.Done(result ?: SaveResult.FAILED)
                    }
                }

                /**
                 * Makes the PNG from the picture the preview drew last, at full size, and hands it to [use]. A failure
                 * anywhere, the platform's share or save included, is logged and gives `null` rather than reaching
                 * the scope, which has no handler and would end the app.
                 */
                private suspend fun <T> withImage(
                    what: String,
                    use: suspend (ByteArray) -> T,
                ): T? {
                    busy = true
                    try {
                        return attemptOrNull({
                            val bitmap = layer.toImageBitmap()
                            use(withContext(Dispatchers.Default) { bitmap.encodeToPng() })
                        }) { e -> logger.e(e) { "Could not $what the share image" } }
                    } finally {
                        busy = false
                    }
                }
            }
        }
    AyahShareContent(state, layer, saveState, busy, actions, onBack)
}

/** «aywabayan-7-53-55»: where the receiving app shows a file name, it says which ayahs it holds. */
private fun AyahShareUiState.fileName(): String =
    buildString {
        append("aywabayan-").append(surah.number).append('-').append(range.first)
        if (range.last != range.first) append('-').append(range.last)
    }

private const val SAVED_SHOWN_MS = 2_000L
