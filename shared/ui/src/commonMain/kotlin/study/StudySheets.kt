package com.haithamassoli.aywabayan.ui.study

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.links.LinkMode
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.wird.WirdDoing
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.annotations.EntryKey
import com.haithamassoli.aywabayan.ui.bookmarks.lastUsed
import com.haithamassoli.aywabayan.ui.bookmarks.rememberBookmarkNotice
import com.haithamassoli.aywabayan.ui.designsystem.TextZoom
import com.haithamassoli.aywabayan.ui.designsystem.components.FadingText
import com.haithamassoli.aywabayan.ui.designsystem.components.PinchTip
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetPlace
import com.haithamassoli.aywabayan.ui.designsystem.components.roomAbove
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.rememberCopier
import com.haithamassoli.aywabayan.ui.designsystem.rememberTextSharer
import com.haithamassoli.aywabayan.ui.designsystem.roundColumn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.reader.rendering.AyahSpan
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.study_copied_ayah
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_copied
import com.haithamassoli.aywabayan.ui.similar.rememberSimilarTable
import com.haithamassoli.aywabayan.ui.study.actions.AyahActionsContent
import com.haithamassoli.aywabayan.ui.study.actions.AyahActionsUiState
import com.haithamassoli.aywabayan.ui.study.actions.AyahActionsViewModel
import com.haithamassoli.aywabayan.ui.study.actions.TafsirActionsContent
import com.haithamassoli.aywabayan.ui.study.panel.PANEL_HEIGHT_FRACTION
import com.haithamassoli.aywabayan.ui.study.panel.PanelAyahActions
import com.haithamassoli.aywabayan.ui.study.panel.StudyFocus
import com.haithamassoli.aywabayan.ui.study.panel.StudyPanelContent
import com.haithamassoli.aywabayan.ui.study.panel.StudyPanelViewModel
import com.haithamassoli.aywabayan.ui.study.panel.StudySegment
import com.haithamassoli.aywabayan.ui.study.panel.WordAudioPlayer
import com.haithamassoli.aywabayan.ui.study.panel.createWordAudioPlayer
import com.haithamassoli.aywabayan.ui.study.share.AyahSharePage
import com.haithamassoli.aywabayan.ui.study.share.AyahShareViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.AyahPresses
import com.haithamassoli.aywabayan.ui.study.tafsir.CurrentTextPage
import com.haithamassoli.aywabayan.ui.study.tafsir.EntryFocus
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirChoiceReader
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirContent
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirManagerContent
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirManagerViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirModeChoice
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirPickerContent
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirPickerViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirReadingPager
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirReadingViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirTarget
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.TextColumn
import com.haithamassoli.aywabayan.ui.study.tafsir.TextColumnContent
import com.haithamassoli.aywabayan.ui.study.tafsir.ayahCopyText
import com.haithamassoli.aywabayan.ui.study.tafsir.tafsirCopyText
import com.haithamassoli.aywabayan.ui.study.tafsir.tafsirModeTitle
import com.haithamassoli.aywabayan.ui.wird.WirdCountEffect
import com.haithamassoli.aywabayan.ui.wird.countsTouches
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module

/**
 * Modal bottom sheet shown on a tap or long-press of an ayah's number, in the Ayah app style: title «البقرة: ٦٧» with the share
 * action, the bookmark card (الفواصل), and the «تفسير الآية» card opening [onOpenTafsir].
 * The share action turns the sheet into the share page ([AyahSharePage]), with a back arrow to these actions.
 * Placing or removing a bookmark closes the sheet, so the reader sees the ayah take the bookmark's colour.
 *
 * @param onListen «استمع من هنا»; null while memorizing, whose page must not turn with a recitation.
 * @param onSimilar «المتشابهات», offered when the scholars' table has the ayah; null while memorizing, which has its own.
 * @param mode the reader's, which a link shared from here may open too.
 */
