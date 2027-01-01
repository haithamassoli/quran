package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.study.TafsirIssue
import com.haithamassoli.aywabayan.ui.annotations.AnnotatedStudyPart
import com.haithamassoli.aywabayan.ui.annotations.AnnotationSheets
import com.haithamassoli.aywabayan.ui.annotations.EntryKey
import com.haithamassoli.aywabayan.ui.annotations.TafsirAnnotator
import com.haithamassoli.aywabayan.ui.annotations.annotationToolbarRoom
import com.haithamassoli.aywabayan.ui.annotations.detectTapsOutside
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.CardSlice
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.sideRoom
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_issue_damaged
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_issue_manage
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_issue_retry
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_issue_unreadable
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_button
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_missing
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_title
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_unavailable
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_download
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_not_installed
import com.haithamassoli.aywabayan.ui.saved.rememberSavedMarks
import com.haithamassoli.aywabayan.ui.study.AyahCard
import com.haithamassoli.aywabayan.ui.study.StudyCardPart
import com.haithamassoli.aywabayan.ui.study.StudyTabRow
import com.haithamassoli.aywabayan.ui.study.StudyTextStyles
import com.haithamassoli.aywabayan.ui.study.SwipePager
import com.haithamassoli.aywabayan.ui.study.cardParts
import com.haithamassoli.aywabayan.ui.study.rememberStudyTextStyles
import com.haithamassoli.aywabayan.ui.study.rememberSwipePlaces
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The tafsir screen in the Ayah style: a `quranBars` top bar, the ayah in a card, the sections as scrolling tabs
 * pinned under the bar while the text scrolls ([PinnedTabs]), and the selected text in a card, which a swipe changes
 * too ([SwipePager]). Downloaded books that could not be read are named in a card above the tabs, with [onRetry] for a
 * failed read and [onOpenManager] for a damaged file. The reader highlights and annotates the text as in the tafsir
 * mode ([AnnotatedStudyPart]).
 *
 * @param onRead asks for the text of a section that comes on screen, chosen or not yet.
 * @param focus the passage the screen was opened on (an annotation of the collection, a result of the search) and its
 *   source: once that source's text is laid out, the list scrolls to the passage and flashes it, once.
 */
@Composable
internal fun TafsirContent(
    ayah: AyahKey,
    state: TafsirUiState,
    onSelect: (String) -> Unit,
    onRead: (String) -> Unit,
    onBack: () -> Unit,
    onOpenManager: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    focus: EntryFocus? = null,
) {
    val colors = AyWaBayanThemeTokens.colors
    Scaffold(
        modifier = modifier,
        containerColor = colors.groupedBackground,
        topBar = {
            TafsirTopBar(stringResource(Res.string.study_tafsir_title, ayah.arabicReference()), onBack) {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = onOpenManager) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_add),
                        contentDescription = stringResource(Res.string.study_tafsir_manager_button),
                        tint = colors.tint,
                    )
                }
            }
        },
    ) { padding ->
        when (state) {
            TafsirUiState.Loading -> {
                TafsirsLoading(padding)
            }

            TafsirUiState.Unavailable -> {
                Text(
                    text = stringResource(Res.string.study_tafsir_unavailable),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(padding).padding(horizontal = sideRoom()).padding(24.dp),
                )
            }

            is TafsirUiState.Loaded -> {
                val titles = rememberTafsirTitles()
                TafsirBody(ayah, state, onSelect, onRead, padding, focus) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        state.missingSource?.let { MissingSourceCard(titles.of(it) ?: it, onOpenManager) }
                        if (state.issues.isNotEmpty()) IssuesCard(state.issues, onRetry, onOpenManager)
                    }
                }
            }
        }
    }
}

