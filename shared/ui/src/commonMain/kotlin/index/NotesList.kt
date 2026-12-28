package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotationRepository
import com.haithamassoli.aywabayan.data.saved.SavedAyahRepository
import com.haithamassoli.aywabayan.ui.annotations.AnnotationStatus
import com.haithamassoli.aywabayan.ui.annotations.AnnotationStatusReader
import com.haithamassoli.aywabayan.ui.annotations.EntryKey
import com.haithamassoli.aywabayan.ui.annotations.label
import com.haithamassoli.aywabayan.ui.annotations.rememberAnnotationStatus
import com.haithamassoli.aywabayan.ui.annotations.rememberAnnotationStatusReader
import com.haithamassoli.aywabayan.ui.bookmarks.formatDate
import com.haithamassoli.aywabayan.ui.designsystem.components.FilterMark
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuChoice
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.highlight
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.annotations_all
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_note
import com.haithamassoli.aywabayan.ui.resources.ic_sort
import com.haithamassoli.aywabayan.ui.resources.notes_ayahs
import com.haithamassoli.aywabayan.ui.resources.notes_books
import com.haithamassoli.aywabayan.ui.resources.notes_filter
import com.haithamassoli.aywabayan.ui.resources.notes_no_color
import com.haithamassoli.aywabayan.ui.resources.notes_order
import com.haithamassoli.aywabayan.ui.resources.notes_order_color
import com.haithamassoli.aywabayan.ui.resources.notes_order_mushaf
import com.haithamassoli.aywabayan.ui.resources.notes_order_newest
import com.haithamassoli.aywabayan.ui.resources.notes_tafsirs
import com.haithamassoli.aywabayan.ui.resources.notes_today
import com.haithamassoli.aywabayan.ui.resources.notes_yesterday
import com.haithamassoli.aywabayan.ui.resources.saved_empty_notes
import com.haithamassoli.aywabayan.ui.resources.saved_error
import com.haithamassoli.aywabayan.ui.saved.NoteDialog
import com.haithamassoli.aywabayan.ui.saved.SavedMarks
import com.haithamassoli.aywabayan.ui.saved.rememberSavedEdits
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirTitles
import com.haithamassoli.aywabayan.ui.study.tafsir.rememberTafsirTitles
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Clock

/**
 * «الملاحظات»: the notes on ayahs, on their tafsirs and on passages in these ([allNotes]), filtered by what they are on
 * and in the order the reader chose ([NoteView]). A card opens the ayah's page ([navigate]), or the tafsir its note
 * belongs to ([openTafsir]), at the passage it is on.
 */
@Composable
internal fun NotesList(
    navigate: (Int) -> Unit,
    openTafsir: (page: Int, ayah: AyahKey, source: String, annotation: String?) -> Unit,
) {
    val repository = koinInject<SavedAyahRepository>()
    val annotations = koinInject<TafsirAnnotationRepository>()
    val list by remember(repository, annotations) {
        combine(repository.entries(notes = true), annotations.all()) { saved, all ->
            LoadedNotes(allNotes(saved, all), all.groupBy { EntryKey(it.key, it.source) })
        }
    }.collectAsStateWithLifecycle(null)
    val passages =
        PassageNotes(
            rememberAnnotationStatusReader(),
            list?.siblings.orEmpty(),
            rememberAnnotationRemover(annotations),
        )
    val edits = rememberSavedEdits(repository)
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val titles = rememberTafsirTitles()
    Column(Modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.groupedBackground)) {
        if (edits.failed && editing == null) IndexMessage(stringResource(Res.string.saved_error))
        val notes = list?.notes
        when {
            notes == null -> CenteredProgress()
            notes.isEmpty() -> IndexMessage(stringResource(Res.string.saved_empty_notes))
            else -> FilteredNotes(notes, titles, passages, navigate, openTafsir) { editing = it.rowKey }
        }
        notes?.filterIsInstance<SavedEntry.Mark>()?.firstOrNull { it.rowKey == editing }?.let {
            val marks = SavedMarks(it.key, it.source, listOf(it.saved), edits)
            NoteDialog(marks, it.source?.let(titles::of)) { editing = null }
        }
    }
}

private class LoadedNotes(
    val notes: List<SavedEntry>,
    /** Every annotation, the plain highlights too: a passage's status depends on the others of its entry. */
    val siblings: Map<EntryKey, List<TafsirAnnotation>>,
)

/**
 * What the cards of notes on passages need: the [status] of the passage, and a way to [remove] the note when it is
 * gone.
 */
