package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.matching
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_download_complete
import com.haithamassoli.aywabayan.ui.resources.listening_download_percent
import com.haithamassoli.aywabayan.ui.resources.listening_goes_on_at
import com.haithamassoli.aywabayan.ui.resources.listening_streaming
import org.jetbrains.compose.resources.stringResource

// The rows of the reciters, and the ordering they share with «التلاوات المحفوظة».

/** Each voice with where it comes from: the device, a download under way, or the network. */
internal fun LazyListScope.reciters(
    found: List<Reciter>,
    rows: VoiceRows,
) {
    itemsIndexed(found, key = { _, reciter -> reciter.id }) { index, reciter ->
        val state = rows.state
        val selected = rows.isHeard(reciter)
        SegmentedListItem(
            selected = selected,
            onClick = { rows.choose(reciter) },
            shapes = ListItemDefaults.segmentedShapes(index, found.size),
            modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
            verticalAlignment = Alignment.CenterVertically,
            trailingContent = {
                VoiceTrailing(reciter.name, selected, state.playing, reciter in state.favorites) { rows.star(reciter) }
            },
            supportingContent = {
                Column {
                    SourceNote(state.download(reciter).source(), selected)
                    if (!reciter.recites(state.ownSurah)) {
                        val surah = Surahs.all[reciter.surahAtOrAfter(state.ownSurah) - 1]
                        Text(
                            stringResource(Res.string.listening_goes_on_at, surah.nameArabic),
                            color = noteColor(selected),
                        )
                    }
                }
            },
            colors = optionColors(),
        ) {
            ReciterTitle(reciter)
        }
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
