package com.haithamassoli.aywabayan.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scrim
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirMatch
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.BesidePageScrim
import com.haithamassoli.aywabayan.ui.designsystem.edgedBelow
import com.haithamassoli.aywabayan.ui.designsystem.edgedBeside
import com.haithamassoli.aywabayan.ui.designsystem.sideRoom
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.secondaryInk
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.search_clear
import com.haithamassoli.aywabayan.ui.resources.search_close
import com.haithamassoli.aywabayan.ui.resources.search_failed
import com.haithamassoli.aywabayan.ui.resources.search_field
import com.haithamassoli.aywabayan.ui.resources.search_hint
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Whether the search in this state hides the whole page under it, so that the reader can skip drawing the page.
 * Everything but the scrim of [SearchUiState.Idle] is drawn on opaque backgrounds that fill the search's pane, the
 * field's bar included, in every theme; on one pane that pane is the screen. On two panes ([searchPaneWidth]) the
 * search keeps to the right one and the page shows beside it in every state.
 */
internal fun SearchUiState.coversPage(shape: WindowShape): Boolean =
    searchPaneWidth(shape) == null && this != SearchUiState.Idle

/**
 * How wide the search is when it keeps to the right pane of a window of two panes: from the right edge to the
 * spine, or to the right side of the hinge when the fold is a band, so that nothing of it lies on the fold. `null`
 * on one pane, where the search fills the screen as it always has. The reader fills the window edge to edge, so
 * the window's coordinates are the search's.
 */
internal fun searchPaneWidth(shape: WindowShape): Dp? =
    shape.panes?.let { (shape.size.width - it.rightStart).coerceAtLeast(0.dp) }

/** The screens the search in the tafsirs leads to. */
@Immutable
class TafsirSearchDestinations(
    /** The tafsir screen, on what was found. */
    val match: (TafsirMatch) -> Unit,
    /** The screen to download more tafsirs in. */
    val manager: () -> Unit,
)

/**
 * The search over the reader: field on top, results under it. On a phone it fills the screen. On two panes it is a
 * pane on the right half, the drawer's side, and the page in the left half stays in sight under a light scrim:
 * a tap there closes the search, as a tap on the idle scrim does. The page does not take the tap itself, since
 * turning it or opening a sheet under an open search would leave the search hanging over a page it no longer
 * belongs to, and the reader has already taken the page out of the accessibility tree.
 *
 * @param state [viewModel]'s state, collected by the caller, which also reads it to know when the search covers
 *   the page ([coversPage]); read through a lambda so that only the search recomposes when it changes.
 * @param onClose the back arrow, the system back gesture (handled by the caller) and a tap on a scrim.
 * @param onOpen a result was chosen: the caller closes the search and opens its page.
 * @param destinations where a place in a tafsir opens: over the search, which stays for the next one.
 */
@Composable
internal fun ReaderSearch(
    viewModel: SearchViewModel,
    state: () -> SearchUiState,
    onClose: () -> Unit,
    onOpen: (SearchHit) -> Unit,
    destinations: TafsirSearchDestinations,
    modifier: Modifier = Modifier,
) {
    // The field keeps its own text once shown; this only seeds it with the last query when the search reopens.
    val query by viewModel.query.collectAsStateWithLifecycle()
    val paneWidth = searchPaneWidth(LocalWindowShape.current)
    val scope = rememberCoroutineScope()
    // One tree for one pane and two, the pane always in the same place in it: when a folding phone opens or closes
    // under an open search, the field keeps its text, its focus and the results their filter.
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (paneWidth != null) {
            Scrim(
                contentDescription = stringResource(Res.string.search_close),
                modifier = Modifier.align(AbsoluteAlignment.TopLeft).width(maxWidth - paneWidth).fillMaxHeight(),
                color = BesidePageScrim,
                onClick = onClose,
            )
        }
        SearchPane(
            query = query,
            state = state,
            tafsirs = viewModel.tafsirs,
            onQueryChange = viewModel::onQueryChange,
            onSubmit = { scope.launch { viewModel.submitted()?.let(onOpen) } },
            onClose = onClose,
            onOpen = onOpen,
            destinations = destinations,
            sides = if (paneWidth == null) WindowInsetsSides.Horizontal else WindowInsetsSides.Right,
            modifier =
                if (paneWidth == null) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .align(AbsoluteAlignment.TopRight)
                        .width(paneWidth)
                        .fillMaxHeight()
                        .edgedBeside()
                },
        )
    }
}

