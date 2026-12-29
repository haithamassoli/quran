package com.haithamassoli.aywabayan.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.ChoiceChip
import com.haithamassoli.aywabayan.ui.designsystem.components.FadingText
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.search_all
import com.haithamassoli.aywabayan.ui.resources.search_no_results
import com.haithamassoli.aywabayan.ui.resources.search_section
import com.haithamassoli.aywabayan.ui.resources.search_section_ayahs
import com.haithamassoli.aywabayan.ui.resources.search_section_juz
import com.haithamassoli.aywabayan.ui.resources.search_section_pages
import com.haithamassoli.aywabayan.ui.resources.search_section_quarters
import com.haithamassoli.aywabayan.ui.resources.search_section_surahs
import com.haithamassoli.aywabayan.ui.resources.search_section_tafsirs
import com.haithamassoli.aywabayan.ui.resources.search_section_topics
import com.haithamassoli.aywabayan.ui.resources.search_show_all
import com.haithamassoli.aywabayan.ui.resources.search_show_all_of
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What was found: the place the query names, or the groups under each other, the best of the long ones, or the one
 * chosen in the row of chips.
 *
 * A choice among the groups of the mushaf ends with the results it was made on: other words start with everything
 * visible. «في التفاسير» stays while the words are refined, with its filters, which only show there and so only count
 * there.
 *
 * @param side the room beside results in the middle of a wide pane.
 */
@Composable
internal fun ResultList(
    found: SearchUiState.Results,
    search: TafsirSearch,
    actions: ResultActions,
    side: Dp,
) {
    val sections = found.sections
    val tafsirs = search.collect()
    var mushafKind by remember(sections) { mutableStateOf<SearchSectionKind?>(null) }
    var inTafsirs by rememberSaveable { mutableStateOf(false) }
    val kinds = sections.map { it.kind } + tafsirs.kinds
    val shown = (if (inTafsirs) SearchSectionKind.TAFSIRS else mushafKind)?.takeIf { it in kinds }
    LaunchedEffect(inTafsirs) { if (!inTafsirs) search.onFilters(TafsirFilters()) }
    val select: (SearchSectionKind?) -> Unit = {
        inTafsirs = it == SearchSectionKind.TAFSIRS
        mushafKind = it
    }
    Column(Modifier.fillMaxSize()) {
        if (kinds.size > 1 || tafsirs.searched) KindChips(kinds, shown, side, select)
        when {
            found.place != null -> FoundPlace(found.place, side, actions.open)
            kinds.isEmpty() -> ResultMessage(stringResource(Res.string.search_no_results))
            else -> Groups(sections, shown, tafsirs, search, actions, side, select)
        }
    }
}

/** @param shown the only group to show, in full; `null` for all, the long ones shortened. */
@Composable
private fun Groups(
    sections: List<SearchSection>,
    shown: SearchSectionKind?,
    tafsirs: TafsirsFound,
    search: TafsirSearch,
    actions: ResultActions,
    side: Dp,
    select: (SearchSectionKind?) -> Unit,
) {
    val hafs = rememberQuranFont()
    // Back at the top for other results, and where the reader left them on the way back from a tafsir.
    val list = rememberSaveable(sections, shown, tafsirs.request, saver = LazyListState.Saver) { LazyListState() }
    // The keyboard makes room for results that are being read: on a phone on its side it leaves none.
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(list, keyboard) {
        snapshotFlow { list.isScrollInProgress }.collect { scrolling -> if (scrolling) keyboard?.hide() }
    }
    var openTopic by rememberSaveable(tafsirs.request) { mutableStateOf<Int?>(null) }
    val all = shown == null
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize(),
        contentPadding = resultInsets(side),
    ) {
        sections.filter { all || it.kind == shown }.forEach { section ->
            section(section, short = all && tafsirs.searched, hafs, actions.open, select)
        }
        if (all || shown == SearchSectionKind.TOPICS) {
            topics(
                topics = tafsirs.topics,
                short = all,
                open = openTopic,
                onToggle = { openTopic = if (openTopic == it) null else it },
                onOpen = actions.open,
                onShowAll = { select(SearchSectionKind.TOPICS) },
            )
        }
        if (all) {
            tafsirsInShort(tafsirs, foundElsewhere = sections.isNotEmpty(), search, actions) {
                select(SearchSectionKind.TAFSIRS)
            }
        } else if (shown == SearchSectionKind.TAFSIRS) {
            tafsirsInFull(tafsirs, search, actions)
        }
    }
}

/** The room under results for the keyboard and the navigation bar, and [side] beside them. */
@Composable
internal fun resultInsets(side: Dp): PaddingValues =
    WindowInsets.navigationBars
        .union(WindowInsets.ime)
        .add(WindowInsets(left = side, right = side))
        .asPaddingValues()

