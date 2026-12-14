package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.reader.SystemBarsVisibilityEffect
import com.haithamassoli.aywabayan.ui.reader.reciterLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_palette
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.listening_background
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.minutes

/** Leaving the mode closes the media session. Locking or backgrounding the phone leaves the session alone. */
@Composable
internal fun ListeningScreen(onBack: () -> Unit) {
    val controller = koinInject<ListeningController>()
    val state by controller.state.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf<ListeningSheet?>(null) }
    val close = {
        controller.close()
        onBack()
    }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = sheet == null,
        onBackCompleted = close,
    )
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
            if (!state.ready) {
                LoadingIndicator(color = Pearl)
            } else if (maxHeight < 480.dp && maxWidth > 560.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        ListeningHeader(state, close, open)
                        ListeningAyahs(state, Modifier.weight(1f))
                    }
                    ListeningControls(state, controller, open, Modifier.weight(1f))
                }
            } else {
                Column(Modifier.widthIn(max = 640.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ListeningHeader(state, close, open)
                    ListeningAyahs(state, Modifier.weight(1f))
                    ListeningControls(state, controller, open)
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
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(close, Pearl)
            Text(
                stringResource(Res.string.recite_surah, state.key.surahInfo.nameArabic),
                color = Pearl,
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
            IconButton(onClick = { open(ListeningSheet.BACKGROUND) }) {
                Icon(
                    painterResource(Res.drawable.ic_palette),
                    stringResource(Res.string.listening_background),
                    tint = Pearl,
                )
            }
        }
        Row(
            Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(CircleShape)
                .background(Pearl.copy(alpha = 0.07f))
                .border(1.dp, Pearl.copy(alpha = 0.2f), CircleShape)
                .clickable(role = Role.Button) { open(ListeningSheet.RECITER) }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(Res.drawable.ic_headphones), null, Modifier.size(18.dp), tint = Gold)
            Text(
                stringResource(reciterLabel(state.reciter.id)),
                modifier = Modifier.weight(1f, fill = false),
                color = Pearl,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.size(18.dp).rotate(DOWN), tint = Pearl)
        }
    }
}

private const val DOWN = 90f
