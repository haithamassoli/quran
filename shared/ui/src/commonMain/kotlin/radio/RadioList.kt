package com.haithamassoli.aywabayan.ui.radio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.radio.RadioProgram
import com.haithamassoli.aywabayan.core.radio.RadioPrograms
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.ListSearchField
import com.haithamassoli.aywabayan.ui.designsystem.components.NameIndex
import com.haithamassoli.aywabayan.ui.listening.HeardMark
import com.haithamassoli.aywabayan.ui.listening.noteColor
import com.haithamassoli.aywabayan.ui.listening.optionColors
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_star_outline
import com.haithamassoli.aywabayan.ui.resources.listening_star
import com.haithamassoli.aywabayan.ui.resources.listening_unstar
import com.haithamassoli.aywabayan.ui.resources.radio_favorites
import com.haithamassoli.aywabayan.ui.resources.radio_favorites_detail
import com.haithamassoli.aywabayan.ui.resources.radio_favorites_empty
import com.haithamassoli.aywabayan.ui.resources.radio_search
import com.haithamassoli.aywabayan.ui.resources.radio_search_hint
import com.haithamassoli.aywabayan.ui.resources.radio_search_none
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The programs of one section, the starred ones, or a search through them all. A press plays and stays here, as a
 * listener may try several; one with a picture opens the player, where there is room for it.
 */
@Composable
internal fun RadioListScreen(
    listing: RadioListing,
    doors: RadioDoors,
) {
    val controller = koinInject<RadioController>()
    val state by controller.state.collectAsStateWithLifecycle()
    val rows =
        RadioRows(
            state,
            play = {
                if (it == state.program && !it.media.picture) controller.toggle() else controller.play(it)
                if (it.media.picture) doors.player()
            },
            star = controller::toggleFavorite,
        )
    val section = (listing as? RadioListing.Section)?.section
    RadioScene(section?.palette ?: RadioInk) {
        val all =
            remember(listing, state.favorites.takeIf { listing == RadioListing.Favorites }) {
                when (listing) {
                    is RadioListing.Section -> RadioPrograms.of(listing.section)
                    RadioListing.Favorites -> RadioPrograms.all.filter { it.id in state.favorites }
                    RadioListing.Search -> RadioPrograms.all
                }
            }
        val field = rememberTextFieldState()
        val list = rememberLazyListState()
        val searching = listing == RadioListing.Search
        AtTheTop(field, list)
        val mini =
            @Composable { modifier: Modifier ->
                RadioMiniPlayer(state, { doors.toggle(state, controller) }, doors.player, modifier)
            }
        RadioFrame(
            head = {
                Column {
                    RadioHeader(listing.title(), doors.back)
                    // Not taken from under what was typed when a star fewer makes the list short.
                    if (searching || all.size >= MANY ||
                        field.text.isNotEmpty()
                    ) {
                        SearchField(field, focused = searching)
                    }
                }
            },
            foot = mini.takeIf { state.begun },
        ) { Programs(listing, all, field, list, rows) }
    }
}

@Composable
private fun RadioListing.title() =
    stringResource(
        when (this) {
            is RadioListing.Section -> section.label
            RadioListing.Favorites -> Res.string.radio_favorites
            RadioListing.Search -> Res.string.radio_search
        },
    )

@Composable
private fun Programs(
    listing: RadioListing,
    all: List<RadioProgram>,
    field: TextFieldState,
    list: LazyListState,
    rows: RadioRows,
) {
    val index = remember(all) { NameIndex(all, RadioProgram::searchText) }
    val query = field.text.toString().trim()
    val searching = listing == RadioListing.Search
    val found = remember(index, query) { if (searching && query.isEmpty()) emptyList() else index.matching(query) }
    // The player under the list stands on the floor itself.
    val above = rows.state.begun && !LocalWindowShape.current.sideways
    val floor = if (above) WindowInsets() else sceneFloor()
    LazyColumn(
        Modifier.fillMaxSize(),
        list,
        contentPadding = floor.add(WindowInsets(top = 12.dp, bottom = 16.dp)).asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        when {
            found.isNotEmpty() -> programs(found, rows)
            query.isNotEmpty() -> item { Empty(stringResource(Res.string.radio_search_none)) }
            listing == RadioListing.Favorites -> item { NoFavorites() }
        }
    }
}

