package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.saved.SavedAyahRepository
import com.haithamassoli.aywabayan.ui.bookmarks.formatDate
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.saved_all_days
import com.haithamassoli.aywabayan.ui.resources.saved_all_pages
import com.haithamassoli.aywabayan.ui.resources.saved_date
import com.haithamassoli.aywabayan.ui.resources.saved_empty_favorites
import com.haithamassoli.aywabayan.ui.resources.saved_error
import com.haithamassoli.aywabayan.ui.resources.saved_page
import com.haithamassoli.aywabayan.ui.resources.saved_unstar
import com.haithamassoli.aywabayan.ui.saved.rememberSavedEdits
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirTitles
import com.haithamassoli.aywabayan.ui.study.tafsir.rememberTafsirTitles
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * «المفضلة»: the starred ayahs and tafsirs. A row opens the ayah's page ([navigate]), or the tafsir its star is on
 * ([openTafsir]).
 */
@Composable
internal fun FavoritesList(
    navigate: (Int) -> Unit,
    openTafsir: (page: Int, ayah: AyahKey, source: String, annotation: String?) -> Unit,
) {
    val repository = koinInject<SavedAyahRepository>()
    val entries by remember(repository) {
        repository.entries(notes = false).map { it.map(SavedEntry::Mark) }
    }.collectAsStateWithLifecycle(null)
    val edits = rememberSavedEdits(repository)
    val titles = rememberTafsirTitles()
    Column(Modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.groupedBackground)) {
        if (edits.failed) IndexMessage(stringResource(Res.string.saved_error))
        val loaded = entries
        when {
            loaded == null -> CenteredProgress()
            loaded.isEmpty() -> IndexMessage(stringResource(Res.string.saved_empty_favorites))
            else -> FavoriteRows(loaded, titles, navigate, openTafsir) { edits.remove(it.saved) }
        }
    }
}

@Composable
private fun FavoriteRows(
    entries: List<SavedEntry.Mark>,
    titles: TafsirTitles,
    navigate: (Int) -> Unit,
    openTafsir: (page: Int, ayah: AyahKey, source: String, annotation: String?) -> Unit,
    unstar: (SavedEntry.Mark) -> Unit,
) {
    var pages by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable(pages) { mutableStateOf<Int?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val zone = remember { TimeZone.currentSystemDefault() }
    val groups = remember(entries, pages, zone) { savedGroups(entries, pages, zone) }
    val active = selected?.takeIf { it in groups }
    Column {
        ConnectedChoices(
            labels = listOf(stringResource(Res.string.saved_date), stringResource(Res.string.saved_page)),
            selectedIndex = if (pages) 1 else 0,
            onSelect = { pages = it == 1 },
            // Room under the tabs, as the السور tab leaves above its own switch (IndexListSwitch).
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
        )
        TextButton(
            onClick = { choosing = true },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(groupLabel(active, pages) + " ▾")
        }
        if (choosing) {
            SavedFilterDialog(
                values = groups.keys.toList(),
                pages = pages,
                active = active,
                onDismiss = { choosing = false },
                onSelect = {
                    selected = it
                    choosing = false
                },
            )
        }
        val visible = remember(groups, active) { groups[active] ?: groups.values.flatten() }
        val arriving = Modifier.fadesInOn(pages to active)
        key(pages, active) {
            LazyColumn(arriving, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.rowKey }) { entry ->
                    val open = {
                        val source = entry.source
                        if (source == null) navigate(entry.page) else openTafsir(entry.page, entry.key, source, null)
                    }
                    val title = entry.source?.let(titles::of)
                    FavoriteRow(entry, title, zone, open, { unstar(entry) }, Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun SavedFilterDialog(
    values: List<Int>,
    pages: Boolean,
    active: Int?,
    onDismiss: () -> Unit,
    onSelect: (Int?) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    // A row has the page's colour, which on the white and the black background is not the dialog's.
    val row = if (colors.edgeStroke == null) Color.Unspecified else Color.Transparent
    AppDialog(
        onDismissRequest = onDismiss,
        text = {
            LazyColumn(Modifier.selectableGroup()) {
                items(values) { value ->
                    ListItem(
                        selected = value == active,
                        onClick = { onSelect(value) },
                        colors = ListItemDefaults.colors(containerColor = row),
                    ) {
                        Text(groupLabel(value, pages))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(null) }, shapes = ButtonDefaults.shapes()) {
                Text(groupLabel(null, pages))
            }
        },
    )
}

/** The page or the day [value], or every one of them for `null`. */
@Composable
private fun groupLabel(
    value: Int?,
    pages: Boolean,
): String =
    when {
        value == null -> stringResource(if (pages) Res.string.saved_all_pages else Res.string.saved_all_days)
        pages -> stringResource(Res.string.reader_page_number, value.toArabicIndicDigits())
        else -> formatDate(LocalDate.fromEpochDays(value))
    }

@Composable
private fun FavoriteRow(
    entry: SavedEntry.Mark,
    sourceTitle: String?,
    zone: TimeZone,
    open: () -> Unit,
    unstar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val day = formatDate(entry.updatedAt.toLocalDateTime(zone).date)
    SegmentedListItem(
        onClick = open,
        modifier = modifier.padding(horizontal = 16.dp),
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        trailingContent = {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = unstar) {
                Icon(
                    painterResource(Res.drawable.ic_star),
                    stringResource(Res.string.saved_unstar),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // A star on a tafsir names it first: it is the book's, not the ayah's.
                sourceTitle?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Text(
                    text = groupLabel(entry.page, true) + " · " + day,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
    ) {
        Text(entry.key.arabicReference(), style = MaterialTheme.typography.titleMediumEmphasized)
    }
}
