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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.study.TafsirIssue
import com.haithamassoli.aywabayan.ui.annotations.AnnotatedStudyPart
import com.haithamassoli.aywabayan.ui.annotations.AnnotationSheets
import com.haithamassoli.aywabayan.ui.annotations.AnnotationToolbar
import com.haithamassoli.aywabayan.ui.annotations.EntryKey
import com.haithamassoli.aywabayan.ui.annotations.TafsirAnnotator
import com.haithamassoli.aywabayan.ui.annotations.annotationToolbarRoom
import com.haithamassoli.aywabayan.ui.annotations.detectTapsOutside
import com.haithamassoli.aywabayan.ui.annotations.selected
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.CardSlice
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_irab
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_issue_damaged
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_issue_manage
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_issue_retry
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_issue_unreadable
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_button
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_missing
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_nozool
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_title
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_unavailable
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_download
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_not_installed
import com.haithamassoli.aywabayan.ui.saved.rememberSavedMarks
import com.haithamassoli.aywabayan.ui.study.AyahCard
import com.haithamassoli.aywabayan.ui.study.StudyCardPart
import com.haithamassoli.aywabayan.ui.study.StudyTabRow
import com.haithamassoli.aywabayan.ui.study.StudyTextStyles
import com.haithamassoli.aywabayan.ui.study.cardParts
import com.haithamassoli.aywabayan.ui.study.rememberStudyTextStyles
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The tafsir screen in the Ayah style: a `quranBars` top bar, the ayah in a card, the sections as scrolling tabs
 * pinned under the bar while the text scrolls, and the selected text in a card. Downloaded books that could not
 * be read are named in a card above the tabs, with [onRetry] for a failed read and [onOpenManager] for a damaged
 * file. The reader highlights and annotates the text as in the tafsir mode ([AnnotatedStudyPart]).
 *
 * @param focus the annotation the screen was opened on (from the collection) and the source it is on: once that
 *   source's text is laid out, the list scrolls to the passage and flashes it, once.
 */
@Composable
internal fun TafsirContent(
    ayah: AyahKey,
    state: TafsirUiState,
    onSelect: (TafsirSectionKey) -> Unit,
    onBack: () -> Unit,
    onOpenManager: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    focus: AnnotationFocus? = null,
) {
    val colors = AyWaBayanThemeTokens.colors
    Scaffold(
        modifier = modifier,
        containerColor = colors.groupedBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(Res.string.study_tafsir_title, ayah.arabicReference()),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = colors.text,
                    )
                },
                navigationIcon = {
                    CompositionLocalProvider(LocalContentColor provides colors.tint) { BackButton(onClick = onBack) }
                },
                actions = {
                    CompositionLocalProvider(LocalContentColor provides colors.tint) {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = onOpenManager) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_add),
                                contentDescription = stringResource(Res.string.study_tafsir_manager_button),
                                tint = colors.tint,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.quranBars),
            )
        },
    ) { padding ->
        when (state) {
            TafsirUiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    LoadingIndicator(color = colors.tint)
                }
            }

            TafsirUiState.Unavailable -> {
                Text(
                    text = stringResource(Res.string.study_tafsir_unavailable),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(padding).padding(24.dp),
                )
            }

            is TafsirUiState.Loaded -> {
                val titles = rememberTafsirTitles()
                TafsirBody(ayah, state, onSelect, padding, focus) {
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
    onSelect: (TafsirSectionKey) -> Unit,
    padding: PaddingValues,
    focus: AnnotationFocus?,
    issues: @Composable () -> Unit,
) {
    val section = state.selectedSection
    // The parts are parsed already (TafsirUiState.Loaded.document); this only lists them.
    val parts = remember(state.document) { state.document?.cardParts().orEmpty() }
    val author = (section as? TafsirSection.Book)?.book?.authorArabic
    val styles = rememberStudyTextStyles()
    val sectionTitle = section.title()
    // Only a text can be marked or copied: a book without an entry for the ayah has nothing to keep.
    val target =
        section.text?.let { text -> TafsirTarget(ayah, section.sourceId, sectionTitle, text, state.ayahText) }
    val headed = author != null || target != null
    val entryKey = EntryKey(ayah, section.sourceId)
    val annotator = rememberSectionAnnotator(entryKey, state)
    val listState = rememberLazyListState()
    // The items before the text's first part: the ayah, the issues, the tabs, the author's slice.
    val beforeParts =
        listOf(state.ayahText != null, state.issues.isNotEmpty() || state.missingSource != null, true, headed)
            .count { it }
    if (focus != null && focus.entry == entryKey) RevealFocus(focus, annotator, listState, beforeParts)
    val toolbarBottom = padding.calculateBottomPadding() + 24.dp
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            // Padding the list itself, not its content, keeps the pinned tab row below the top bar instead of under it.
            // Taps on the list, not on the toolbar, close the selection: its buttons act on it. The list fills the screen,
            // so a tap under a short text is on it too.
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    .padding(bottom = annotationToolbarRoom(annotator, toolbarBottom))
                    .detectTapsOutside(annotator::tapInList),
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 16.dp),
        ) {
            // The 16 dp between items is padding on the items, not the list's spacing, which would also open gaps
            // between the slices of the text's card.
            state.ayahText?.let { text ->
                item(key = "ayah", contentType = "ayah") {
                    AyahCard(text, ayah, Modifier.padding(top = 16.dp, bottom = 16.dp))
                }
            }
            if (state.issues.isNotEmpty() || state.missingSource != null) {
                item(key = "issues", contentType = "issues") { Box(Modifier.padding(bottom = 16.dp)) { issues() } }
            }
            stickyHeader(key = "tabs", contentType = "tabs") { SectionTabs(state, onSelect) }
            // The selected text's card, cut into one item per part so a long tafsir is laid out a part at a time.
            val selected = state.selected.toString()
            if (headed) {
                item(key = "$selected:author", contentType = "author") {
                    // Never the last slice: the text, its spinner or the missing-text notice always follows it.
                    SectionSlice(first = true, last = false) {
                        SectionHeader(author, target)
                    }
                }
            }
            sectionText(state, parts, styles, headed, annotator, entryKey)
        }
        AnnotationToolbar(
            annotator,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = toolbarBottom)
                .padding(horizontal = 16.dp),
        )
    }
    AnnotationSheets(annotator)
}