internal class PassageNotes(
    private val reader: AnnotationStatusReader,
    private val siblings: Map<EntryKey, List<TafsirAnnotation>>,
    val remove: (TafsirAnnotation) -> Unit,
) {
    @Composable
    fun status(annotation: TafsirAnnotation): AnnotationStatus =
        rememberAnnotationStatus(
            reader,
            annotation,
            siblings[EntryKey(annotation.key, annotation.source)] ?: listOf(annotation),
        )
}

@Composable
private fun FilteredNotes(
    notes: List<SavedEntry>,
    titles: TafsirTitles,
    passages: PassageNotes,
    navigate: (Int) -> Unit,
    openTafsir: (page: Int, ayah: AyahKey, source: String, annotation: String?) -> Unit,
    edit: (SavedEntry.Mark) -> Unit,
) {
    var chosen by rememberSaveable(stateSaver = NoteViewSaver) { mutableStateOf(NoteView()) }
    val view = remember(notes, chosen) { chosen.within(notes) }
    // Given up for good: a filter that came back with the next note it fits would hide the others unasked.
    SideEffect { chosen = view }
    val zone = remember { TimeZone.currentSystemDefault() }
    val today = rememberToday(zone)
    val groups = remember(notes, view, zone) { noteGroups(notes, view, zone) }
    NoteControls(notes, titles, view) { chosen = it }
    val arriving = Modifier.fadesInOn(view)
    // The top of the list again for another filter or another order. Not `key(view)`: the place in the list is saved
    // under the hash of the key, and that of a class with enums is another one after the process was killed.
    key(view.scope, view.source, view.order) {
        LazyColumn(
            modifier = arriving.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            groups.forEach { group ->
                group.heading?.let { heading ->
                    item(
                        key = "$heading",
                        contentType = "heading",
                    ) { GroupHeading(heading, today, Modifier.animateItem()) }
                }
                items(group.notes, key = { it.rowKey }, contentType = { "note" }) { note ->
                    NoteCard(
                        note = note,
                        book = note.source?.let(titles::of),
                        // The heading of a day says it once for all its notes.
                        day =
                            note.updatedAt
                                .toLocalDateTime(zone)
                                .date
                                .takeIf { view.order != NoteOrder.NEWEST },
                        passages = passages,
                        open = {
                            val passage = (note as? SavedEntry.Passage)?.annotation?.id
                            note.source?.let { openTafsir(note.page, note.key, it, passage) } ?: navigate(note.page)
                        },
                        edit = edit,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

/** The choice of the reader above the list, kept over a rotation and the end of the process. */
private val NoteViewSaver =
    listSaver<NoteView, String?>(
        save = { listOf(it.scope.name, it.source, it.order.name) },
        restore = { (scope, source, order) ->
            NoteView(NoteScope.valueOf(scope.orEmpty()), source, NoteOrder.valueOf(order.orEmpty()))
        },
    )

/** The filters and the order. */
@Composable
private fun NoteControls(
    notes: List<SavedEntry>,
    titles: TafsirTitles,
    view: NoteView,
    onChange: (NoteView) -> Unit,
) {
    // Notes of one kind have nothing to be told apart by, and leave the place beside the order to the books.
    val mixed = notes.any { it.isIn(NoteScope.AYAHS) } && notes.any { it.isIn(NoteScope.TAFSIRS) }
    val books =
        @Composable {
            BookFilters(notes, titles, view.source) { onChange(view.copy(scope = NoteScope.TAFSIRS, source = it)) }
        }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            if (mixed) ScopeFilters(view.scope) { onChange(view.copy(scope = it, source = null)) } else books()
        }
        OrderMenu(view.order, colored = notes.any { it.color != null }) { onChange(view.copy(order = it)) }
    }
    if (mixed && view.scope == NoteScope.TAFSIRS) books()
}

@Composable
private fun ScopeFilters(
    selected: NoteScope,
    onSelect: (NoteScope) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val label = stringResource(Res.string.notes_filter)
    LazyRow(
        modifier = Modifier.semantics { contentDescription = label }.selectableGroup(),
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterMark(
                stringResource(Res.string.annotations_all),
                selected == NoteScope.ALL,
                { onSelect(NoteScope.ALL) },
            )
        }
        // The icons and the colours of the cards, so that a chip also says what those mean.
        item {
            FilterMark(
                stringResource(Res.string.notes_ayahs),
                selected == NoteScope.AYAHS,
                { onSelect(NoteScope.AYAHS) },
            ) { Icon(painterResource(Res.drawable.ic_note), null, Modifier.size(18.dp), tint = colors.note.icon) }
        }
        item {
            FilterMark(
                stringResource(Res.string.notes_tafsirs),
                selected == NoteScope.TAFSIRS,
                { onSelect(NoteScope.TAFSIRS) },
            ) { Icon(painterResource(Res.drawable.ic_menu_book), null, Modifier.size(18.dp), tint = colors.tint) }
        }
    }
}

/** The tafsirs the reader has notes on, once there are two to choose from. A second tap on one shows them all again. */
@Composable
private fun BookFilters(
    notes: List<SavedEntry>,
    titles: TafsirTitles,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    val sources = remember(notes) { notes.mapNotNull { it.source }.distinct() }
    val books =
        remember(sources, titles) {
            sources
                .mapNotNull { source -> titles.of(source)?.let { source to it } }
                .sortedBy { it.second }
        }
    // A tafsir the app has no name for counts too: its notes are among those that the chip of another one hides.
    if (sources.size < 2 || books.isEmpty()) return
    val label = stringResource(Res.string.notes_books)
    LazyRow(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(books, key = { it.first }) { (source, title) ->
            val chosen = source == selected
            FilterMark(title, chosen, { onSelect(source.takeUnless { chosen }) }, role = Role.Checkbox)
        }
    }
}

/** The order of the notes, behind a button that is tinted while it is not the usual one. */
@Composable
private fun OrderMenu(
    order: NoteOrder,
    /** Whether a note has a colour: without one, that order would change nothing. */
    colored: Boolean,
    onSelect: (NoteOrder) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val colors = AyWaBayanThemeTokens.colors
    val current = stringResource(order.label)
    val described = stringResource(Res.string.notes_order)
    Box(Modifier.padding(end = 12.dp)) {
        IconButton(
            onClick = { open = true },
            shapes = IconButtonDefaults.shapes(),
            colors =
                IconButtonDefaults.iconButtonColors(
                    containerColor =
                        if (order == NoteOrder.NEWEST) colors.secondaryGroupedBackground else colors.tintHighlight,
                    contentColor = colors.tint,
                ),
            modifier = Modifier.semantics { contentDescription = "$described: $current" },
        ) {
            Icon(painterResource(Res.drawable.ic_sort), null)
        }
        DropdownMenuPopup(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
            val orders = NoteOrder.entries.filter { it != NoteOrder.COLOR || colored }
            DropdownMenuGroup(shapes = MenuDefaults.groupShapes(), border = colors.edgeStroke) {
                orders.forEachIndexed { index, value ->
                    MenuChoice(stringResource(value.label), value == order, index, orders.size) {
                        open = false
                        onSelect(value)
                    }
                }
            }
        }
    }
}

private val NoteOrder.label: StringResource
    get() =
        when (this) {
            NoteOrder.NEWEST -> Res.string.notes_order_newest
            NoteOrder.MUSHAF -> Res.string.notes_order_mushaf
            NoteOrder.COLOR -> Res.string.notes_order_color
        }

@Composable
private fun GroupHeading(
    heading: NoteHeading,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        modifier =
            modifier
                .padding(
                    start = 6.dp,
                    top = 6.dp,
                    end = 6.dp,
                ).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val text =
            when (heading) {
                is NoteHeading.Day -> dayName(heading.date, today)
                is NoteHeading.Highlight -> stringResource(heading.color?.label ?: Res.string.notes_no_color)
            }
        (heading as? NoteHeading.Highlight)?.color?.let { Dot(colors.highlight(it).icon, 12.dp) }
        Text(text, style = MaterialTheme.typography.titleSmallEmphasized, color = colors.text)
    }
}

/** «اليوم», «أمس», or the date. */
@Composable
private fun dayName(
    date: LocalDate,
    today: LocalDate,
): String =
    when (date) {
        today -> stringResource(Res.string.notes_today)
        today.minus(1, DateTimeUnit.DAY) -> stringResource(Res.string.notes_yesterday)
        else -> formatDate(date)
    }

/**
 * The local day, also after midnight: the drawer stays composed while it is closed, and the headings would go on
 * calling yesterday's notes «اليوم».
 */
@Composable
private fun rememberToday(zone: TimeZone): LocalDate {
    var today by remember(zone) { mutableStateOf(Clock.System.todayIn(zone)) }
    LifecycleStartEffect(zone) {
        val midnight =
            lifecycleScope.launch {
                while (true) {
                    today = Clock.System.todayIn(zone)
                    delay(today.plus(1, DateTimeUnit.DAY).atStartOfDayIn(zone) - Clock.System.now())
                }
            }
        onStopOrDispose { midnight.cancel() }
    }
    return today
}
