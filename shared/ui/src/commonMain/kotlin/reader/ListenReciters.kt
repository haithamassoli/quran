package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuCheck
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.ReciterSearch
import com.haithamassoli.aywabayan.ui.listening.ReciterTitle
import com.haithamassoli.aywabayan.ui.listening.SearchedList
import com.haithamassoli.aywabayan.ui.listening.noReciter
import com.haithamassoli.aywabayan.ui.listening.reciterOrder
import com.haithamassoli.aywabayan.ui.listening.searchReciters
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listen_reader
import kotlinx.coroutines.flow.drop

/**
 * Who recites «استمع وردّد», the one chosen before first. There are too many for a menu, which lays all of them out at
 * once.
 */
@Composable
internal fun ListenRecitersSheet(
    reciter: String,
    close: () -> Unit,
    choose: (String) -> Unit,
) {
    val field = rememberTextFieldState()
    val query = field.text.toString()
    val chosen = remember { Reciters.require(reciter) }
    // A voice with some of the surahs only could stop in the middle of the passage.
    val matches = remember(query) { reciterOrder(searchReciters(query).filter { it.complete }, chosen) }
    val list = rememberLazyListState()
    LaunchedEffect(field, list) {
        // Requested rather than awaited: a scroll by the reader would cancel a suspended one, and end the collection.
        snapshotFlow { field.text.toString() }.drop(1).collect { list.requestScrollToItem(0) }
    }
    PracticeSheet(Res.string.listen_reader, close, toBottomEdge = true) {
        SearchedList(head = { ReciterSearch(field) }, gap = 8.dp) {
            // As high as there is room, whatever is found: the search stays where it is while the reader types.
            LazyColumn(
                Modifier.fillMaxHeight().selectableGroup(),
                list,
                contentPadding = practiceSheetFoot(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (matches.isEmpty()) noReciter()
                items(matches, key = { it.id }) { voice ->
                    ReciterRow(voice, voice == chosen) { choose(voice.id) }
                }
            }
        }
    }
}

@Composable
private fun ReciterRow(
    reciter: Reciter,
    chosen: Boolean,
    choose: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(colors.secondaryGroupedBackground)
            .selectable(chosen, role = Role.RadioButton, onClick = choose)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReciterTitle(reciter, Modifier.weight(1f))
        MenuCheck(chosen)
    }
}
