package com.haithamassoli.aywabayan.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.search_clear
import com.haithamassoli.aywabayan.ui.resources.search_failed
import com.haithamassoli.aywabayan.ui.resources.search_hint
import com.haithamassoli.aywabayan.ui.resources.search_no_results
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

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

    // Touches end here: under the search the page would turn, toggle the bars or open a sheet.
    Column(modifier.fillMaxSize().consumeTouches()) {
        val current = state()
        SearchField(
            hasResults = current is SearchUiState.Results && current.sections.isNotEmpty(),
            initialQuery = query,
            onQueryChange = viewModel::onQueryChange,
            onClose = onClose,
            onSubmit = {
                // «أدخل رقم صفحة»: a page number and the keyboard's search key go straight to that page.
                viewModel.submittedPage()?.let { onOpen(SearchHit.Page(it, surahNames = emptyList())) }
            },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (current) {
                SearchUiState.Idle -> {
                    Scrim(onClose)
                }

                SearchUiState.Loading -> {
                    Message { LoadingIndicator() }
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
    hasResults: Boolean,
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

    val hint = stringResource(Res.string.search_hint)
    val motion = MaterialTheme.motionScheme
    val scheme = MaterialTheme.colorScheme
    // The reader controls expansion so an empty query can still reveal the page under the scrim.
    SearchBarDefaults.InputField(
        textFieldState = field,
        searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded),
        onSearch = {
            keyboard?.hide()
            onSubmit()
        },
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.groupedBackground)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .focusRequester(focus)
                .semantics {
                    contentDescription = hint
                    // The field is always expanded, even before it has suggestions to announce.
                    if (!hasResults) stateDescription = ""
                },
        textStyle = MaterialTheme.typography.bodyLarge,
        colors =
            SearchBarDefaults.inputFieldColors(
                focusedPlaceholderColor = scheme.onSurface.copy(alpha = 0.76f),
                unfocusedPlaceholderColor = scheme.onSurface.copy(alpha = 0.76f),
                focusedContainerColor = scheme.surfaceContainerLowest,
                unfocusedContainerColor = scheme.surfaceContainerLowest,
            ),
        // The editable field already announces this label, including after the placeholder disappears.
        placeholder = { Text(hint, Modifier.clearAndSetSemantics {}, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { BackButton(onClick = onClose, tint = colors.tint) },
        trailingIcon = {
            AnimatedVisibility(
                visible = field.text.isNotEmpty(),
                enter = scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                ClearButton(onClick = {
                    field.setTextAndPlaceCursorAtEnd("")
                    focus.requestFocus()
                })
            }
        },
    )
}

@Composable
private fun ClearButton(onClick: () -> Unit) {
    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onClick) {
        Icon(
            painter = painterResource(Res.drawable.ic_study_close),
            contentDescription = stringResource(Res.string.search_clear),
            tint = MaterialTheme.colorScheme.onSurface,
        )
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
    Text(text = text, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
}

/** Consumes every touch that reaches it, after its children had theirs. */
private fun Modifier.consumeTouches(): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent().changes.forEach { it.consume() }
        }
    }
