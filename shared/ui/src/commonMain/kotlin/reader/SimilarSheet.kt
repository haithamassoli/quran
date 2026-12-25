package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.search.SimilarCard
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetTitle
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.similar_count
import com.haithamassoli.aywabayan.ui.resources.similar_empty
import com.haithamassoli.aywabayan.ui.resources.similar_hint
import com.haithamassoli.aywabayan.ui.resources.similar_hint_hold
import com.haithamassoli.aywabayan.ui.resources.similar_none_saved
import com.haithamassoli.aywabayan.ui.resources.similar_page
import com.haithamassoli.aywabayan.ui.resources.similar_saved
import com.haithamassoli.aywabayan.ui.resources.similar_title
import com.haithamassoli.aywabayan.ui.resources.study_back
import com.haithamassoli.aywabayan.ui.resources.study_forward
import com.haithamassoli.aywabayan.ui.similar.rememberSimilarTable
import com.haithamassoli.aywabayan.ui.study.StudyTabRow
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * What «المتشابهات» opens on: the ayahs of [page], or what the table has on [start], what it says of [word] first.
 *
 * @param card one of its cards to show before the others: the one a slip in a recitation is about.
 * @param with the ayah to set beside [start] at once, in place of its cards.
 * @param alone whether [start] is all there is: back closes the sheet instead of leading to the ayahs of [page].
 */
internal class ComparisonRequest(
    val page: Int,
    val start: AyahKey? = null,
    val word: WordRef? = null,
    val card: SimilarCard? = null,
    val with: AyahKey? = null,
    val alone: Boolean = false,
)

internal fun Memorization.compare(
    ayah: AyahKey? = null,
    word: WordRef? = null,
    card: SimilarCard? = null,
) {
    // Over a take the words would be before the reader; its review is over the page already, and opens cards itself.
    if (recitation.phase != Recitation.Phase.IDLE && recitation.phase != Recitation.Phase.REVIEW) return
    comparison = ComparisonRequest(page, ayah, word, card)
}

/** The comparisons kept for review, by [VersePair.id] with their notes, and how one is kept or, with null, dropped. */
internal class KeptComparisons(
    val notes: Map<String, String>,
    val save: (id: String, note: String?) -> Unit,
)

/** The [KeptComparisons] of the settings, for who opens them outside the memorization. */
internal class SavedComparisons(
    val notes: Flow<Map<String, String>>,
    val save: (id: String, note: String?) -> Unit,
)

/** «المتشابهات» over the exercise. */
@Composable
internal fun PracticeSimilarSheet(
    practice: Memorization,
    request: ComparisonRequest,
) = SimilarSheet(
    request,
    KeptComparisons(practice.options.comparisons, practice::saveComparison),
    hint = Res.string.similar_hint_hold,
    place = practiceSheetPlace(),
    close = { practice.comparison = null },
)

/** «المتشابهات» over the page being read while [panels] has it open, with the comparisons of the memorization. */
@Composable
internal fun ReadingSimilarSheet(
    panels: ReaderPanels,
    // The reader's own: both are kept by the screen's entry.
    viewModel: ReaderViewModel = koinViewModel(),
) {
    val request = panels.similar ?: return
    val notes by viewModel.comparisons.notes.collectAsStateWithLifecycle(emptyMap())
    SimilarSheet(
        request,
        KeptComparisons(notes, viewModel.comparisons.save),
        hint = Res.string.similar_hint,
        place = SheetPlace(Modifier, BottomSheetDefaults.SheetMaxWidth),
        close = { panels.similar = null },
    )
}

/**
 * «المتشابهات» of [ayah] over a screen of «حفظي», what the scholars say of it and [others] first; of a [pair] the
 * reader mixes, the two alone, whether the scholars or only the wording set them side by side.
 */
