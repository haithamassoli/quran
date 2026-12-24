package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.study.NamedTafsir
import com.haithamassoli.aywabayan.core.study.TafsirSearch
import com.haithamassoli.aywabayan.core.study.TafsirShelves
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.CardRow
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.ListSearchField
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_irab
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_title_more
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_nozool
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_more
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_none
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_others
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_selected
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_selected_hint
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_title
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_search
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_search_hint
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_search_none_on_device
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * The tafsir picker: the chosen tafsirs, in the order the tafsir mode shows them under each ayah, each with a handle
 * to drag it to another place, then the other tafsirs to add. Ticking or unticking a row adds or removes it at once;
 * there is nothing to confirm. The Quran text alone is a mode of its own (المصحف النصي), not a choice here.
 * [onOpenManager] opens the download management screen, for books that are not on the device yet.
 *
 * @param onReorder the order of the chosen tafsirs a drag left, when it ends.
 */
@Composable
internal fun TafsirPickerContent(
    state: TafsirChoices?,
    onToggle: (String) -> Unit,
    onReorder: (List<String>) -> Unit,
    onMoveBy: (id: String, offset: Int) -> Unit,
    onBack: () -> Unit,
    onOpenManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Scaffold(
        modifier = modifier,
        containerColor = colors.groupedBackground,
        topBar = { TafsirTopBar(stringResource(Res.string.study_tafsir_picker_title), onBack) },
    ) { padding ->
        if (state == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                LoadingIndicator(color = colors.tint)
            }
        } else {
            PickerList(state, onToggle, onReorder, onMoveBy, onOpenManager, padding)
        }
    }
}

@Composable
private fun PickerList(
    state: TafsirChoices,
    onToggle: (String) -> Unit,
    onReorder: (List<String>) -> Unit,
    onMoveBy: (id: String, offset: Int) -> Unit,
    onOpenManager: () -> Unit,
    padding: PaddingValues,
) {
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    // The order under the finger. The library needs each move in the list before onMove returns, which a round
    // trip through the view model's flows cannot promise; the order goes to the view model when the drag ends.
    var dragOrder by remember { mutableStateOf<List<TafsirSource>?>(null) }
    var dragging by remember { mutableStateOf(false) }
    val selected = dragOrder?.takeIf { it.toSet() == state.selected.toSet() } ?: state.selected
    // The view model has the order (or a newer change): its list is the one to show again.
    LaunchedEffect(state.selected) { if (!dragging) dragOrder = null }
    val reorderState =
        rememberReorderableLazyListState(listState) { from, to ->
            val current = dragOrder ?: selected
            val fromIndex = current.indexOfFirst { it.id == from.key }
            val toIndex = current.indexOfFirst { it.id == to.key }
            if (fromIndex >= 0 && toIndex >= 0) {
                dragOrder = current.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }
    val query = rememberTextFieldState()
    val searchable = state.available.size > SEARCH_ABOVE
    val typed = query.text.toString()
    val found = if (searchable && typed.isNotBlank()) searchSources(state.available, typed) else null
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (searchable) searchItem(query)
        if (found != null) {
            foundItems(found, state.selectedIds, onToggle)
            managerItem(onOpenManager)
            return@LazyColumn
        }
        selectedItems(
            selected = selected,
            reorderState = reorderState,
            onToggle = onToggle,
            onMoveBy = onMoveBy,
            onDragStart = {
                dragging = true
                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            },
            onDragStop = {
                dragging = false
                haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                dragOrder?.let { order -> onReorder(order.map { it.id }) }
            },
        )
        otherItems(state.others, reorderState = reorderState, onToggle = onToggle)
        managerItem(onOpenManager)
    }
}

private fun LazyListScope.searchItem(query: TextFieldState) {
    item(key = SEARCH) {
        Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            ListSearchField(
                query,
                label = stringResource(Res.string.study_tafsir_search),
                hint = stringResource(Res.string.study_tafsir_search_hint),
            )
        }
    }
}

private fun LazyListScope.managerItem(onOpenManager: () -> Unit) {
    item(key = MANAGER) {
        GroupedCard(Modifier.padding(top = 16.dp)) {
            CardRow(
                icon = painterResource(Res.drawable.ic_add),
                title = stringResource(Res.string.study_tafsir_picker_more),
                onClick = onOpenManager,
            )
        }
    }
}

/** The tafsirs [query] names, the best match first. */
@Composable
private fun searchSources(
    available: List<TafsirSource>,
    query: String,
): List<TafsirSource> {
    val named = available.map { NamedTafsir(it.id, it.title(), it.subtitle()) }
    val search = remember(available) { TafsirSearch(named) }
    return remember(search, query) {
        val byId = available.associateBy { it.id }
        search.find(query).mapNotNull(byId::get)
    }
}

