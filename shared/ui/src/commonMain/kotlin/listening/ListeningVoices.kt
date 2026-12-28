package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_star_outline
import com.haithamassoli.aywabayan.ui.resources.listening_star
import com.haithamassoli.aywabayan.ui.resources.listening_unstar
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// «القارئ»: the reciters, the selected recitations and what is starred of both, under one search.

/**
 * The search and the tabs stay over the list, which has the whole height of the sheet whatever a tab holds: a sheet
 * that fitted a tab of two rows would take the other tabs away from under the finger.
 */
@Composable
internal fun Voices(
    state: ListeningState,
    controller: ListeningController,
    title: @Composable () -> Unit,
    dismiss: () -> Unit,
) {
    val choices = rememberVoiceChoices(state)
    val rows = VoiceRows(state, controller, dismiss)
    // Each tab keeps its place while another is looked at.
    val reciters = rememberLazyListState()
    val excerpts = rememberLazyListState(initialFirstVisibleItemIndex = heardGroup(state.excerpt?.excerpt))
    val favorites = rememberLazyListState()
    FirstMatchInSight(choices.field, reciters, excerpts, favorites)
    SearchedList(
        head = {
            title()
            VoiceSearch(choices)
        },
        gap = 12.dp,
        // The name of a reciter, how many recitations there are and the arrow.
        listWidth = 300.dp,
    ) {
        key(choices.kind) {
            val list =
                when (choices.kind) {
                    VoiceKind.RECITERS -> reciters
                    VoiceKind.EXCERPTS -> excerpts
                    VoiceKind.FAVORITES -> favorites
                }
            LazyColumn(
                Modifier.fillMaxHeight().selectableGroup(),
                list,
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                when {
                    choices.kind == VoiceKind.FAVORITES -> favorites(choices, rows)
                    choices.matches.count(choices.kind) == 0 -> noVoice(choices)
                    choices.kind == VoiceKind.RECITERS -> reciters(choices.matches.reciters, rows)
                    else -> excerptGroups(choices, rows)
                }
            }
        }
    }
}

/** Every letter typed changes the matches of each tab, and the best ones are at the top. */
@Composable
private fun FirstMatchInSight(
    field: TextFieldState,
    vararg lists: LazyListState,
) {
    LaunchedEffect(field, *lists) {
        // Requested rather than awaited: a scroll by the reader would cancel a suspended one, and end the collection.
        snapshotFlow { field.text.toString() }.drop(1).collect {
            for (list in lists) list.requestScrollToItem(0)
        }
    }
}

/** What ends a row: that it is the one heard, which its colour says too, and its star. */
@Composable
internal fun VoiceTrailing(
    name: String,
    heard: Boolean,
    playing: Boolean,
    starred: Boolean,
    star: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (heard) HeardMark(playing)
        IconButton(
            onClick = {
                haptics.performHapticFeedback(
                    if (starred) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                )
                star()
            },
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                painterResource(if (starred) Res.drawable.ic_star else Res.drawable.ic_star_outline),
                stringResource(if (starred) Res.string.listening_unstar else Res.string.listening_star, name),
                tint = if (starred) MaterialTheme.colorScheme.tertiary else LocalContentColor.current,
            )
        }
    }
}

/** The bars move while the voice is heard; a pause leaves a tick, for the choice stays. */
@Composable
internal fun HeardMark(playing: Boolean) {
    if (playing) Equalizer(LocalContentColor.current) else Icon(painterResource(Res.drawable.ic_check), null)
}
