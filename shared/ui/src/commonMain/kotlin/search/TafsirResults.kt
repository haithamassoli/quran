package com.haithamassoli.aywabayan.ui.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirMatch
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.search_also_searched
import com.haithamassoli.aywabayan.ui.resources.search_did_you_mean
import com.haithamassoli.aywabayan.ui.resources.search_none_anywhere
import com.haithamassoli.aywabayan.ui.resources.search_not_prepared
import com.haithamassoli.aywabayan.ui.resources.search_own_words
import com.haithamassoli.aywabayan.ui.resources.search_own_words_only
import com.haithamassoli.aywabayan.ui.resources.search_preparing_few
import com.haithamassoli.aywabayan.ui.resources.search_preparing_many
import com.haithamassoli.aywabayan.ui.resources.search_preparing_one
import com.haithamassoli.aywabayan.ui.resources.search_preparing_two
import com.haithamassoli.aywabayan.ui.resources.search_section_tafsirs
import com.haithamassoli.aywabayan.ui.resources.search_tafsirs_failed
import com.haithamassoli.aywabayan.ui.resources.search_tafsirs_none
import com.haithamassoli.aywabayan.ui.resources.search_tafsirs_none_chosen
import com.haithamassoli.aywabayan.ui.resources.search_widen
import com.haithamassoli.aywabayan.ui.study.StudyLoading
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// What the search finds in the tafsirs, among the results (SearchResults.kt): subjects of the Quran, each opening in
// place to its ayahs, and ayahs with the line of a tafsir that matched. It shows places in books, in their words, never
// an answer of its own (docs/internals/tafsir-search.md).

/** «في التفاسير» among the other groups: the first places found, with the way to all of them ([onShowAll]). */
internal fun LazyListScope.tafsirsInShort(
    tafsirs: TafsirsFound,
    foundElsewhere: Boolean,
    search: TafsirSearch,
    actions: ResultActions,
    onShowAll: () -> Unit,
) {
    // Beside other results, books with nothing to add take no room; a book on its way still says so.
    if (!tafsirs.searched || (foundElsewhere && tafsirs.addNothing)) return
    item(key = "header-tafsirs", contentType = "header") {
        SectionHeader(stringResource(Res.string.search_section_tafsirs))
    }
    val nowhere = !foundElsewhere && tafsirs.topics.isEmpty()
    places(
        tafsirs,
        search,
        actions,
        none = if (nowhere) Res.string.search_none_anywhere else Res.string.search_tafsirs_none,
    ) { found ->
        matches(found.matches.take(SHORT_MATCHES), actions.destinations.match)
        if (found.total > SHORT_MATCHES) showAll(SearchSectionKind.TAFSIRS, onShowAll)
    }
}

/** «في التفاسير» alone: its filters, then every place found, a page at a time as the list is scrolled. */
internal fun LazyListScope.tafsirsInFull(
    tafsirs: TafsirsFound,
    search: TafsirSearch,
    actions: ResultActions,
) {
    item(key = "filters", contentType = "filters") {
        TafsirFilterChips(
            tafsirs.books.all,
            tafsirs.surahs,
            tafsirs.filters,
            search::onFilters,
            actions.destinations.manager,
        )
    }
    places(
        tafsirs,
        search,
        actions,
        none = if (tafsirs.filters.any) Res.string.search_tafsirs_none_chosen else Res.string.search_tafsirs_none,
    ) { found ->
        matches(found.matches, actions.destinations.match)
        if (found.matches.size < found.total) {
            item(key = "more", contentType = "more") {
                // Composed when the end of the list comes near, which asks for the next ones.
                LaunchedEffect(found.read) { search.showMore(found.read) }
                Loading()
            }
        }
    }
}

/**
 * What was searched besides the reader's words, the places found ([rows]) or the line that says there are [none], and the
 * books missing from them.
 */
private fun LazyListScope.places(
    tafsirs: TafsirsFound,
    search: TafsirSearch,
    actions: ResultActions,
    none: StringResource,
    rows: LazyListScope.(TafsirSearchUiState.Found) -> Unit,
) {
    when (val state = tafsirs.state) {
        TafsirSearchUiState.Idle -> {}

        is TafsirSearchUiState.Loading -> {
            if (tafsirs.booksInPlace) item(key = "tafsirs-loading") { Loading() }
        }

        TafsirSearchUiState.Failed -> {
            item(key = "tafsirs-failed") { ResultMessage(stringResource(Res.string.search_tafsirs_failed)) }
        }

        is TafsirSearchUiState.Found -> {
            item(key = "words", contentType = "words") { SearchedWords(state, actions.search, search::onWiden) }
            rows(state)
            if (state.matches.isEmpty() && !tafsirs.onTheWay) {
                item(key = "tafsirs-none") { ResultMessage(stringResource(none)) }
            }
        }
    }
    if (!tafsirs.booksInPlace) {
        item(key = "tafsirs-copied") { StudyLoading(Modifier.fillMaxWidth().padding(vertical = 16.dp)) }
    }
    val books = tafsirs.books
    if (books.preparing > 0) item(key = "preparing") { Preparing(books.preparing) }
    if (books.failed.isNotEmpty()) {
        item(key = "not-prepared") {
            Notice(
                stringResource(Res.string.search_not_prepared, books.failed.joinToString("، ") { it.nameArabic }),
            )
        }
    }
}

private fun LazyListScope.matches(
    matches: List<TafsirMatch>,
    onOpen: (TafsirMatch) -> Unit,
) {
    itemsIndexed(
        matches,
        key = { _, match -> "match-${match.ayah}" },
        contentType = { _, _ -> "match" },
    ) { index, match ->
        ResultRow(index, matches.size, onClick = { onOpen(match) }) { MatchRow(match) }
    }
}

@Composable
private fun Loading() {
    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        LoadingIndicator()
    }
}

/** The words searched besides the reader's own, with the way to search without them and back, and «هل تقصد؟». */
@Composable
private fun SearchedWords(
    found: TafsirSearchUiState.Found,
    onSearch: (String) -> Unit,
    onWiden: (query: String, widened: Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        found.suggestion?.let { suggestion ->
            LineButton(stringResource(Res.string.search_did_you_mean, suggestion)) { onSearch(suggestion) }
        }
        if (found.alsoSearched.isNotEmpty() || !found.asked.widened) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Notice(
                    if (found.asked.widened) {
                        stringResource(Res.string.search_also_searched, found.alsoSearched.joinToString("، "))
                    } else {
                        stringResource(Res.string.search_own_words_only)
                    },
                    Modifier.weight(1f),
                )
                LineButton(
                    stringResource(if (found.asked.widened) Res.string.search_own_words else Res.string.search_widen),
                ) {
                    onWiden(found.asked.query, !found.asked.widened)
                }
            }
        }
    }
}

@Composable
private fun LineButton(
    text: String,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(horizontal = 12.dp)) {
        Text(text)
    }
}

@Composable
private fun Notice(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
}

@Composable
private fun Preparing(count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LoadingIndicator(Modifier.size(24.dp))
        Notice(countString(count, PREPARING, count.toArabicIndicDigits()), Modifier.weight(1f))
    }
}

private val PREPARING =
    CountForms(
        one = Res.string.search_preparing_one,
        two = Res.string.search_preparing_two,
        few = Res.string.search_preparing_few,
        many = Res.string.search_preparing_many,
    )

private const val SHORT_MATCHES = 5
