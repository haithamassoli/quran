package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.reader.SystemBarsVisibilityEffect
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.action_back
import com.haithamassoli.aywabayan.ui.resources.ic_arrow_back
import com.haithamassoli.aywabayan.ui.resources.ic_reader_index
import com.haithamassoli.aywabayan.ui.resources.listening_juz
import com.haithamassoli.aywabayan.ui.resources.listening_surahs
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.minutes

/** Leaving the mode leaves the recitation alone: the reader takes over its controls, where ✕ ends it. */
@Composable
internal fun ListeningScreen(onBack: () -> Unit) {
    val controller = koinInject<ListeningController>()
    val state by controller.state.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf<ListeningSheet?>(null) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (lifecycle == Lifecycle.State.RESUMED) {
        SystemBarsVisibilityEffect(visible = false)
        LaunchedEffect(controller) {
            while (true) {
                controller.refreshSky()
                delay(1.minutes)
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        ListeningBackdrop(state.background, state.sky, Modifier.matchParentSize())
        BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val open: (ListeningSheet) -> Unit = { sheet = it }
            val low = maxHeight < 480.dp
            if (!state.ready) {
                LoadingIndicator(color = Pearl)
            } else if (low && maxWidth > 560.dp) {
                // A phone on its side: the ayah beside the controls, which scroll when the screen is shorter still.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        ListeningHeader(state, onBack, open)
                        ListeningAyahs(state, Modifier.weight(1f))
                    }
                    ListeningControls(
                        state,
                        controller,
                        open,
                        Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        dial = false,
                    )
                }
            } else {
                // Half of a split screen keeps the height for the ayah: the dial gives way, the surah list stays.
                Column(
                    Modifier.widthIn(max = 640.dp).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ListeningHeader(state, onBack, open)
                    ListeningAyahs(state, Modifier.weight(1f))
                    ListeningControls(state, controller, open, dial = !low)
                }
            }
        }
    }
    sheet?.let { ListeningOptions(it, state, controller) { sheet = null } }
}

@Composable
private fun ListeningHeader(
    state: ListeningState,
    close: () -> Unit,
    open: (ListeningSheet) -> Unit,
) {
    val info = state.key.surahInfo
    // Over the ayah, whose shade reaches beyond it.
    Row(
        Modifier.zIndex(1f).fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SceneButton(Res.drawable.ic_arrow_back, Res.string.action_back, close, directional = true)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(Res.string.recite_surah, info.nameArabic),
                Modifier.semantics { heading() },
                color = Pearl,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val juz = juzOf(state.key, rememberJuzs())
            val details =
                listOfNotNull(
                    juz?.let { stringResource(Res.string.listening_juz, it.toArabicIndicDigits()) },
                    stringResource(info.revelationLabel),
                    ayahCount(info.ayahCount),
                )
            Text(
                details.joinToString(" · "),
                color = Pearl.copy(alpha = SUBTITLE),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SceneButton(Res.drawable.ic_reader_index, Res.string.listening_surahs, { open(ListeningSheet.SURAHS) })
    }
}

/** Empty without a pack: the subtitle then leaves the juz out. */
@Composable
private fun rememberJuzs(): List<JuzEntry> {
    val mushaf = koinInject<MushafRepository>()
    val logger = koinInject<Logger>()
    val juzs by produceState(emptyList<JuzEntry>(), mushaf) {
        value = logger.loadOrNull("the juz table for listening") { mushaf.juzs() }.orEmpty()
    }
    return juzs
}

@Composable
private fun SceneButton(
    icon: DrawableResource,
    label: StringResource,
    onClick: () -> Unit,
    directional: Boolean = false,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(SceneButtonSize),
        shapes = IconButtonDefaults.shapes(),
        colors = sceneColors(),
    ) {
        Icon(painterResource(icon), stringResource(label), if (directional) Modifier.mirroredInRtl() else Modifier)
    }
}

private val SceneButtonSize = 48.dp

/** Still above 4.5:1 on the lightest zenith of the skies behind the header. */
private const val SUBTITLE = 0.88f