@Composable
internal fun HifzSimilarSheet(
    ayah: AyahKey,
    others: List<AyahKey>,
    pair: Boolean,
    comparisons: SavedComparisons,
    close: () -> Unit,
) {
    val notes by comparisons.notes.collectAsStateWithLifecycle(emptyMap())
    val table = rememberSimilarTable() ?: return
    val request =
        remember(ayah, others, pair, table) {
            val card = table.of(ayah).firstOrNull { card -> others.all { card.placeOf(it) != null } }
            ComparisonRequest(
                MushafUnits.ofAyah(ayah).page,
                ayah,
                card = card,
                with = others.first().takeIf { pair },
                alone = true,
            )
        }
    SimilarSheet(
        request,
        KeptComparisons(notes, comparisons.save),
        hint = Res.string.similar_hint,
        place = SheetPlace(Modifier, BottomSheetDefaults.SheetMaxWidth),
        close = close,
    )
}

@Composable
private fun SimilarSheet(
    request: ComparisonRequest,
    kept: KeptComparisons,
    hint: StringResource,
    place: SheetPlace,
    close: () -> Unit,
) {
    var retry by remember { mutableIntStateOf(0) }
    val load = rememberComparisons(request, retry)
    val data = load.data
    val browsing = remember(request) { Browsing(request) }
    LaunchedEffect(browsing, data) { if (data != null) browsing.start(data) }
    val back = browsing.back
    ModalSheet(
        onDismiss = close,
        modifier = place.modifier,
        maxWidth = place.maxWidth,
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        contentColor = AyWaBayanThemeTokens.colors.text,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = back == null),
    ) {
        // The system's back goes where the arrow does.
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = back != null,
            onBackCompleted = { back?.invoke() },
        )
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SheetTitle(
                stringResource(Res.string.similar_title),
                modifier = Modifier.padding(start = if (back == null) 20.dp else 8.dp, end = 20.dp),
                start = { if (back != null) BackButton(back) },
            )
            when {
                load.failed -> TextButton(onClick = { retry++ }) { Text(stringResource(Res.string.pack_retry)) }
                data == null || !browsing.started -> CircularProgressIndicator()
                else -> ComparisonBrowser(browsing, data, kept, hint)
            }
        }
    }
}

/** One ayah beside another, among the [pairs] the reader steps through. */
internal class OpenPairs(
    val pairs: List<VersePair>,
    val at: Int,
    /** Found by the wording alone. */
    val suggested: Boolean = false,
    /** From «للمراجعة»: the words that differ start hidden. */
    val reviewing: Boolean = false,
) {
    fun at(index: Int) = OpenPairs(pairs, index, suggested, reviewing)
}

/** Where the reader is in the sheet: a list, the cards of an ayah, or a comparison. */
@Stable
private class Browsing(
    val request: ComparisonRequest,
) {
    var started by mutableStateOf(false)
        private set
    var reviewing by mutableStateOf(false)

    /** The ayah whose cards show. */
    var source by mutableStateOf<AyahKey?>(null)
        private set
    var open by mutableStateOf<OpenPairs?>(null)

    val back: (() -> Unit)?
        get() =
            when {
                open != null && (source != null || !request.alone) -> ({ open = null })
                source != null && !request.alone -> ({ source = null })
                else -> null
            }

    fun start(data: PageComparisons) {
        val pair = data.pair(request.start, request.with)
        if (!started) {
            if (pair != null) {
                open = OpenPairs(listOf(pair), 0, suggested = !data.hasCard(pair))
            } else {
                request.start?.let { show(it, data) }
            }
        }
        started = true
    }

    /** The cards of [ayah]. Where only the wording suggests something, its comparisons are all there is to see. */
    fun show(
        ayah: AyahKey,
        data: PageComparisons,
    ) {
        val group = data.groups[ayah]
        if (group != null && group.cards.isEmpty()) {
            open = OpenPairs(group.suggestions, 0, suggested = true)
        } else {
            source = ayah
        }
    }
}

