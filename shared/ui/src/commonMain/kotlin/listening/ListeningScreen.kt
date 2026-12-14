package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.reader.SystemBarsVisibilityEffect
import com.haithamassoli.aywabayan.ui.reader.reciterLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.action_back
import com.haithamassoli.aywabayan.ui.resources.ic_arrow_back
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_palette
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.listening_background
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        ListeningHeader(state, onBack, open)
                        ListeningAyahs(state, Modifier.weight(1f))
                    }
                    ListeningControls(state, controller, open, Modifier.weight(1f))
                }
            } else {
                // Half of a split screen keeps the height for the ayah. The speed opens the choice of the reciter too.
                Column(Modifier.widthIn(max = 640.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ListeningHeader(state, onBack, open, reciter = !low)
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
    reciter: Boolean = true,
) {
    // Over the ayah, whose shade reaches beyond it.
    Column(Modifier.zIndex(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SceneButton(Res.drawable.ic_arrow_back, Res.string.action_back, close, directional = true)
            Text(
                stringResource(Res.string.recite_surah, state.key.surahInfo.nameArabic),
                Modifier.weight(1f),
                color = Pearl,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            SceneButton(
                Res.drawable.ic_palette,
                Res.string.listening_background,
                { open(ListeningSheet.BACKGROUND) },
            )
        }
        if (reciter) ReciterButton(state.reciter) { open(ListeningSheet.VOICE) }
    }
}

@Composable
private fun ReciterButton(
    reciter: Reciter,
    choose: () -> Unit,
) {
    Button(
        onClick = choose,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        colors = ButtonDefaults.buttonColors(sceneColors().containerColor, Pearl),
    ) {
        Icon(painterResource(Res.drawable.ic_headphones), null, Modifier.size(18.dp), tint = Gold)
        Text(
            stringResource(reciterLabel(reciter.id)),
            Modifier.weight(1f, fill = false).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.titleSmallEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.size(18.dp).rotate(DOWN))
    }
}

@Composable
private fun SceneButton(
    icon: DrawableResource,
    label: StringResource,
    onClick: () -> Unit,
    directional: Boolean = false,
) {
    FilledIconButton(onClick, shapes = IconButtonDefaults.shapes(), colors = sceneColors()) {
        Icon(painterResource(icon), stringResource(label), if (directional) Modifier.mirroredInRtl() else Modifier)
    }
}

private const val DOWN = 90f