@Composable
internal fun AyahActionsSheet(
    ayah: AyahKey,
    onDismiss: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
    onListen: ((AyahKey) -> Unit)? = null,
    onSimilar: ((AyahKey) -> Unit)? = null,
    mode: LinkMode? = null,
    place: SheetPlace = SheetPlace(),
) {
    val owner = rememberSheetViewModelStoreOwner(ayah)
    val viewModel = koinViewModel<AyahActionsViewModel>(viewModelStoreOwner = owner) { parametersOf(ayah, null) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shareText = rememberTextSharer()
    var sharing by rememberSaveable(ayah) { mutableStateOf(false) }
    StudySheet(onDismiss = onDismiss, onBack = if (sharing) ({ sharing = false }) else null, place = place) {
        if (sharing) {
            AyahSharePage(ayah, owner, mode, shareText, onBack = { sharing = false })
            return@StudySheet
        }
        AyahActionsBody(
            ayah = ayah,
            state = state,
            viewModel = viewModel,
            onDismiss = onDismiss,
            onOpenTafsir = onOpenTafsir,
            onListen = onListen,
            onSimilar = onSimilar,
            onShare = { sharing = true },
        )
    }
}

/**
 * [AyahActionsContent] wired to [viewModel], for the ayah sheet and for the word study panel that opens the same
 * actions. Placing a bookmark, copying, listening and opening the tafsir close the sheet: the reader then sees the
 * ayah take the bookmark's colour, the copy's message over the page, the recitation or the tafsir screen.
 */
@Composable
private fun AyahActionsBody(
    ayah: AyahKey,
    state: AyahActionsUiState,
    viewModel: AyahActionsViewModel,
    onDismiss: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
    onListen: ((AyahKey) -> Unit)?,
    onSimilar: ((AyahKey) -> Unit)?,
    onShare: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val copy = rememberCopier()
    val copied = stringResource(Res.string.study_copied_ayah)
    val say = rememberBookmarkNotice()
    val hasSimilar = rememberSimilarTable(wanted = onSimilar != null)?.of(ayah).orEmpty().isNotEmpty()
    AyahActionsContent(
        state = state,
        onToggleBookmark = { id -> viewModel.toggleBookmark(id, say, onDone = onDismiss) },
        onCreateBookmark = { name, color -> viewModel.createBookmark(name, color, onDone = onDismiss) },
        onShare = onShare,
        onCopy = {
            state.ayahText?.let { copy(ayahCopyText(ayah, it), copied) }
            // The message shows over the page, which the sheet would hide.
            onDismiss()
        },
        onListen =
            onListen?.let { listen ->
                {
                    onDismiss()
                    listen(ayah)
                }
            },
        onSimilar = onSimilar?.takeIf { hasSimilar }?.let { open -> { open(ayah) } },
        onOpenLibrary = {
            onDismiss()
            onOpenTafsir(ayah)
        },
        onBack = onBack,
    )
}

/**
 * Modal bottom sheet of the actions of one tafsir of an ayah ([target]): a bookmark placed on it, its own star and
 * note, and «نسخ النص», which copies its text with the ayah and the tafsir's name and closes the sheet. Placing a
 * bookmark closes it too. With [allBookmarksFirst] it opens on the list of every bookmark.
 */
@Composable
internal fun TafsirActionsSheet(
    target: TafsirTarget,
    onDismiss: () -> Unit,
    allBookmarksFirst: Boolean = false,
) {
    val owner = rememberSheetViewModelStoreOwner(target.key to target.source)
    val viewModel =
        koinViewModel<AyahActionsViewModel>(viewModelStoreOwner = owner) { parametersOf(target.key, target.source) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val copy = rememberCopier()
    val copied = stringResource(Res.string.tafsir_mark_copied)
    val say = rememberBookmarkNotice()
    StudySheet(onDismiss = onDismiss) {
        TafsirActionsContent(
            state = state,
            source = target.source,
            title = target.title,
            allBookmarksFirst = allBookmarksFirst,
            onToggleBookmark = { id -> viewModel.toggleBookmark(id, say, onDone = onDismiss) },
            onCreateBookmark = { name, color -> viewModel.createBookmark(name, color, onDone = onDismiss) },
            onCopy = {
                copy(tafsirCopyText(target.key, state.ayahText, target.title, target.text), copied)
                onDismiss()
            },
        )
    }
}

/**
 * Modal bottom sheet shown on long-press of a word: the study panel (الكلمة، الآية، الصفحة، علوم السورة) opened
 * on [word], which lies on [page]. The word's audio stops when the sheet closes.
 *
 * The panel reaches the ayah it shows without leaving the sheet: its header places the bookmark used last in one tap,
 * and «خيارات الآية» turns the sheet into the actions a long press on the ayah's number opens ([AyahActionsContent]),
 * then the share page, each with a back arrow (and the system back) to the page before. The panel keeps its
 * segment, tab and scroll position meanwhile. The actions follow the ayah the panel shows, which the arrows move:
 * they have a view model per ayah, in an owner of that ayah, so the share page's range belongs to it too.
 *
 * @param segment where the panel opens: «علوم السورة» from the card of a surah, whose [word] is then its first.
 * @param onOpenTafsir «تفسير الآية» of the actions; the sheet closes first.
 * @param onListen «استمع من هنا»; null while memorizing, whose page must not turn with a recitation.
 * @param onSimilar «المتشابهات», offered when the scholars' table has the ayah; null while memorizing, which has its own.
 * @param mode the reader's, which a link shared from here may open too.
 */
@Composable
internal fun StudyPanelSheet(
    word: WordRef,
    page: Int,
    onDismiss: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
    onListen: ((AyahKey) -> Unit)? = null,
    onSimilar: ((AyahKey) -> Unit)? = null,
    mode: LinkMode? = null,
    place: SheetPlace = SheetPlace(),
    segment: StudySegment = StudySegment.WORD,
) {
    val start = StudyFocus(word, page)
    val viewModel =
        koinViewModel<StudyPanelViewModel>(viewModelStoreOwner = rememberSheetViewModelStoreOwner(start)) {
            parametersOf(start, segment)
        }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    // Two voices at once would drown the word the reader asked to hear.
    val listening = koinInject<ListeningController>()
    val speaking = playback.active
    LaunchedEffect(speaking) { if (speaking) listening.pause() }

    val ayah = state.focus.ayah
    val actionsOwner = rememberSheetViewModelStoreOwner(ayah)
    val ayahActions =
        koinViewModel<AyahActionsViewModel>(viewModelStoreOwner = actionsOwner) { parametersOf(ayah, null) }
    val actionsState by ayahActions.state.collectAsStateWithLifecycle()
    var shown by rememberSaveable { mutableStateOf(PanelPage.STUDY) }
    // The word's audio and its steps belong to the panel: they stop when the reader turns to the ayah's actions.
    LaunchedEffect(shown) { if (shown != PanelPage.STUDY) viewModel.leavePanel() }

    StudySheet(
        onDismiss = onDismiss,
        onBack =
            when (shown) {
                PanelPage.STUDY -> null
                PanelPage.ACTIONS -> ({ shown = PanelPage.STUDY })
                PanelPage.SHARE -> ({ shown = PanelPage.ACTIONS })
            },
        place = place,
    ) {
        val panel = rememberSaveableStateHolder()
        when (shown) {
            PanelPage.STUDY -> {
                // Keeps the panel's scroll positions while the actions are shown in its place.
                panel.SaveableStateProvider(PanelPage.STUDY) {
                    StudyPanelContent(
                        state = state,
                        playback = playback,
                        actions = viewModel,
                        ayahActions =
                            rememberPanelAyahActions(ayah, actionsState, ayahActions) {
                                viewModel.leavePanel()
                                shown = PanelPage.ACTIONS
                            },
                    )
                }
            }

            PanelPage.ACTIONS, PanelPage.SHARE -> {
                PanelAyahPages(
                    sharing = shown == PanelPage.SHARE,
                    ayah = ayah,
                    owner = actionsOwner,
                    onDismiss = onDismiss,
                    onOpenTafsir = onOpenTafsir,
                    onListen = onListen,
                    onSimilar = onSimilar,
                    mode = mode,
                    onShow = { shown = it },
                )
            }
        }
    }
}

/**
 * The actions of the panel's [ayah] in its place, or that ayah's share page ([sharing]), as tall as the panel. Their
 * view model is the one the panel's header uses, kept by [owner].
 */
@Composable
private fun PanelAyahPages(
    sharing: Boolean,
    ayah: AyahKey,
    owner: ViewModelStoreOwner,
    onDismiss: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
    onListen: ((AyahKey) -> Unit)?,
    onSimilar: ((AyahKey) -> Unit)?,
    mode: LinkMode?,
    onShow: (PanelPage) -> Unit,
) {
    val viewModel = koinViewModel<AyahActionsViewModel>(viewModelStoreOwner = owner) { parametersOf(ayah, null) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // As tall as the panel, so the sheet does not jump when the reader goes in and out.
    Column(Modifier.fillMaxHeight(PANEL_HEIGHT_FRACTION).fadesInOn(sharing)) {
        if (sharing) {
            AyahSharePage(
                ayah = ayah,
                owner = owner,
                mode = mode,
                shareText = rememberTextSharer(),
                onBack = { onShow(PanelPage.ACTIONS) },
            )
        } else {
            AyahActionsBody(
                ayah = ayah,
                state = state,
                viewModel = viewModel,
                onDismiss = onDismiss,
                onOpenTafsir = onOpenTafsir,
                onListen = onListen,
                onSimilar = onSimilar,
                onShare = { onShow(PanelPage.SHARE) },
                onBack = { onShow(PanelPage.STUDY) },
            )
        }
    }
}

/** Where the word study sheet is: the panel, the actions of the ayah it shows, or that ayah's share page. */
private enum class PanelPage { STUDY, ACTIONS, SHARE }

/**
 * The bookmark in the panel's header and way into the actions of [ayah].
 *
 * The header offers one bookmark for the whole panel: the one used last when it opened. Asking again after each tap
 * would swap it: taking the yellow bookmark off this ayah makes another one the last placed, and a second tap would
 * move that one here instead of putting the yellow one back. While the next ayah's bookmarks load, the last list
 * known shows (the bookmarks do not depend on the ayah) but the button waits, as it could not tell on from off.
 */
@Composable
private fun rememberPanelAyahActions(
    ayah: AyahKey,
    state: AyahActionsUiState,
    viewModel: AyahActionsViewModel,
    onOpen: () -> Unit,
): PanelAyahActions {
    var known by remember { mutableStateOf(state.bookmarks) }
    state.bookmarks?.let { known = it }
    var pinned by rememberSaveable { mutableStateOf<Long?>(null) }
    val bookmarks = known
    val quick = bookmarks?.let { list -> list.firstOrNull { it.id == pinned } ?: list.lastUsed() }
    LaunchedEffect(quick?.id) { if (pinned == null) pinned = quick?.id }
    val ready = state.bookmarks != null
    val say = rememberBookmarkNotice()
    return PanelAyahActions(
        bookmark = quick,
        bookmarked = quick?.placed?.marks(ayah, null) == true,
        canToggle = ready,
        onToggleBookmark = { if (ready && quick != null) viewModel.toggleBookmark(quick.id, say, onDone = {}) },
        onOpen = onOpen,
    )
}

/**
 * Full screen: the bundled and downloaded tafsirs, plus the ayah's i'rab / nozool. The section picked last
 * stays selected for the next ayah opened in this session. [onOpenManager] opens the download management screen.
 */
@Composable
fun TafsirScreen(
    ayah: AyahKey,
    onBack: () -> Unit,
    onOpenManager: () -> Unit,
    modifier: Modifier = Modifier,
    source: String? = null,
    annotation: String? = null,
    segment: String? = null,
) {
    // The navigation entry owns this view model; the key keeps two tafsir entries on the stack apart.
    val viewModel =
        koinViewModel<TafsirViewModel>(key = "tafsir:$ayah:${source.orEmpty()}") { parametersOf(ayah, source) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    WirdCountEffect(WirdDoing.TAFSIR)
    TafsirContent(
        ayah = ayah,
        state = state,
        onSelect = viewModel::select,
        onRead = viewModel::read,
        onBack = onBack,
        onOpenManager = onOpenManager,
        onRetry = viewModel::retry,
        modifier = modifier.countsTouches(),
        focus =
            source?.let { EntryKey(ayah, it) }?.let { entry ->
                annotation?.let { EntryFocus.Annotation(entry, it) } ?: segment?.let { EntryFocus.Passage(entry, it) }
            },
    )
}

/** Full screen: browsing, downloading and deleting additional tafsirs. */
@Composable
fun TafsirManagerScreen(
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<TafsirManagerViewModel>()
    val tafsirs by viewModel.tafsirs.collectAsStateWithLifecycle()
    TafsirManagerContent(
        tafsirs = tafsirs,
        messages = viewModel.messages,
        onDownload = viewModel::download,
        onDelete = viewModel::delete,
        onBack = onBack,
        onOpenDownloads = onOpenDownloads,
        modifier = modifier,
    )
}

/** Full screen: choosing the tafsirs of the reader's tafsir mode and their order. */
@Composable
fun TafsirPickerScreen(
    onBack: () -> Unit,
    onOpenManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<TafsirPickerViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    TafsirPickerContent(
        state = state,
        onToggle = viewModel::toggle,
        onReorder = viewModel::reorder,
        onMoveBy = viewModel::moveBy,
        onBack = onBack,
        onOpenManager = onOpenManager,
        modifier = modifier,
    )
}

/**
 * The reader's tafsir mode, or its text mushaf ([quranText]): the pages of [pagerState] as their ayahs, each followed
 * by the chosen tafsirs, or alone. Each mode keeps the text size the reader pinched, and shows once a tip that
 * teaches the pinch. Its view model belongs to the caller's navigation entry, which [TafsirModeTitle] shares.
 *
 * @param selectedAyahs the long-pressed ayah, or the ones a link points at, highlighted while its sheet is open.
 * @param foundAyah the ayah a search result opened; its page scrolls to it.
 * @param contentPadding room for the reader's bars.
 * @param width of the pane the text stands in.
 * @param followed the word the reader is reciting, tinted and kept in view (the text mushaf).
 * @param column the vertical text mushaf, which takes the place of the pager's pages.
 * @param textPage told which page and list are on screen, for the reader's automatic scroll (the text mushaf).
 * @param tipRaise how far above its place under the top bar the tip stands, while that bar is hidden.
 */
@Composable
internal fun TafsirReading(
    pagerState: PagerState,
    quranText: Boolean,
    selectedAyahs: AyahSpan?,
    foundAyah: AyahKey?,
    contentPadding: PaddingValues,
    width: Dp,
    presses: AyahPresses,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
    column: TextColumn? = null,
    followed: (() -> WordRef?)? = null,
    textPage: CurrentTextPage? = null,
    tipWaits: Boolean = false,
    tipRaise: Dp = 0.dp,
) {
    val viewModel = koinViewModel<TafsirReadingViewModel>()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val stored by viewModel.textScale(quranText).collectAsStateWithLifecycle()
    val tipsSeen by viewModel.tipsSeen.collectAsStateWithLifecycle()
    val mode = if (quranText) PageMode.TEXT else PageMode.TAFSIR
    // The text is laid out once, in the size the reader left: nothing shows until that size is read.
    val initial = stored
    if (initial == null) {
        // A read from the settings file the reader is already open with: too short for a spinner.
        Box(modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.quranBackground))
        return
    }
    val zoom = remember(viewModel, quranText) { TextZoom(initial) { viewModel.saveTextScale(quranText, it) } }
    LaunchedEffect(zoom, initial) { zoom.sync(initial) }
    // `null` until read, when no tip shows: one that came and went at once would only distract.
    val tip = tipsSeen?.let { mode !in it } == true
    val textPadding = contentPadding.roundColumn(width, zoom)
    val raise = animateDpAsState(tipRaise, MaterialTheme.motionScheme.defaultSpatialSpec())
    val onPinch = { if (tip) viewModel.tipSeen(mode) }
    Box(modifier) {
        if (column != null) {
            TextColumnContent(
                column = column,
                read = { viewModel.columnRows },
                load = viewModel::loadColumn,
                zoom = zoom,
                selectedAyahs = selectedAyahs,
                scrollTo = foundAyah,
                contentPadding = textPadding,
                presses = presses,
                onPinch = onPinch,
                followed = followed,
            )
        } else {
            TafsirReadingPager(
                state = pagerState,
                // The text mushaf shows the ayahs alone whatever tafsirs are chosen, without waiting for them.
                choice = if (quranText) TafsirModeChoice.QuranText else selection,
                loadPage = viewModel::loadPage,
                zoom = zoom,
                selectedAyahs = selectedAyahs,
                foundAyah = foundAyah,
                contentPadding = textPadding,
                presses = presses,
                onOpenPicker = onOpenPicker,
                onPinch = onPinch,
                followed = followed,
                textPage = textPage,
            )
        }
        PinchTip(
            visible = tip && !tipWaits,
            onClose = { viewModel.tipSeen(mode) },
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .absolutePadding(
                        left = textPadding.calculateLeftPadding(LayoutDirection.Ltr) + 12.dp,
                        right = textPadding.calculateRightPadding(LayoutDirection.Ltr) + 12.dp,
                    ).roomAbove { contentPadding.calculateTopPadding() - raise.value + 8.dp },
        )
    }
}

/**
 * The chosen tafsirs, named in the reader's top bar while the tafsir mode is on; nothing until
 * they are read.
 */
@Composable
fun TafsirModeTitle(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val choice by koinViewModel<TafsirReadingViewModel>().selection.collectAsStateWithLifecycle()
    val chosen = choice ?: return
    TextButton(
        shapes = ButtonDefaults.shapes(),
        onClick = onClick,
        modifier = modifier,
        // Tighter than Material's, so that «المختصر في التفسير», the first choice, fits on an iPhone's bar.
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        FadingText(
            text = tafsirModeTitle(chosen),
            color = AyWaBayanThemeTokens.colors.tint,
            // With its own line height: a line that overflows is clipped to it, and a button's cuts the dots under «في».
            style =
                LocalTextStyle.current.copy(
                    fontSize = 17.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            fadeWidth = 32.dp,
        )
    }
}

/** Koin bindings of the study feature. View models take the [AyahKey] or [WordRef] as a parameter. */
val studyModule: Module =
    module {
        single { StudySession() }
        factory<WordAudioPlayer> { createWordAudioPlayer() }
        viewModel { (ayah: AyahKey, source: String?) ->
            AyahActionsViewModel(
                ayah = ayah,
                source = source,
                studyRepository = get(),
                mushafRepository = get(),
                bookmarkRepository = get(),
                logger = get(),
            )
        }
        viewModel { (ayah: AyahKey, mode: LinkMode?) ->
            AyahShareViewModel(
                ayah = ayah,
                mode = mode,
                studyRepository = get(),
                mushafRepository = get(),
                downloadedTafsirRepository = get(),
                settings = get(),
                tafsirChoices = get(),
                logger = get(),
            )
        }
        viewModel { (start: StudyFocus, segment: StudySegment) ->
            StudyPanelViewModel(
                start = start,
                studyRepository = get(),
                downloadedTafsirRepository = get(),
                mushafRepository = get(),
                player = get(),
                session = get(),
                logger = get(),
                open = segment,
            )
        }
        viewModel { (surah: Int) ->
            SurahInfoViewModel(
                surah = surah,
                studyRepository = get(),
                mushafRepository = get(),
                pack = get(),
                logger = get(),
            )
        }
        viewModel { (ayah: AyahKey, source: String?) ->
            TafsirViewModel(
                ayah = ayah,
                requested = source,
                studyRepository = get(),
                downloadedTafsirRepository = get(),
                session = get(),
                logger = get(),
            )
        }
        viewModel { TafsirManagerViewModel(repository = get(), logger = get()) }
        factory {
            TafsirChoiceReader(
                studyRepository = get(),
                downloadedTafsirRepository = get(),
                settings = get(),
                logger = get(),
            )
        }
        viewModel { TafsirPickerViewModel(reader = get()) }
        viewModel {
            TafsirReadingViewModel(
                mushaf = get(),
                studyRepository = get(),
                downloadedTafsirRepository = get(),
                choiceReader = get(),
                textSettings = get<SettingsRepository>(),
                logger = get(),
            )
        }
    }
