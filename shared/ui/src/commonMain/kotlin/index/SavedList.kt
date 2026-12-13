package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.saved.SavedAyah
import com.haithamassoli.aywabayan.data.saved.SavedAyahRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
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
import com.haithamassoli.aywabayan.ui.saved.rememberSavedEdits
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Bucket by local calendar day, not a rolling 24 hours. The DAO supplies newest first within each day. */
internal fun savedGroups(
    entries: List<SavedAyah>,
    pages: Boolean,
    zone: TimeZone,
): Map<Int, List<SavedAyah>> =
    if (pages) {
        entries.sortedBy { it.key }.groupBy { it.page }
    } else {
        entries.groupBy {
            it.updatedAt
                .toLocalDateTime(zone)
                .date
                .toEpochDays()
                .toInt()
        }
    }

@Composable
internal fun SavedList(
    tab: IndexTab,
    navigate: (Int) -> Unit,
) {
    val repository = koinInject<SavedAyahRepository>()
    val notes = tab == IndexTab.NOTES
    val entries by remember(repository, notes) { repository.entries(notes) }.collectAsStateWithLifecycle(null)
    val edits = rememberSavedEdits(repository)
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.groupedBackground).statusBarsPadding()) {
        DrawerTitle(stringResource(tab.label))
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
                SavedRows(loaded, navigate) {
                    if (notes) editing = it.key.toString() else edits.remove(it)
                }
            }
        }
        loaded?.firstOrNull { it.key.toString() == editing }?.let {
            NoteDialog(it.key, it, edits) { editing = null }
        }
    }
}

@Composable
private fun SavedRows(
    entries: List<SavedAyah>,
    navigate: (Int) -> Unit,
    edit: (SavedAyah) -> Unit,
) {
    var pages by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable(pages) { mutableStateOf<Int?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val zone = remember { TimeZone.currentSystemDefault() }
    val groups = remember(entries, pages, zone) { savedGroups(entries, pages, zone) }
    val active = selected?.takeIf { it in groups }
    val all = stringResource(if (pages) Res.string.saved_all_pages else Res.string.saved_all_days)
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            FilterChip(!pages, { pages = false }, { Text(stringResource(Res.string.saved_date)) })
            FilterChip(pages, { pages = true }, { Text(stringResource(Res.string.saved_page)) })
        }
        TextButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) {
            Text((active?.let { groupLabel(it, pages) } ?: all) + " ▾")
        }
        if (choosing) {
            AlertDialog(
                onDismissRequest = { choosing = false },
                text = {
                    LazyColumn {
                        items(groups.keys.toList()) { value ->
                            TextButton(onClick = {
                                selected = value
                                choosing = false
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(groupLabel(value, pages))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        selected = null
                        choosing = false
                    }) { Text(all) }
                },
            )
        }
        val visible = remember(groups, active) { groups[active] ?: groups.values.flatten() }
        androidx.compose.runtime.key(pages, active) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.key.toString() }) { entry ->
                    SavedRow(entry, zone, { navigate(entry.page) }, { edit(entry) })
                }
            }
        }
    }
}

@Composable
private fun groupLabel(
    value: Int,
    pages: Boolean,
): String {
    if (pages) return stringResource(Res.string.reader_page_number, value.toArabicIndicDigits())
    val date = kotlinx.datetime.LocalDate.fromEpochDays(value)
    return listOf(date.day, date.month.ordinal + 1, date.year).joinToString("\u200F/") { it.toArabicIndicDigits() }
}

@Composable
private fun SavedRow(
    entry: SavedAyah,
    zone: TimeZone,
    open: () -> Unit,
    edit: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    GroupedCard {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = open).padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entry.key.arabicReference(), color = colors.text, fontWeight = FontWeight.Bold)
                entry.note?.let { Text(it, color = colors.text, maxLines = 4, overflow = TextOverflow.Ellipsis) }
                val day =
                    entry.updatedAt
                        .toLocalDateTime(zone)
                        .date
                        .toEpochDays()
                        .toInt()
                Text(groupLabel(entry.page, true) + " · " + groupLabel(day, false), color = colors.secondaryText)
            }
            IconButton(onClick = edit) {
                Icon(
                    painterResource(if (entry.note == null) Res.drawable.ic_star else Res.drawable.ic_note),
                    stringResource(if (entry.note == null) Res.string.saved_unstar else Res.string.saved_edit_note),
                    tint = colors.tint,
                )
            }
        }
    }
}
