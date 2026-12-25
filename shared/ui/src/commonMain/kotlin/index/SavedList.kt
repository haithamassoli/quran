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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotationRepository
import com.haithamassoli.aywabayan.data.saved.SavedAyahRepository
import com.haithamassoli.aywabayan.ui.bookmarks.formatDate
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_note
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.saved_all_days
import com.haithamassoli.aywabayan.ui.resources.saved_all_pages
import com.haithamassoli.aywabayan.ui.resources.saved_date
import com.haithamassoli.aywabayan.ui.resources.saved_edit_note
import com.haithamassoli.aywabayan.ui.resources.saved_empty_favorites
import com.haithamassoli.aywabayan.ui.resources.saved_empty_notes
import com.haithamassoli.aywabayan.ui.resources.saved_error
import com.haithamassoli.aywabayan.ui.resources.saved_page
import com.haithamassoli.aywabayan.ui.resources.saved_unstar
import com.haithamassoli.aywabayan.ui.saved.NoteDialog
import com.haithamassoli.aywabayan.ui.saved.SavedMarks
import com.haithamassoli.aywabayan.ui.saved.rememberSavedEdits
import com.haithamassoli.aywabayan.ui.study.rememberPassage
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirTitles
import com.haithamassoli.aywabayan.ui.study.tafsir.rememberTafsirTitles
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The favorites or the notes ([tab]), of the ayahs, of their tafsirs and of passages in these ([allNotes]). A row opens
 * the ayah's page ([navigate]), or the tafsir it belongs to ([openTafsir]), at the passage it is on.
 */
@Composable
internal fun SavedList(
    tab: IndexTab,
    navigate: (Int) -> Unit,
    openTafsir: (page: Int, ayah: AyahKey, source: String, annotation: String?) -> Unit,
) {
    val repository = koinInject<SavedAyahRepository>()
    val annotations = koinInject<TafsirAnnotationRepository>()
    val notes = tab == IndexTab.NOTES
    val entries by remember(repository, annotations, notes) {
        if (notes) {
            combine(repository.entries(notes = true), annotations.all(), ::allNotes)
        } else {
            repository.entries(notes = false).map { it.map(SavedEntry::Mark) }
        }
    }.collectAsStateWithLifecycle(null)
    val edits = rememberSavedEdits(repository)
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val titles = rememberTafsirTitles()
    Column(Modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.groupedBackground)) {
        if (edits.failed && editing == null) IndexMessage(stringResource(Res.string.saved_error))
        val loaded = entries
        when {
            loaded == null -> {
                CenteredProgress()
            }

            loaded.isEmpty() -> {
                IndexMessage(
                    stringResource(if (notes) Res.string.saved_empty_notes else Res.string.saved_empty_favorites),
                )
            }

            else -> {
                SavedRows(loaded, titles, navigate, openTafsir) {
                    if (notes) editing = it.rowKey else edits.remove(it.saved)
                }
            }
        }
        loaded?.filterIsInstance<SavedEntry.Mark>()?.firstOrNull { it.rowKey == editing }?.let {
            val marks = SavedMarks(it.key, it.source, listOf(it.saved), edits)
            NoteDialog(marks, it.source?.let(titles::of)) { editing = null }
        }
    }
}

@Composable
private fun SavedRows(
    entries: List<SavedEntry>,
    titles: TafsirTitles,
    navigate: (Int) -> Unit,
    openTafsir: (page: Int, ayah: AyahKey, source: String, annotation: String?) -> Unit,
    edit: (SavedEntry.Mark) -> Unit,
) {
    var pages by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable(pages) { mutableStateOf<Int?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val zone = remember { TimeZone.currentSystemDefault() }
    val groups = remember(entries, pages, zone) { savedGroups(entries, pages, zone) }
    val active = selected?.takeIf { it in groups }
    val all = stringResource(if (pages) Res.string.saved_all_pages else Res.string.saved_all_days)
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
            Text((active?.let { groupLabel(it, pages) } ?: all) + " ▾")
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
        androidx.compose.runtime.key(pages, active) {
            LazyColumn(arriving, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.rowKey }) { entry ->
                    val open = {
                        val source = entry.source
                        val passage = (entry as? SavedEntry.Passage)?.annotation?.id
                        if (source == null) navigate(entry.page) else openTafsir(entry.page, entry.key, source, passage)
                    }
                    val title = entry.source?.let(titles::of)
                    SavedRow(entry, title, zone, open, edit, Modifier.animateItem())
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
                Text(stringResource(if (pages) Res.string.saved_all_pages else Res.string.saved_all_days))
            }
        },
    )
}

@Composable
private fun groupLabel(
    value: Int,
    pages: Boolean,
): String =
    if (pages) {
        stringResource(Res.string.reader_page_number, value.toArabicIndicDigits())
    } else {
        formatDate(LocalDate.fromEpochDays(value))
    }

@Composable
private fun SavedRow(
    entry: SavedEntry,
    sourceTitle: String?,
    zone: TimeZone,
    open: () -> Unit,
    edit: (SavedEntry.Mark) -> Unit,
    modifier: Modifier = Modifier,
) {
    val day = formatDate(entry.updatedAt.toLocalDateTime(zone).date)
    SegmentedListItem(
        onClick = open,
        modifier = modifier.padding(horizontal = 16.dp),
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        trailingContent = {
            // The note of a passage is written beside its passage, which the row opens: there is no button for it here.
            if (entry is SavedEntry.Mark) {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { edit(entry) }) {
                    Icon(
                        painterResource(if (entry.note == null) Res.drawable.ic_star else Res.drawable.ic_note),
                        stringResource(if (entry.note == null) Res.string.saved_unstar else Res.string.saved_edit_note),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // A mark on a tafsir names it first: the star or the note is the book's, not the ayah's.
                sourceTitle?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                if (entry is SavedEntry.Passage) {
                    Text(
                        text = rememberPassage(entry.annotation.passage.quote),
                        color = AyWaBayanThemeTokens.colors.secondaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                entry.note?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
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