@Composable
private fun ComparisonBrowser(
    browsing: Browsing,
    data: PageComparisons,
    kept: KeptComparisons,
    hint: StringResource,
) {
    val open = browsing.open
    val source = browsing.source
    val cards = rememberSaveableStateHolder()
    val arriving = Modifier.fadesInOn(listOf(source, open?.pairs, open?.at, browsing.reviewing))
    when {
        open != null -> {
            OpenComparison(open, data, kept, arriving) { browsing.open = it }
        }

        source != null -> {
            // Back from a comparison the reader finds the cards as they left them.
            cards.SaveableStateProvider(source.toString()) {
                AyahCards(source, data, browsing.request, arriving) { browsing.open = it }
            }
        }

        else -> {
            StudyTabRow(
                listOf(stringResource(Res.string.similar_page), stringResource(Res.string.similar_saved)),
                if (browsing.reviewing) 1 else 0,
                { browsing.reviewing = it == 1 },
            )
            if (browsing.reviewing) {
                SavedPairs(data, kept, arriving) { browsing.open = it }
            } else {
                PageAyahs(data, hint, arriving) { browsing.show(it, data) }
            }
        }
    }
}

@Composable
private fun OpenComparison(
    open: OpenPairs,
    data: PageComparisons,
    kept: KeptComparisons,
    modifier: Modifier = Modifier,
    show: (OpenPairs?) -> Unit,
) {
    val pair = open.pairs.getOrNull(open.at)
    if (pair == null) {
        Text(stringResource(Res.string.similar_empty), Modifier.padding(20.dp))
        return
    }
    if (open.pairs.size > 1) ComparisonPager(open.at, open.pairs.size) { show(open.at(it)) }
    if (open.suggested) SuggestedHeading()
    key(pair.id) {
        ComparisonBody(pair, data, open.reviewing, kept.notes[pair.id], modifier) { note ->
            kept.save(pair.id, note)
            if (open.reviewing && note == null) show(null)
        }
    }
}

@Composable
private fun PageAyahs(
    data: PageComparisons,
    hint: StringResource,
    modifier: Modifier = Modifier,
    open: (AyahKey) -> Unit,
) {
    LazyColumn(modifier.fillMaxWidth()) {
        item {
            Text(
                stringResource(hint),
                Modifier.padding(20.dp),
                color = AyWaBayanThemeTokens.colors.secondaryText,
            )
        }
        if (data.groups.isEmpty()) item { Text(stringResource(Res.string.similar_empty), Modifier.padding(20.dp)) }
        items(data.groups.keys.toList()) { ayah ->
            Text(recitationPlace(ayah), Modifier.fillMaxWidth().clickable { open(ayah) }.padding(20.dp, 14.dp))
        }
    }
}

@Composable
private fun SavedPairs(
    data: PageComparisons,
    kept: KeptComparisons,
    modifier: Modifier = Modifier,
    open: (OpenPairs) -> Unit,
) {
    val pairs = remember(data, kept.notes) { data.saved(kept.notes.keys) }
    LazyColumn(modifier.fillMaxWidth()) {
        if (pairs.isEmpty()) item { Text(stringResource(Res.string.similar_none_saved), Modifier.padding(20.dp)) }
        items(pairs.size) { i ->
            Text(
                pairs[i].label(),
                Modifier
                    .fillMaxWidth()
                    .clickable { open(OpenPairs(pairs, i, reviewing = true)) }
                    .padding(20.dp, 14.dp),
            )
        }
    }
}

@Composable
private fun ComparisonPager(
    current: Int,
    size: Int,
    move: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        TextButton(
            onClick = { move(current - 1) },
            enabled = current > 0,
        ) { Text(stringResource(Res.string.study_back)) }
        Text(stringResource(Res.string.similar_count, (current + 1).toArabicIndicDigits(), size.toArabicIndicDigits()))
        TextButton(onClick = { move(current + 1) }, enabled = current < size - 1) {
            Text(stringResource(Res.string.study_forward))
        }
    }
}