@Composable
private fun TafsirBody(
    ayah: AyahKey,
    state: TafsirUiState.Loaded,
    onSelect: (String) -> Unit,
    onRead: (String) -> Unit,
    padding: PaddingValues,
    focus: EntryFocus?,
    issues: @Composable () -> Unit,
) {
    val selected = rememberUpdatedState(state.selected)
    // The pager also tells where it is when nobody swiped: that is no choice of the reader.
    val swiped = remember(onSelect) { { id: String -> if (id != selected.value) onSelect(id) } }
    val places = rememberSwipePlaces(state.selected, state.sections.map { it.source.id }, onSwipe = swiped)
    val annotator = rememberSectionAnnotator(ayah, state)
    val tabs = rememberPinnedTabsState()
    val hasIssues = state.issues.isNotEmpty() || state.missingSource != null
    val toolbarBottom = padding.calculateBottomPadding() + 24.dp
    val side = Modifier.padding(horizontal = sideRoom())
    Box(Modifier.fillMaxSize()) {
        PinnedTabs(
            state = tabs,
            // Taps on the text, not on the toolbar, close the selection: its buttons act on it. This fills the screen, so
            // a tap under a short text is on it too.
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    .padding(bottom = annotationToolbarRoom(annotator, toolbarBottom))
                    .detectTapsOutside(annotator::tapInList),
            head = {
                state.ayahText?.let { AyahCard(it, ayah, side.padding(vertical = 16.dp)) }
                if (hasIssues) Box(side.padding(bottom = 16.dp)) { issues() }
            },
        ) {
            Box(side) {
                SectionTabs(state) { id ->
                    places.jumpTo(id)
                    onSelect(id)
                }
            }
            SwipePager(places, key = { it }, modifier = Modifier.weight(1f)) { id ->
                val section = state.sections.firstOrNull { it.source.id == id } ?: return@SwipePager
                LaunchedEffect(section, onRead) { onRead(id) }
                SectionPage(
                    ayah = ayah,
                    state = state,
                    section = section,
                    annotator = annotator,
                    tabs = tabs,
                    focus = focus,
                    foot = padding.calculateBottomPadding() + 16.dp,
                )
            }
        }
        BottomToolbar(annotator, toolbarBottom)
    }
    AnnotationSheets(annotator)
}

/**
 * The text of one [section] in a card, cut into one item per part so that a long tafsir is laid out a part at a time.
 *
 * @param foot what the list keeps free under its text.
 */
@Composable
private fun SectionPage(
    ayah: AyahKey,
    state: TafsirUiState.Loaded,
    section: TafsirSection,
    annotator: TafsirAnnotator,
    tabs: PinnedTabsState,
    focus: EntryFocus?,
    foot: Dp,
) {
    val id = section.source.id
    val document = state.documents[id]
    // The parts are parsed already (TafsirUiState.Loaded.documents); this only lists them.
    val parts = remember(document) { document?.cardParts().orEmpty() }
    val author = (section.source as? TafsirSource.Book)?.book?.authorArabic
    val styles = rememberStudyTextStyles()
    val sectionTitle = section.source.title()
    // Only a text can be marked or copied: a book without an entry for the ayah has nothing to keep.
    val target = section.text?.let { text -> TafsirTarget(ayah, id, sectionTitle, text, state.ayahText) }
    val headed = author != null || target != null
    val entryKey = EntryKey(ayah, id)
    val listState = rememberLazyListState()
    if (id == state.selected) SideEffect { tabs.list = listState }
    // Not at the edge a swipe shows of it: the passage is pointed out once, to a reader who has the tab open.
    if (focus != null && focus.entry == entryKey && id == state.selected) {
        RevealFocus(focus, annotator, listState, beforeParts = if (headed) 1 else 0, tabs = tabs)
    }
    val side = sideRoom()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = side, end = side, bottom = foot),
    ) {
        if (headed) {
            item(key = "author", contentType = "author") {
                // Never the last slice: the text, its spinner or the missing-text notice always follows it.
                SectionSlice(first = true, last = false) {
                    SectionHeader(author, target)
                }
            }
        }
        // A text the view model is still parsing: its card shows a spinner until then.
        sectionText(parsing = section.text != null && document == null, parts, styles, headed, annotator, entryKey)
    }
}

