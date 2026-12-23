package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.InitialTile
import com.haithamassoli.aywabayan.ui.designsystem.components.ListSearchField
import com.haithamassoli.aywabayan.ui.designsystem.components.matching
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_download_complete
import com.haithamassoli.aywabayan.ui.resources.listening_download_percent
import com.haithamassoli.aywabayan.ui.resources.listening_reciter
import com.haithamassoli.aywabayan.ui.resources.listening_reciter_none
import com.haithamassoli.aywabayan.ui.resources.listening_reciter_search
import com.haithamassoli.aywabayan.ui.resources.listening_reciter_search_hint
import com.haithamassoli.aywabayan.ui.resources.listening_streaming
import org.jetbrains.compose.resources.stringResource

// The reciter list of «القارئ والسرعة», and the searching and ordering it shares with «التلاوات المحفوظة».

/** Each voice with where it comes from: the device, a download under way, or the network. */
@Composable
internal fun Reciters(
    state: ListeningState,
    choose: (Reciter) -> Unit,
) {
    val field = rememberTextFieldState()
    val query = field.text.toString()
    val opened = remember { state.reciter }
    val reciters = remember(query) { reciterOrder(searchReciters(query), opened) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(Res.string.listening_reciter),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmallEmphasized.asHeading(),
        )
        ReciterSearch(field, none = reciters.isEmpty())
        Column(
            Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            reciters.forEachIndexed { index, reciter ->
                val selected = reciter == state.reciter
                val name = reciter.name
                val source = (state.downloads[reciter] ?: DownloadState()).source()
                SegmentedListItem(
                    selected = selected,
                    onClick = { choose(reciter) },
                    shapes = ListItemDefaults.segmentedShapes(index, reciters.size),
                    leadingContent = { InitialTile(reciterInitial(name), selected) },
                    trailingContent = { RadioButton(selected, onClick = null) },
                    supportingContent = { SourceNote(source, selected) },
                    colors = optionColors(),
                ) {
                    Text(name, style = MaterialTheme.typography.titleMediumEmphasized)
                }
            }
        }
    }
}

/** The search over a list of reciters, and a line in the list's place when [none] matches. */
@Composable
internal fun ReciterSearch(
    field: TextFieldState,
    none: Boolean,
) {
    ListSearchField(
        field,
        stringResource(Res.string.listening_reciter_search),
        stringResource(Res.string.listening_reciter_search_hint),
    )
    if (none) {
        Text(
            stringResource(Res.string.listening_reciter_none),
            Modifier.fillMaxWidth().padding(vertical = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
            color = AyWaBayanThemeTokens.colors.secondaryText,
        )
    }
}

/** Where a reciter's voice comes from: the device, a download under way, or the network. */
@Composable
private fun SourceNote(
    source: VoiceSource,
    selected: Boolean,
) {
    Text(
        when (source) {
            VoiceSource.Offline -> {
                stringResource(Res.string.listening_download_complete)
            }

            is VoiceSource.Downloading -> {
                stringResource(Res.string.listening_download_percent, source.percent.toArabicIndicDigits())
            }

            VoiceSource.Streaming -> {
                stringResource(Res.string.listening_streaming)
            }
        },
        color = if (source == VoiceSource.Offline) noteAccent(selected) else noteColor(selected),
    )
}

/**
 * The downloads in the order a reader looks for them: those already on the device or under way, then the voice
 * chosen, then the rest of the catalog.
 */
internal fun downloadOrder(
    reciters: List<Reciter>,
    chosen: Reciter,
    downloads: Map<Reciter, DownloadState>,
): List<Reciter> =
    reciters.sortedBy {
        val status = downloads[it] ?: DownloadState()
        when {
            status.active || status.count > 0 -> 0
            it == chosen -> 1
            else -> 2
        }
    }

/** The reciters whose name holds every word typed, in catalog order. */
internal fun searchReciters(query: String): List<Reciter> = Reciters.all.matching(query) { it.name }

/**
 * The voice chosen when the list opened leads it, so a reader who picked one far down the catalog sees it first. It
 * stays there while the list is open: a row that jumped to the top under the reader's finger would be lost.
 */
internal fun reciterOrder(
    reciters: List<Reciter>,
    opened: Reciter,
): List<Reciter> = reciters.sortedBy { it != opened }
