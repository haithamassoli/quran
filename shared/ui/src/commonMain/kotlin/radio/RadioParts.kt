package com.haithamassoli.aywabayan.ui.radio

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.DeepInk
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.SurahPalette
import com.haithamassoli.aywabayan.ui.listening.Equalizer
import com.haithamassoli.aywabayan.ui.listening.SceneButton
import com.haithamassoli.aywabayan.ui.listening.SceneTheme
import com.haithamassoli.aywabayan.ui.listening.sceneInsets
import com.haithamassoli.aywabayan.ui.reader.SystemBarsVisibilityEffect
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.action_back
import com.haithamassoli.aywabayan.ui.resources.ic_arrow_back
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_radio
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.radio_open_player
import com.haithamassoli.aywabayan.ui.resources.radio_play
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Where nothing of one section is shown alone: ink, on which the colours of them all stand side by side. */
internal val RadioInk = SurahPalette(DeepInk, Color(0xFF3A4660), Gold)

/**
 * A screen of «الإذاعة» in the colours of [palette]: dark as the listening mode it belongs to, and like it without the
 * system's bars. What it shows goes on under the lower edge ([sceneFloor]), as a list ends there and not above it.
 */
@Composable
internal fun RadioScene(
    palette: SurahPalette,
    content: @Composable () -> Unit,
) = SceneTheme(palette) {
    SystemBarsVisibilityEffect(visible = false)
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(sceneInsets().only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.TopCenter,
    ) { CompositionLocalProvider(LocalContentColor provides Pearl, content) }
}

/** What the system keeps for itself under a [RadioScene]. */
@Composable
internal fun sceneFloor(): WindowInsets = sceneInsets().only(WindowInsetsSides.Bottom)