/** A section's text, a card slice per part, or the spinner or the notice that stands in for it. */
private fun LazyListScope.sectionText(
    parsing: Boolean,
    parts: List<StudyCardPart>,
    styles: StudyTextStyles,
    headed: Boolean,
    annotator: TafsirAnnotator,
    entryKey: EntryKey,
) {
    if (parsing) {
        item(key = "parsing", contentType = "parsing") {
            SectionSlice(first = !headed, last = true, gap = headed) {
                LoadingIndicator(
                    color = AyWaBayanThemeTokens.colors.tint,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp),
                )
            }
        }
    } else if (parts.isEmpty()) {
        item(key = "missing", contentType = "missing") {
            SectionSlice(first = !headed, last = true, gap = headed) {
                Text(
                    text = stringResource(Res.string.study_tafsir_missing),
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                )
            }
        }
    }
    itemsIndexed(
        parts,
        key = { _, part -> part.key },
        contentType = { _, part -> part::class },
    ) { index, part ->
        val first = !headed && index == 0
        SectionSlice(first, last = index == parts.lastIndex, gap = headed && index == 0) {
            // Each part can be selected and copied on its own; the parts of one tafsir are separate items, and a
            // selection cannot run across items of a lazy list. «نسخ النص» copies the whole of it.
            SelectionContainer { AnnotatedStudyPart(part, styles, annotator.entries[entryKey], annotator) }
        }
    }
}

/**
 * The top of a section's card: the author's name, then the [target]'s marks and copy on the left, and the
 * reader's note on it under them.
 */
@Composable
private fun ColumnScope.SectionHeader(
    author: String?,
    target: TafsirTarget?,
) {
    // Read once for the buttons and the note.
    val marks = target?.let { rememberSavedMarks(it.key, it.source) }
    val bookmark = target?.let { rememberBookmarkOn(it.key, it.source) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = author.orEmpty(),
            fontSize = 13.sp,
            color = AyWaBayanThemeTokens.colors.secondaryText,
            modifier = Modifier.weight(1f),
        )
        // Pulled out to the card's edge, so the icons line up with its text rather than with their touch targets.
        if (target != null) TafsirMarkButtons(target, marks, bookmark, Modifier.offset(x = 12.dp))
    }
    if (target != null) TafsirNote(target, marks, Modifier.padding(top = 8.dp))
}

/** A saved mark opened its tafsir, which is no longer on the device: the way to download it again. */
@Composable
private fun MissingSourceCard(
    title: String,
    onOpenManager: () -> Unit,
) {
    GroupedCard {
        IssueRow(
            text = stringResource(Res.string.tafsir_mark_not_installed, title),
            action = stringResource(Res.string.tafsir_mark_download),
            onAction = onOpenManager,
        )
    }
}

/**
 * A slice of a section's card ([CardSlice]), 16 dp under the tabs when it is the [first]; with [gap], the
 * 12 dp that separates the text from the author's name above it.
 */
@Composable
private fun SectionSlice(
    first: Boolean,
    last: Boolean,
    gap: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    CardSlice(
        first = first,
        last = last,
        color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
        modifier = Modifier.padding(horizontal = 16.dp).padding(top = if (first) 16.dp else 0.dp),
    ) {
        if (gap) Spacer(Modifier.height(12.dp))
        content()
    }
}

/**
 * One line per downloaded book that could not be read, each with what the reader can do about it: try again
 * when the read may work next time, manage the downloads when the file has to be downloaded again.
 */
@Composable
private fun IssuesCard(
    issues: List<TafsirIssue>,
    onRetry: () -> Unit,
    onOpenManager: () -> Unit,
) {
    GroupedCard {
        issues.forEachIndexed { index, issue ->
            if (index > 0) CardDivider()
            val book = issue.book.nameArabic
            if (issue.damaged) {
                IssueRow(
                    text = stringResource(Res.string.study_tafsir_issue_damaged, book),
                    action = stringResource(Res.string.study_tafsir_issue_manage),
                    onAction = onOpenManager,
                )
            } else {
                IssueRow(
                    text = stringResource(Res.string.study_tafsir_issue_unreadable, book),
                    action = stringResource(Res.string.study_tafsir_issue_retry),
                    onAction = onRetry,
                )
            }
        }
    }
}

/** What is wrong with a book, and the button that does something about it. */
@Composable
private fun IssueRow(
    text: String,
    action: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            color = AyWaBayanThemeTokens.colors.secondaryText,
            modifier = Modifier.weight(1f),
        )
        TextButton(shapes = ButtonDefaults.shapes(), onClick = onAction) {
            Text(action, color = AyWaBayanThemeTokens.colors.tint)
        }
    }
}

@Composable
private fun SectionTabs(
    state: TafsirUiState.Loaded,
    onSelect: (String) -> Unit,
) {
    StudyTabRow(
        titles = state.sections.map { it.source.title() },
        selectedIndex = state.sections.indexOfFirst { it.source.id == state.selected },
        onSelect = { onSelect(state.sections[it].source.id) },
    )
}
