package com.haithamassoli.aywabayan.ui.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.ListSearchField
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_recitations
import com.haithamassoli.aywabayan.ui.resources.downloads_search_recitations
import com.haithamassoli.aywabayan.ui.resources.downloads_search_tafsirs
import com.haithamassoli.aywabayan.ui.resources.downloads_tafsirs
import com.haithamassoli.aywabayan.ui.resources.downloads_title
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirManagerMessage
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirManagerViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.text
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * «إدارة التنزيلات»: everything the app can keep for use without a connection, in one place. A card says how much
 * the downloads take, split between recitations and tafsirs; two connected tabs choose which kind the list shows.
 * The list puts what is on the device first, with its real size and its actions (stop a running download, resume a
 * paused one, delete), then what can still be downloaded, with its approximate size. Every deletion asks first.
 *
 * The recitations come from the app's listening controller and the tafsirs from the tafsir manager's view model,
 * so a download started here also runs in the listening sheet and the tafsir manager, and the other way round.
 *
 * Upright, the card, the tabs, the search and the list scroll together. On a phone on its side and a window with
 * two panes, the card, the tabs and the search stay in the right pane, where a right-to-left reader starts, and the
 * list scrolls in the left one; on a folding phone the panes meet at the fold.
 */
@Composable
internal fun DownloadsScreen(
    onBack: () -> Unit,
    initialTab: DownloadsTab = DownloadsTab.RECITATIONS,
) {
    val recitations = koinViewModel<DownloadsViewModel>()
    val tafsirs = koinViewModel<TafsirManagerViewModel>()
    val reciters by recitations.reciters.collectAsStateWithLifecycle()
    val tafsirState by tafsirs.state.collectAsStateWithLifecycle()
    val tafsirBytes by recitations.tafsirBytes.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var removal by remember { mutableStateOf<Removal?>(null) }
    val snackbar = remember { SnackbarHostState() }
    TafsirMessages(tafsirState.message, tafsirs::messageShown, snackbar)

    val downloads = Downloads(reciters, tafsirState.items, tafsirBytes)
    val actions =
        DownloadActions(
            downloadReciter = recitations::download,
            cancelReciter = recitations::cancel,
            removeReciter = { removal = Removal.Reciter(it) },
            downloadTafsir = tafsirs::download,
            removeTafsir = { removal = Removal.Tafsir(it) },
            removeAll = { removal = Removal.All(tab) },
        )
    DownloadsScaffold(onBack, snackbar) { modifier, bottom ->
        DownloadsContent(downloads, tab, { tab = it }, actions, bottom, modifier)
    }

    removal?.let { asked ->
        RemovalDialog(asked, downloads.freed, asked.pending(reciters, tafsirState.items), { removal = null }) {
            removal = null
            when (asked) {
                is Removal.Reciter -> recitations.remove(asked.reciter)
                is Removal.Tafsir -> tafsirs.delete(asked.tafsir.slug)
                is Removal.All -> downloads.removeAll(asked.tab, recitations, tafsirs)
            }
        }
    }
}

/** Why a tafsir could not be downloaded or deleted, once, in the screen's snackbar. */
@Composable
private fun TafsirMessages(
    message: TafsirManagerMessage?,
    onConsume: () -> Unit,
    snackbar: SnackbarHostState,
) {
    val text = message?.let { stringResource(it.text) }
    val consume by rememberUpdatedState(onConsume)
    LaunchedEffect(text) {
        if (text == null) return@LaunchedEffect
        // Cleared once the snackbar is gone: clearing it first would restart this effect and dismiss it.
        snackbar.showSnackbar(text)
        consume()
    }
}

@Composable
private fun DownloadsScaffold(
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    content: @Composable (modifier: Modifier, bottom: Dp) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Scaffold(
        containerColor = colors.groupedBackground,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(Res.string.downloads_title),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                },
                navigationIcon = { BackButton(onClick = onBack, tint = colors.tint) },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.groupedBackground,
                        titleContentColor = colors.textLegacy,
                    ),
            )
        },
    ) { padding ->
        content(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()), padding.calculateBottomPadding())
    }
}