@Composable
private fun KindChips(
    kinds: List<SearchSectionKind>,
    selected: SearchSectionKind?,
    side: Dp,
    onSelect: (SearchSectionKind?) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(horizontal = 12.dp + side),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            ChoiceChip(stringResource(Res.string.search_all), selected == null) { onSelect(null) }
        }
        items(kinds, key = { it.name }) { kind ->
            ChoiceChip(stringResource(kind.label), selected == kind) { onSelect(kind) }
        }
    }
}

/** @param short only the first ayahs, so that the groups after them are not hundreds of rows away. */
private fun LazyListScope.section(
    section: SearchSection,
    short: Boolean,
    hafs: FontFamily,
    onOpen: (SearchHit) -> Unit,
    onShowAll: (SearchSectionKind) -> Unit,
) {
    val hits = if (short && section.kind == SearchSectionKind.AYAHS) section.hits.take(SHORT_LIST) else section.hits
    item(key = "header-${section.kind}", contentType = "header") {
        val label = stringResource(section.kind.label)
        SectionHeader(
            stringResource(Res.string.search_section, label, section.hits.size.toArabicIndicDigits()),
        )
    }
    // By kind: only ayah, juz and quarter rows have Quran text under their title, so a slot is reused for a row of
    // the same layout.
    itemsIndexed(hits, key = { _, hit -> hit.key }, contentType = { _, hit -> hit::class }) { index, hit ->
        ResultRow(index, hits.size, onClick = { onOpen(hit) }) { HitRow(hit, hafs) }
    }
    if (hits.size < section.hits.size) showAll(section.kind) { onShowAll(section.kind) }
}

/** The way from the first results of a group to all of them. */
internal fun LazyListScope.showAll(
    kind: SearchSectionKind,
    onClick: () -> Unit,
) {
    item(key = "all-$kind", contentType = "all") {
        val description = stringResource(Res.string.search_show_all_of, stringResource(kind.label))
        TextButton(
            onClick = onClick,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.padding(horizontal = 12.dp).semantics { contentDescription = description },
        ) {
            Text(stringResource(Res.string.search_show_all))
        }
    }
}

@Composable
internal fun ResultRow(
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = modifier.padding(horizontal = 12.dp, vertical = 1.dp),
        colors =
            ListItemDefaults.segmentedColors(
                containerColor = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
            ),
        content = content,
    )
}

/** A line in place of results. */
@Composable
internal fun ResultMessage(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(24.dp),
    )
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmallEmphasized.asHeading(),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { heading() },
    )
}

@Composable
private fun HitRow(
    hit: SearchHit,
    hafs: FontFamily,
) {
    val pageNumber = hit.page.toArabicIndicDigits()
    when (hit) {
        is SearchHit.Page -> {
            HitLayout(
                title = stringResource(Res.string.reader_page_number, pageNumber),
                trailing = hit.surahNames.joinToString(SURAH_SEPARATOR),
            )
        }

        is SearchHit.Surah -> {
            HitLayout(
                title = hit.surah.nameArabic,
                trailing = pageNumber,
            )
        }

        is SearchHit.Juz -> {
            HitLayout(
                title = hit.juz.title,
                trailing = pageNumber,
                quranText = hit.text,
                hafs = hafs,
            )
        }

        is SearchHit.Ayah -> {
            HitLayout(
                title = hit.ayah.key.arabicReference(),
                trailing = pageNumber,
                quranText = hit.ayah.text,
                hafs = hafs,
            )
        }

        is SearchHit.Quarter -> {
            HitLayout(
                title = hit.quarter.title,
                trailing = pageNumber,
                quranText = hit.quarter.startText,
                hafs = hafs,
            )
        }
    }
}

/** Keep excerpts full-width below the page number. */
@Composable
private fun HitLayout(
    title: String,
    trailing: String,
    quranText: String? = null,
    hafs: FontFamily = FontFamily.Default,
) {
    val colors = AyWaBayanThemeTokens.colors
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FadingText(
                text = title,
                color = colors.text,
                style = MaterialTheme.typography.titleMediumEmphasized,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(16.dp))
            Text(text = trailing, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, maxLines = 1)
        }
        if (quranText != null) {
            Spacer(Modifier.size(8.dp))
            Text(
                text = quranText.withoutQuranMarks(),
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = hafs,
                fontSize = 18.sp,
                lineHeight = 36.sp,
            )
        }
    }
}

internal val SearchSectionKind.label: StringResource
    get() =
        when (this) {
            SearchSectionKind.PAGES -> Res.string.search_section_pages
            SearchSectionKind.SURAHS -> Res.string.search_section_surahs
            SearchSectionKind.JUZ -> Res.string.search_section_juz
            SearchSectionKind.AYAHS -> Res.string.search_section_ayahs
            SearchSectionKind.QUARTERS -> Res.string.search_section_quarters
            SearchSectionKind.TOPICS -> Res.string.search_section_topics
            SearchSectionKind.TAFSIRS -> Res.string.search_section_tafsirs
        }

/** How many ayahs show while every group does: enough to see whether they are what was meant. */
private const val SHORT_LIST = 5

private const val SURAH_SEPARATOR = " · "