/** The selected section's text, a card slice per part, or the spinner or the notice that stands in for it. */
private fun LazyListScope.sectionText(
    state: TafsirUiState.Loaded,
    parts: List<StudyCardPart>,
    styles: StudyTextStyles,
    headed: Boolean,
    annotator: TafsirAnnotator,
    entryKey: EntryKey,
) {
    val selected = state.selected.toString()
    // A text the view model is still parsing: its card shows a spinner until then.
    val parsing = state.selectedSection.text != null && state.document == null
    if (parsing) {
        item(key = "$selected:parsing", contentType = "parsing") {
            SectionSlice(first = !headed, last = true, gap = headed) {
                LoadingIndicator(
                    color = AyWaBayanThemeTokens.colors.tint,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp),
                )
            }
        }
    } else if (parts.isEmpty()) {
        item(key = "$selected:missing", contentType = "missing") {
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
        key = { _, part -> "$selected:${part.key}" },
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
 * The top of the selected section's card: the author's name, then the [target]'s marks and copy on the left, and the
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
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.tafsir_mark_not_installed, title),
                fontSize = 14.sp,
                color = AyWaBayanThemeTokens.colors.secondaryText,
                modifier = Modifier.weight(1f),
            )
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onOpenManager) {
                Text(stringResource(Res.string.tafsir_mark_download), color = AyWaBayanThemeTokens.colors.tint)
            }
        }
    }
}

/**
 * A slice of the selected section's card ([CardSlice]), 16 dp under the tabs when it is the [first]; with [gap], the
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
    val colors = AyWaBayanThemeTokens.colors
    GroupedCard {
        issues.forEachIndexed { index, issue ->
            if (index > 0) CardDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val message =
                    when {
                        issue.damaged -> Res.string.study_tafsir_issue_damaged
                        else -> Res.string.study_tafsir_issue_unreadable
                    }
                Text(
                    text = stringResource(message, issue.book.nameArabic),
                    fontSize = 14.sp,
                    color = colors.secondaryText,
                    modifier = Modifier.weight(1f),
                )
                TextButton(shapes = ButtonDefaults.shapes(), onClick = if (issue.damaged) onOpenManager else onRetry) {
                    val action =
                        if (issue.damaged) Res.string.study_tafsir_issue_manage else Res.string.study_tafsir_issue_retry
                    Text(stringResource(action), color = colors.tint)
                }
            }
        }
    }
}

@Composable
private fun SectionTabs(
    state: TafsirUiState.Loaded,
    onSelect: (TafsirSectionKey) -> Unit,
) {
    StudyTabRow(
        titles = state.sections.map { it.title() },
        selectedIndex = state.sections.indexOfFirst { it.key == state.selected },
        onSelect = { onSelect(state.sections[it].key) },
    )
}

@Composable
private fun TafsirSection.title(): String =
    when (this) {
        is TafsirSection.Book -> book.nameArabic
        is TafsirSection.Irab -> stringResource(Res.string.study_tafsir_irab)
        is TafsirSection.Nozool -> stringResource(Res.string.study_tafsir_nozool)
    }