/** The card, the tabs, the search and the list, laid out for the window. */
@Composable
private fun DownloadsContent(
    downloads: Downloads,
    tab: DownloadsTab,
    onTab: (DownloadsTab) -> Unit,
    actions: DownloadActions,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    // One search for each tab, each kept while the other is shown.
    val reciterQuery = rememberTextFieldState()
    val tafsirQuery = rememberTextFieldState()
    val query = if (tab == DownloadsTab.RECITATIONS) reciterQuery else tafsirQuery
    val header: @Composable () -> Unit = { DownloadsHeader(downloads.usage, tab, onTab, query) }
    val list: LazyListScope.() -> Unit = {
        val typed = query.text.toString()
        when (tab) {
            DownloadsTab.RECITATIONS -> {
                reciterItems(filterReciters(downloads.reciters, typed), searching = typed.isNotBlank(), actions)
            }

            DownloadsTab.TAFSIRS -> {
                tafsirItems(filterTafsirs(downloads.tafsirs, typed), downloads::bytes, typed.isNotBlank(), actions)
            }
        }
    }
    val bottom = bottomInset + 24.dp
    val shape = LocalWindowShape.current
    if (shape.sideways || shape.twoPanes) {
        // Each tab keeps its own place, and a new search starts at its first result: one shared position would
        // open the shorter list of books near its end, past the ones on the device.
        val reciterList = rememberLazyListState()
        val tafsirList = rememberLazyListState()
        val listState = if (tab == DownloadsTab.RECITATIONS) reciterList else tafsirList
        LaunchedEffect(listState, query) {
            // Requested rather than awaited: a scroll by the reader would cancel a suspended one, and end the collection.
            snapshotFlow { query.text.toString() }.drop(1).collect { listState.requestScrollToItem(0) }
        }
        SidePanes(shape, header, PaneList(listState, list), bottom, modifier)
    } else {
        // Upright the tabs and the search are part of the list, so one position fits both tabs.
        Box(
            modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                Modifier.widthIn(max = MAX_WIDTH).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottom),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                item(key = "header") {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { header() }
                }
                list()
            }
        }
    }
}

@Composable
private fun DownloadsHeader(
    usage: DownloadsUsage,
    tab: DownloadsTab,
    onTab: (DownloadsTab) -> Unit,
    query: TextFieldState,
) {
    UsageCard(usage)
    ConnectedChoices(
        labels =
            listOf(
                stringResource(Res.string.downloads_recitations),
                stringResource(Res.string.downloads_tafsirs),
            ),
        selectedIndex = tab.ordinal,
        onSelect = { onTab(DownloadsTab.entries[it]) },
        modifier = Modifier.fillMaxWidth(),
    )
    val label =
        stringResource(
            when (tab) {
                DownloadsTab.RECITATIONS -> Res.string.downloads_search_recitations
                DownloadsTab.TAFSIRS -> Res.string.downloads_search_tafsirs
            },
        )
    ListSearchField(query, label, label)
}

/** The left pane's list and where it is scrolled to. */
private class PaneList(
    val state: LazyListState,
    val content: LazyListScope.() -> Unit,
)

/**
 * The card, the tabs and the search in the right pane, the list in the left one. A folding phone splits at its
 * fold; any other window gives the list the larger part, as it holds the rows. The side insets (a camera cutout,
 * the navigation bar of a phone on its side) pad each pane's outer edge, which leaves the fold where it is.
 */
@Composable
private fun SidePanes(
    shape: WindowShape,
    header: @Composable () -> Unit,
    list: PaneList,
    bottom: Dp,
    modifier: Modifier = Modifier,
) {
    val panes = shape.panes?.takeIf { it.onFold }
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    val direction = LocalLayoutDirection.current
    Row(modifier) {
        // Laid out right to left: the first child is the right pane.
        val start =
            if (panes != null) {
                Modifier.width(shape.size.width - panes.rightStart)
            } else {
                Modifier.weight(HEADER_SHARE)
            }
        Column(
            start
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .absolutePadding(
                    left = PANE_GAP,
                    right = 16.dp + sides.calculateRightPadding(direction),
                    top = 8.dp,
                    bottom = bottom,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            header()
        }
        if (panes != null) Spacer(Modifier.width(panes.rightStart - panes.leftEnd))
        LazyColumn(
            // Beside a pane of fixed width the list takes the rest; otherwise its share of the window.
            Modifier.weight(if (panes != null) 1f else 1f - HEADER_SHARE).fillMaxHeight(),
            state = list.state,
            contentPadding =
                PaddingValues.Absolute(
                    left = 16.dp + sides.calculateLeftPadding(direction),
                    right = PANE_GAP,
                    top = 8.dp,
                    bottom = bottom,
                ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            content = list.content,
        )
    }
}

/** The right pane's part of a window without a fold: the card and the tabs need less room than the rows. */
private const val HEADER_SHARE = 0.4f

private val PANE_GAP = 12.dp

/** As Settings' single list: rows wider than this put their buttons too far from their names. */
private val MAX_WIDTH = 640.dp