@Composable
private fun SearchField(
    field: TextFieldState,
    focused: Boolean,
) {
    val focus = remember { FocusRequester() }
    Box(Modifier.focusRequester(focus)) {
        ListSearchField(field, stringResource(Res.string.radio_search), stringResource(Res.string.radio_search_hint))
    }
    if (focused) LaunchedEffect(focus) { if (field.text.isEmpty()) focus.requestFocus() }
}

/** Every letter typed changes the matches, and the first ones are at the top. */
@Composable
private fun AtTheTop(
    field: TextFieldState,
    list: LazyListState,
) {
    LaunchedEffect(field, list) {
        // Requested rather than awaited: a scroll by the reader would cancel a suspended one, and end the collection.
        snapshotFlow { field.text.toString() }.drop(1).collect { list.requestScrollToItem(0) }
    }
}

/** What the rows show of what is heard, and what they do. */
private class RadioRows(
    val state: RadioState,
    val play: (RadioProgram) -> Unit,
    val star: (RadioProgram) -> Unit,
)

/** Under the headings of their groups, if they have any: each group is one piece. */
private fun LazyListScope.programs(
    found: List<RadioProgram>,
    rows: RadioRows,
) {
    for ((group, members) in found.groupBy { it.group }) {
        if (group != null) {
            item(key = "group $group", contentType = "group") {
                Text(
                    group,
                    Modifier.padding(top = 12.dp, bottom = 6.dp).semantics { heading() },
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
            }
        }
        itemsIndexed(members, key = {
            _,
            program,
            ->
            program.id
        }, contentType = { _, _ -> "program" }) { index, program ->
            ProgramRow(program, rows, index, members.size, Modifier.animateItem())
        }
    }
}

@Composable
private fun ProgramRow(
    program: RadioProgram,
    rows: RadioRows,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val state = rows.state
    val chosen = state.begun && program.id == state.program.id
    SegmentedListItem(
        selected = chosen,
        onClick = { rows.play(program) },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (chosen && state.loading) {
                    LoadingIndicator(Modifier.size(24.dp), LocalContentColor.current)
                } else if (chosen) {
                    HeardMark(state.playing)
                }
                Star(program, program.id in state.favorites) { rows.star(program) }
            }
        },
        supportingContent = { Text(program.detail, color = noteColor(chosen)) },
        colors = optionColors(),
    ) {
        Text(program.name, style = MaterialTheme.typography.titleMediumEmphasized)
    }
}

@Composable
private fun Star(
    program: RadioProgram,
    starred: Boolean,
    toggle: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    IconButton(
        onClick = {
            haptics.toggled(starred)
            toggle()
        },
        shapes = IconButtonDefaults.shapes(),
    ) {
        Icon(
            painterResource(if (starred) Res.drawable.ic_star else Res.drawable.ic_star_outline),
            // The parts of one surah and the recitations of one reciter share their name.
            stringResource(
                if (starred) Res.string.listening_unstar else Res.string.listening_star,
                "${program.name}، ${program.detail}",
            ),
            tint = if (starred) MaterialTheme.colorScheme.tertiary else LocalContentColor.current,
        )
    }
}

@Composable
private fun NoFavorites() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painterResource(Res.drawable.ic_star_outline),
            null,
            Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Text(stringResource(Res.string.radio_favorites_empty), style = MaterialTheme.typography.titleMediumEmphasized)
        Text(
            stringResource(Res.string.radio_favorites_detail),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Empty(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(vertical = 32.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** Longer lists have a search over them. */
private const val MANY = 20
