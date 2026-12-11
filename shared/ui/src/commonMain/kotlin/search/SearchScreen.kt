package com.haithamassoli.aywabayan.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.FadingText
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.search_clear
import com.haithamassoli.aywabayan.ui.resources.search_failed
import com.haithamassoli.aywabayan.ui.resources.search_hint
import com.haithamassoli.aywabayan.ui.resources.search_no_results
import com.haithamassoli.aywabayan.ui.resources.search_section
import com.haithamassoli.aywabayan.ui.resources.search_section_ayahs
import com.haithamassoli.aywabayan.ui.resources.search_section_juz
import com.haithamassoli.aywabayan.ui.resources.search_section_pages
import com.haithamassoli.aywabayan.ui.resources.search_section_quarters
import com.haithamassoli.aywabayan.ui.resources.search_section_surahs
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * The reader's search, laid over the whole reader like Ayah's expanded `SearchView` (`menu/main.xml`,
 * `SearchResultsView`): the top bar turns into the search field with a back arrow, and the results fill the rest
 * of the screen. Until something is typed, the page stays visible under the dialog scrim. A row is Ayah's
 * `index_simple_row_item`: a bold title and the page on one line, the Quran text under them in the Hafs font.
 */

private val BarHeight = 56.dp

/**
 * Whether the search in this state hides the whole page under it. Everything but the scrim of [SearchUiState.Idle]
 * is drawn on opaque backgrounds that fill the screen, the field's bar included, in every theme.
 */
internal val SearchUiState.coversPage: Boolean
    get() = this != SearchUiState.Idle

/**
 * The search over the reader: field on top, results under it.
 *
 * @param state [viewModel]'s state, collected by the caller, which also reads it to know when the search covers
 *   the page ([coversPage]); read through a lambda so that only the search recomposes when it changes.
 * @param onClose the back arrow, the system back gesture (handled by the caller) and a tap on the scrim.
 * @param onOpen a result was chosen: the caller closes the search and opens its page.
 */
@Composable
internal fun ReaderSearch(
    viewModel: SearchViewModel,
    state: () -> SearchUiState,
    onClose: () -> Unit,
    onOpen: (SearchHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The field keeps its own text once shown; this only seeds it with the last query when the search reopens.
    val query by viewModel.query.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.prepare() }

    // Touches end here: under the search the page would turn, toggle the bars or open a sheet.
    Column(modifier.fillMaxSize().consumeTouches()) {
        SearchField(
            initialQuery = query,
            onQueryChange = viewModel::onQueryChange,
            onClose = onClose,
            onSubmit = {
                // «أدخل رقم صفحة»: a page number and the keyboard's search key go straight to that page.
                viewModel.submittedPage()?.let { onOpen(SearchHit.Page(it, surahNames = emptyList())) }
            },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val current = state()) {
                SearchUiState.Idle -> {
                    Scrim(onClose)
                }

                SearchUiState.Loading -> {
                    Message { CircularProgressIndicator(color = AyWaBayanThemeTokens.colors.tint) }
                }

                SearchUiState.Failed -> {
                    Message { MessageText(stringResource(Res.string.search_failed)) }
                }

                is SearchUiState.Results -> {
                    if (current.sections.isEmpty()) {
                        Message { MessageText(stringResource(Res.string.search_no_results)) }
                    } else {
                        ResultList(current.sections, onOpen)
                    }
                }
            }
        }
    }
}

/**
 * The top bar in search mode: back arrow on the right, the field, and a clear button on the left once something
 * is typed. The keyboard opens with it.
 */
@Composable
private fun SearchField(
    initialQuery: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onSubmit: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val field = rememberTextFieldState(initialQuery)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(onQueryChange) }
    LaunchedEffect(focus) { focus.requestFocus() }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.quranBars)
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(BarHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(BarHeight), contentAlignment = Alignment.Center) {
            BackButton(onClick = onClose, tint = colors.tint)
        }
        val hint = stringResource(Res.string.search_hint)
        BasicTextField(
            state = field,
            modifier =
                Modifier
                    .weight(1f)
                    .focusRequester(focus)
                    .semantics { contentDescription = hint },
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle =
                TextStyle(
                    color = colors.text,
                    fontSize = 18.sp,
                    // BasicTextField does not read the theme's text style: a surah searched by its Latin name
                    // gets its own direction (docs/rtl.md), and the text stays at the right edge, by the arrow.
                    textDirection = TextDirection.Content,
                    textAlign = TextAlign.Right,
                ),
            cursorBrush = SolidColor(colors.tint),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = {
                keyboard?.hide()
                onSubmit()
            },
            decorator = { input -> FieldDecoration(hint.takeIf { field.text.isEmpty() }, input) },
        )
        Box(Modifier.width(BarHeight), contentAlignment = Alignment.Center) {
            if (field.text.isNotEmpty()) {
                ClearButton(onClick = {
                    field.setTextAndPlaceCursorAtEnd("")
                    focus.requestFocus()
                })
            }
        }
    }
}

@Composable
private fun ClearButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            painter = painterResource(Res.drawable.ic_study_close),
            contentDescription = stringResource(Res.string.search_clear),
            tint = AyWaBayanThemeTokens.colors.secondaryText,
        )
    }
}

/** The hint under the input while the field is empty; the input is as wide as the field (see [SearchField]). */
@Composable
private fun FieldDecoration(
    hint: String?,
    input: @Composable () -> Unit,
) {
    // The input is as wide as the field, so that its right alignment puts the text by the arrow.
    Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) {
        if (hint != null) {
            Text(
                text = hint,
                color = AyWaBayanThemeTokens.colors.searchHint,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        input()
    }
}

/** Ayah's `dialog_background` over the page while nothing is typed; a tap closes the search. */
@Composable
private fun Scrim(onClose: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(AyWaBayanThemeTokens.colors.dialogScrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose,
            ),
    )
}

@Composable
private fun Message(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.groupedBackground).padding(24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        content()
    }
}

@Composable
private fun MessageText(text: String) {
    Text(text = text, color = AyWaBayanThemeTokens.colors.tertiaryText, fontSize = 15.sp, textAlign = TextAlign.Center)
}

/** Consumes every touch that reaches it, after its children had theirs. */
private fun Modifier.consumeTouches(): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent().changes.forEach { it.consume() }
        }
    }
