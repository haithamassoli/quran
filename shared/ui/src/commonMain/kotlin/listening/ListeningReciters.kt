package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.listening.Excerpt
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.matching
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_download_complete
import com.haithamassoli.aywabayan.ui.resources.listening_download_percent
import com.haithamassoli.aywabayan.ui.resources.listening_excerpts
import com.haithamassoli.aywabayan.ui.resources.listening_excerpts_all
import com.haithamassoli.aywabayan.ui.resources.listening_excerpts_source
import com.haithamassoli.aywabayan.ui.resources.listening_goes_on_at
import com.haithamassoli.aywabayan.ui.resources.listening_reciters
import com.haithamassoli.aywabayan.ui.resources.listening_streaming
import org.jetbrains.compose.resources.stringResource

// The list of «القارئ والسرعة», and the ordering it shares with «التلاوات المحفوظة».

/**
 * The reciters and the selected recitations under one search. With nothing typed the voice chosen leads, a few
 * excerpts follow for a reader who does not know they are there, and then the other voices. Lazy, for the catalog
 * holds more than a hundred and a sheet shows a few.
 */
internal fun LazyListScope.voices(
    choices: VoiceChoices,
    state: ListeningState,
    choose: (Reciter) -> Unit,
    play: (Excerpt) -> Unit,
) {
    val all = choices.kind.value == VoiceKind.ALL
    if (choices.reciters.isEmpty() && choices.excerpts.isEmpty()) noVoice(choices)
    if (all && choices.browsing) {
        reciters(choices.reciters.take(1), state, choose)
        item(key = "excerpts") { GroupTitle(stringResource(Res.string.listening_excerpts), choices.excerpts.size) }
        excerpts(choices.offered, state, play)
        item(key = "more") {
            FilledTonalButton(
                onClick = { choices.kind.value = VoiceKind.EXCERPTS },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            ) {
                Text(stringResource(Res.string.listening_excerpts_all))
            }
        }
        item(key = "reciters") { GroupTitle(stringResource(Res.string.listening_reciters), choices.reciters.size) }
        reciters(choices.reciters.drop(1), state, choose)
        return
    }
    if (choices.reciters.isNotEmpty()) {
        if (all) {
            item(key = "reciters") { GroupTitle(stringResource(Res.string.listening_reciters), choices.reciters.size) }
        }
        reciters(choices.reciters, state, choose)
    }
    if (choices.excerpts.isNotEmpty()) {
        if (all) {
            item(key = "excerpts") { GroupTitle(stringResource(Res.string.listening_excerpts), choices.excerpts.size) }
        }
        excerpts(choices.excerpts, state, play)
        item(key = "source") { ExcerptSource() }
    }
}

/** «القرّاء ١٧٨». */
@Composable
private fun GroupTitle(
    title: String,
    count: Int,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp).semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmallEmphasized.asHeading())
        Text(
            count.toArabicIndicDigits(),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** The site whose recordings they are, which it asks to be named. */
@Composable
private fun ExcerptSource() {
    val browser = LocalUriHandler.current
    TextButton(onClick = { browser.openUri("https://www.tvquran.com") }, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.listening_excerpts_source))
    }
}

/** Each voice with where it comes from: the device, a download under way, or the network. */
private fun LazyListScope.reciters(
    found: List<Reciter>,
    state: ListeningState,
    choose: (Reciter) -> Unit,
) {
    itemsIndexed(found, key = { _, reciter -> reciter.id }) { index, reciter ->
        val selected = state.excerpt == null && reciter == state.reciter
        SegmentedListItem(
            selected = selected,
            onClick = { choose(reciter) },
            shapes = ListItemDefaults.segmentedShapes(index, found.size),
            modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
            trailingContent = { RadioButton(selected, onClick = null) },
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