@Composable
internal fun RadioHeader(
    title: String,
    back: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SceneButton(Res.drawable.ic_arrow_back, Res.string.action_back, back, directional = true)
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineMediumEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

/** Round, and squarer while it plays. What is being reached turns behind the sign. */
@Composable
internal fun RadioPlayButton(
    state: RadioState,
    palette: SurahPalette,
    size: Dp,
    toggle: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val corner by animateDpAsState(
        size * if (state.playing) SQUARE_CORNER else ROUND_CORNER,
        MaterialTheme.motionScheme.fastSpatialSpec(),
    )
    val label =
        if (state.playing) {
            stringResource(Res.string.listen_pause)
        } else {
            stringResource(Res.string.radio_play, state.program.name)
        }
    FilledIconButton(
        onClick = {
            haptics.toggled(state.playing)
            toggle()
        },
        modifier = Modifier.size(size),
        shapes =
            IconButtonDefaults.shapes(
                RoundedCornerShape(corner.coerceAtLeast(0.dp)),
                RoundedCornerShape(size * PRESSED_CORNER),
            ),
        colors = IconButtonDefaults.filledIconButtonColors(palette.accent, palette.base),
    ) {
        PlaySign(state, palette, size, label)
    }
}

/** The sign of a button of [size] that plays or pauses. */
@Composable
internal fun PlaySign(
    state: RadioState,
    palette: SurahPalette,
    size: Dp,
    label: String?,
) {
    Box(contentAlignment = Alignment.Center) {
        if (state.loading) LoadingIndicator(Modifier.size(size * LOADING_SIZE), palette.base.copy(alpha = LOADING))
        Icon(
            painterResource(if (state.playing) Res.drawable.ic_pause else Res.drawable.ic_study_play),
            label,
            Modifier.size(size * SIGN_SIZE),
        )
    }
}

/**
 * What is heard, under the lists, for as long as there is something to go back to. All of it opens the player but for
 * its button.
 */
@Composable
internal fun RadioMiniPlayer(
    state: RadioState,
    toggle: () -> Unit,
    open: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = state.program.section.palette
    val player = stringResource(Res.string.radio_open_player)
    Surface(
        onClick = open,
        modifier = modifier.fillMaxWidth().semantics { onClick(player, null) },
        shape = MaterialTheme.shapes.extraLarge,
        color = palette.mid,
        contentColor = Pearl,
    ) {
        Row(
            Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeardBadge(state, palette)
            RadioWords(state, Modifier.weight(1f))
            RadioPlayButton(state, palette, MiniButton, toggle)
        }
    }
}

/** The name of what is heard over the line about it. */
@Composable
internal fun RadioWords(
    state: RadioState,
    modifier: Modifier = Modifier,
    large: Boolean = false,
) {
    val type = MaterialTheme.typography
    Column(modifier) {
        Text(
            state.program.name,
            style = if (large) type.headlineSmallEmphasized else type.titleMediumEmphasized,
            maxLines = if (large) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            state.line(),
            Modifier.semantics { if (state.failure != null) liveRegion = LiveRegionMode.Polite },
            color = Pearl.copy(alpha = SECOND_LINE),
            style = type.bodyMedium,
            maxLines = if (state.failure != null || large) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The bars that move with the voice, or the sign of the radio while nothing is heard. */
@Composable
private fun HeardBadge(
    state: RadioState,
    palette: SurahPalette,
) {
    Box(
        Modifier
            .size(MiniButton)
            .background(palette.base, MaterialShapes.Cookie9Sided.toShape())
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (state.heard) {
            Equalizer(palette.accent)
        } else {
            Icon(painterResource(Res.drawable.ic_radio), null, Modifier.size(22.dp), tint = palette.accent)
        }
    }
}

/** A list of «الإذاعة» is no wider than it reads well, in the middle of a tablet. */
internal fun Modifier.radioWidth() = widthIn(max = 680.dp).fillMaxWidth().padding(horizontal = 16.dp)

/**
 * What is heard at the [foot] of what is offered, one above the other. On a phone on its side, where that would leave
 * the list two rows, the [head] and the foot stand on the right of it and the list has all of the height.
 */
@Composable
internal fun RadioFrame(
    head: @Composable () -> Unit,
    foot: (@Composable (Modifier) -> Unit)?,
    offered: @Composable () -> Unit,
) {
    // They keep their place and the keyboard as the phone is turned.
    val latestHead by rememberUpdatedState(head)
    val latestOffered by rememberUpdatedState(offered)
    val movedHead = remember { movableContentOf { latestHead() } }
    val movedOffered = remember { movableContentOf { latestOffered() } }
    val onFloor = Modifier.windowInsetsPadding(sceneFloor()).padding(vertical = 8.dp)
    if (LocalWindowShape.current.sideways) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(SIDE).fillMaxHeight(), Arrangement.SpaceBetween) {
                movedHead()
                foot?.invoke(onFloor)
            }
            // Only here does the keyboard take room: over the player beside it, the search stays in sight.
            Box(Modifier.weight(1f).imePadding()) { movedOffered() }
        }
    } else {
        Column(Modifier.radioWidth().imePadding()) {
            movedHead()
            Box(Modifier.weight(1f)) { movedOffered() }
            foot?.invoke(onFloor)
        }
    }
}

/** Only the reader's own taps are felt. */
internal fun HapticFeedback.toggled(playing: Boolean) =
    performHapticFeedback(if (playing) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)

internal val MiniButton = 52.dp

/** The width beside a list, for each of its own. */
private const val SIDE = 0.8f

// Parts of the button's height, as in the transport of the recitation (ActionGroup).
private const val PRESSED_CORNER = 0.2f
private const val SQUARE_CORNER = 0.3f
private const val ROUND_CORNER = 0.5f
private const val SIGN_SIZE = 0.46f
private const val LOADING_SIZE = 0.74f
private const val LOADING = 0.22f

/** Above 4.5:1 on the lightest of the sections' colours. */
internal const val SECOND_LINE = 0.86f