/**
 * The field and what it found, in the pane the window gives the search.
 *
 * @param sides the sides of the pane that reach the screen's edges, padded for a cutout or a navigation bar there,
 *   as on a phone on its side.
 */
@Composable
private fun SearchPane(
    query: String,
    state: () -> SearchUiState,
    tafsirs: TafsirSearch,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    onOpen: (SearchHit) -> Unit,
    destinations: TafsirSearchDestinations,
    sides: WindowInsetsSides,
    modifier: Modifier = Modifier,
) {
    val edges = WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(sides)
    val background = AyWaBayanThemeTokens.colors.groupedBackground
    // The bar and the results' background go across the pane; the field and the rows keep to the middle of a wide one.
    val shape = LocalWindowShape.current
    val side = sideRoom(searchPaneWidth(shape) ?: shape.size.width)
    val field = rememberTextFieldState(query)

    // Touches end here: under the search the page would turn, toggle the bars or open a sheet, and beside a pane
    // the scrim would close the search.
    Column(modifier.consumeTouches()) {
        val current = state()
        SearchField(
            hasResults = current is SearchUiState.Results && !current.isEmpty,
            field = field,
            edges = edges,
            side = side,
            onQueryChange = onQueryChange,
            onClose = onClose,
            onSubmit = onSubmit,
        )
        val content = Modifier.weight(1f).fillMaxWidth()
        Box(if (current == SearchUiState.Idle) content else content.paneBackground(background, edges)) {
            when (current) {
                SearchUiState.Idle -> {
                    Scrim(
                        contentDescription = stringResource(Res.string.search_close),
                        color = AyWaBayanThemeTokens.colors.dialogScrim,
                        onClick = onClose,
                    )
                }

                SearchUiState.Loading -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.TopCenter) {
                        LoadingIndicator()
                    }
                }

                SearchUiState.Failed -> {
                    ResultMessage(stringResource(Res.string.search_failed))
                }

                is SearchUiState.Results -> {
                    ResultList(
                        current,
                        tafsirs,
                        ResultActions(onOpen, destinations, search = field::setTextAndPlaceCursorAtEnd),
                        side,
                    )
                }
            }
        }
    }
}

/** The results' background reaches the screen's edge under a cutout, and the results keep clear of it. */
private fun Modifier.paneBackground(
    color: Color,
    edges: WindowInsets,
): Modifier = background(color).windowInsetsPadding(edges)

/**
 * The top bar in search mode: back arrow on the right, the field, and a clear button on the left once something
 * is typed. The keyboard opens with it. [edges] are the insets of the screen's sides the bar reaches, [side] the room
 * beside a field in the middle of a wide pane.
 */
@Composable
private fun SearchField(
    field: TextFieldState,
    hasResults: Boolean,
    edges: WindowInsets,
    side: Dp,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onSubmit: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(onQueryChange) }
    // Once: back from a tafsir the results are what the reader came for, not the keyboard over them.
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(focus) {
        if (!focused) focus.requestFocus()
        focused = true
    }

    val hint = stringResource(Res.string.search_hint)
    // The hint names what the field takes and not what it is for, which the eye has from the button that opened it.
    val label = stringResource(Res.string.search_field, hint)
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
                .edgedBelow()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.captionBar))
                .windowInsetsPadding(edges)
                .padding(horizontal = 12.dp + side, vertical = 8.dp)
                .focusRequester(focus)
                .semantics {
                    contentDescription = label
                    // The field is always expanded, even before it has suggestions to announce.
                    if (!hasResults) stateDescription = ""
                },
        textStyle = MaterialTheme.typography.bodyLarge,
        colors =
            SearchBarDefaults.inputFieldColors(
                focusedPlaceholderColor = secondaryInk(),
                unfocusedPlaceholderColor = secondaryInk(),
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

/**
 * Ends every touch that lands on the search, after its children had theirs. Being a pointer input is most of it:
 * the page and the scrim beside the pane are siblings under the search, and a touch goes to the topmost sibling
 * it hits. Consuming the press tells an ancestor's detector that waits for an unconsumed down to leave the touch
 * alone; a drag detector can take a consumed down anyway, which is why the reader also turns off the index
 * drawer's swipe while the search is open.
 *
 * Only the press: a tap on a result or a filter is cancelled once its detector sees a move consumed after it,
 * and a finger often moves a little between down and up, so consuming the moves made results ignore most taps.
 */
private fun Modifier.consumeTouches(): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent().changes.forEach { if (it.changedToDown()) it.consume() }
            }
        }
    }