/** What a search found, chosen or not, to tick or untick; the order of the chosen ones is changed without a search. */
private fun LazyListScope.foundItems(
    found: List<TafsirSource>,
    selectedIds: List<String>,
    onToggle: (String) -> Unit,
) {
    if (found.isEmpty()) {
        item(key = NONE_FOUND) {
            Text(
                text = stringResource(Res.string.study_tafsir_search_none_on_device),
                fontSize = 15.sp,
                color = AyWaBayanThemeTokens.colors.secondaryText,
                modifier =
                    Modifier
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
    items(found, key = { it.id }) { source ->
        SourceRow(
            title = source.title(),
            subtitle = source.subtitle(),
            checked = source.id in selectedIds,
            onToggle = { onToggle(source.id) },
        )
    }
}

/** The tafsirs that are not chosen, to add, under their categories. */
private fun LazyListScope.otherItems(
    others: List<TafsirSource>,
    reorderState: ReorderableLazyListState,
    onToggle: (String) -> Unit,
) {
    if (others.isEmpty()) return
    item(key = HEADER_OTHERS) {
        SectionHeader(title = stringResource(Res.string.study_tafsir_picker_others), hint = null)
    }
    TafsirShelves.grouped(others) { it.id }.forEach { (category, sources) ->
        item(key = "#$category") {
            Text(
                text = stringResource(category.title),
                fontSize = 13.sp,
                color = AyWaBayanThemeTokens.colors.secondaryText,
                style = LocalTextStyle.current.asHeading(),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp).semantics { heading() },
            )
        }
        items(sources, key = { it.id }) { source ->
            // Disabled, not left out: a row keeps its key when it is unticked, and the library would still take that
            // key for a place to drop on.
            ReorderableItem(reorderState, key = source.id, enabled = false) {
                SourceRow(
                    title = source.title(),
                    subtitle = source.subtitle(),
                    checked = false,
                    onToggle = { onToggle(source.id) },
                )
            }
        }
    }
}

/** The header and the rows of the chosen tafsirs, which a drag reorders. */
private fun LazyListScope.selectedItems(
    selected: List<TafsirSource>,
    reorderState: ReorderableLazyListState,
    onToggle: (String) -> Unit,
    onMoveBy: (id: String, offset: Int) -> Unit,
    onDragStart: () -> Unit,
    onDragStop: () -> Unit,
) {
    item(key = HEADER_SELECTED) {
        SectionHeader(
            title = stringResource(Res.string.study_tafsir_picker_selected),
            hint = stringResource(Res.string.study_tafsir_picker_selected_hint),
        )
    }
    if (selected.isEmpty()) {
        item(key = NONE_SELECTED) {
            Text(
                text = stringResource(Res.string.study_tafsir_picker_none),
                fontSize = 15.sp,
                color = AyWaBayanThemeTokens.colors.secondaryText,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }
    itemsIndexed(selected, key = { _, source -> source.id }) { index, source ->
        ReorderableItem(reorderState, key = source.id) { isDragging ->
            SelectedRow(
                source = source,
                isDragging = isDragging,
                canMoveUp = index > 0,
                canMoveDown = index < selected.lastIndex,
                onToggle = { onToggle(source.id) },
                onMoveBy = { offset -> onMoveBy(source.id, offset) },
                onDragStart = onDragStart,
                onDragStop = onDragStop,
            )
        }
    }
}

// Keys of the list items that are not tafsirs. Tafsir keys are their ids, which never start with `#`.
private const val HEADER_SELECTED = "#selected"
private const val NONE_SELECTED = "#none"
private const val HEADER_OTHERS = "#others"
private const val MANAGER = "#manager"
private const val SEARCH = "#search"
private const val NONE_FOUND = "#none-found"

/** With this many tafsirs on the device or fewer, a search would only stand over a list that shows at a glance. */
private const val SEARCH_ABOVE = 8

/** The name of a source as the picker and the cards show it. */
@Composable
internal fun TafsirSource.title(): String =
    when (this) {
        is TafsirSource.Book -> book.nameArabic
        TafsirSource.Irab -> stringResource(Res.string.study_tafsir_irab)
        TafsirSource.Nozool -> stringResource(Res.string.study_tafsir_nozool)
    }

/**
 * The bar's title in the tafsir mode: the first chosen tafsir and how many more follow it («المختصر +٢»), or a call
 * to choose when none is.
 */
@Composable
internal fun tafsirModeTitle(choice: TafsirModeChoice): String {
    val sources = choice.sources
    return when {
        sources.isEmpty() -> {
            stringResource(Res.string.study_tafsir_picker_title)
        }

        sources.size == 1 -> {
            sources.first().title()
        }

        else -> {
            val more = (sources.size - 1).toArabicIndicDigits()
            stringResource(Res.string.study_tafsir_mode_title_more, sources.first().title(), more)
        }
    }
}
