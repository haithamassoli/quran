package com.haithamassoli.aywabayan.ui.study

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.designsystem.components.FadingText
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.study.actions.AyahActionsContent
import com.haithamassoli.aywabayan.ui.study.actions.AyahActionsViewModel
import com.haithamassoli.aywabayan.ui.study.panel.PlaybackState
import com.haithamassoli.aywabayan.ui.study.panel.StudyFocus
import com.haithamassoli.aywabayan.ui.study.panel.StudyPanelContent
import com.haithamassoli.aywabayan.ui.study.panel.StudyPanelViewModel
import com.haithamassoli.aywabayan.ui.study.panel.WordAudioPlayer
import com.haithamassoli.aywabayan.ui.study.panel.createWordAudioPlayer
import com.haithamassoli.aywabayan.ui.study.share.AyahSharePage
import com.haithamassoli.aywabayan.ui.study.share.AyahShareViewModel
import com.haithamassoli.aywabayan.ui.study.share.rememberTextSharer
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirChoiceReader
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirContent
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirManagerContent
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirManagerViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirPickerContent
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirPickerViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirReadingPager
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirReadingViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.tafsirModeTitle
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module

/**
 * Modal bottom sheet shown on long-press of an ayah, in the Ayah app style: title «البقرة: ٦٧» with the share
 * action, the bookmark card (الفواصل), and the «المكتبة — التفسير ومعاني الكلمات» card opening [onOpenTafsir].
 * The share action turns the sheet into the share page ([AyahSharePage]), with a back arrow to these actions.
 * Placing or removing a bookmark closes the sheet, so the reader sees the ayah take the bookmark's colour.
 *
 * @param onListen «استمع من هنا»; null while memorizing, whose page must not turn with a recitation.
 */
@Composable
fun AyahActionsSheet(
    ayah: AyahKey,
    onDismiss: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
    onListen: ((AyahKey) -> Unit)? = null,
) {
    val owner = rememberSheetViewModelStoreOwner(ayah)
    val viewModel = koinViewModel<AyahActionsViewModel>(viewModelStoreOwner = owner) { parametersOf(ayah) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shareText = rememberTextSharer()
    var sharing by rememberSaveable(ayah) { mutableStateOf(false) }
    StudySheet(onDismiss = onDismiss) {
        if (sharing) {
            AyahSharePage(ayah = ayah, owner = owner, shareText = shareText, onBack = { sharing = false })
            return@StudySheet
        }
        AyahActionsContent(
            state = state,
            onToggleBookmark = { id -> viewModel.toggleBookmark(id, onDone = onDismiss) },
            onCreateBookmark = { name, color -> viewModel.createBookmark(name, color, onDone = onDismiss) },
            onShare = { sharing = true },
            onListen =
                onListen?.let { listen ->
                    {
                        onDismiss()
                        listen(ayah)
                    }
                },
            onOpenLibrary = {
                onDismiss()
                onOpenTafsir(ayah)
            },
        )
    }
}

/**
 * Modal bottom sheet shown on long-press of a word: the study panel (الكلمة، الآية، الصفحة، علوم السورة) opened
 * on [word], which lies on [page]. The word's audio stops when the sheet closes.
 */
@Composable
fun StudyPanelSheet(
    word: WordRef,
    page: Int,
    onDismiss: () -> Unit,
) {
    val start = StudyFocus(word, page)
    val viewModel =
        koinViewModel<StudyPanelViewModel>(viewModelStoreOwner = rememberSheetViewModelStoreOwner(start)) {
            parametersOf(start)
        }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    // Two voices at once would drown the word the reader asked to hear.
    val listening = koinInject<ListeningController>()
    val speaking = playback == PlaybackState.LOADING || playback == PlaybackState.PLAYING
    LaunchedEffect(speaking) { if (speaking) listening.pause() }
    StudySheet(onDismiss = onDismiss) {
        StudyPanelContent(state = state, playback = playback, actions = viewModel, onClose = onDismiss)
    }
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
) {
    // The navigation entry owns this view model; the key keeps two tafsir entries on the stack apart.
    val viewModel = koinViewModel<TafsirViewModel>(key = "tafsir:$ayah") { parametersOf(ayah) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    TafsirContent(
        ayah = ayah,
        state = state,
        onSelect = viewModel::select,
        onBack = onBack,
        onOpenManager = onOpenManager,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

/** Full screen: browsing, downloading and deleting additional tafsirs. */
@Composable
fun TafsirManagerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<TafsirManagerViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    TafsirManagerContent(
        state = state,
        onDownload = viewModel::download,
        onDelete = viewModel::delete,
        onMessageDismiss = viewModel::messageShown,
        onBack = onBack,
        modifier = modifier,
    )
}

/** Full screen: choosing the tafsirs of the reader's tafsir mode and their order, or the Quran text alone. */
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
        onToggleQuranText = viewModel::toggleQuranText,
        onReorder = viewModel::reorder,
        onMoveBy = viewModel::moveBy,
        onBack = onBack,
        onOpenManager = onOpenManager,
        modifier = modifier,
    )
}

/**
 * The reader's tafsir mode: the pages of [pagerState] as their ayahs, each followed by the chosen tafsirs (or
 * alone, when the reader chose the Quran text). Its
 * view model belongs to the caller's navigation entry, which [TafsirModeTitle] shares.
 *
 * @param selectedAyah the long-pressed ayah, highlighted while its sheet is open.
 * @param foundAyah the ayah a search result opened; its page scrolls to it.
 * @param contentPadding room for the reader's bars.
 */
@Composable
fun TafsirReading(
    pagerState: PagerState,
    selectedAyah: AyahKey?,
    foundAyah: AyahKey?,
    contentPadding: PaddingValues,
    onLongPressAyah: (page: Int, ayah: AyahKey) -> Unit,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<TafsirReadingViewModel>()
    val choice by viewModel.selection.collectAsStateWithLifecycle()
    TafsirReadingPager(
        state = pagerState,
        choice = choice,
        loadPage = viewModel::loadPage,
        selectedAyah = selectedAyah,
        foundAyah = foundAyah,
        contentPadding = contentPadding,
        onLongPressAyah = onLongPressAyah,
        onOpenPicker = onOpenPicker,
        modifier = modifier,
    )
}

/**
 * The chosen tafsirs (or the Quran text), named in the reader's top bar while the tafsir mode is on; nothing until
 * they are read.
 */
@Composable
fun TafsirModeTitle(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val choice by koinViewModel<TafsirReadingViewModel>().selection.collectAsStateWithLifecycle()
    val chosen = choice ?: return
    TextButton(shapes = ButtonDefaults.shapes(), onClick = onClick, modifier = modifier) {
        FadingText(
            text = tafsirModeTitle(chosen),
            color = AyWaBayanThemeTokens.colors.tint,
            style = LocalTextStyle.current.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            fadeWidth = 32.dp,
        )
    }
}

/** Koin bindings of the study feature. View models take the [AyahKey] or [WordRef] as a parameter. */
val studyModule: Module =
    module {
        single { StudySession() }
        factory<WordAudioPlayer> { createWordAudioPlayer() }
        viewModel { (ayah: AyahKey) ->
            AyahActionsViewModel(
                ayah = ayah,
                studyRepository = get(),
                mushafRepository = get(),
                bookmarkRepository = get(),
                logger = get(),
            )
        }
        viewModel { (ayah: AyahKey) ->
            AyahShareViewModel(
                ayah = ayah,
                studyRepository = get(),
                mushafRepository = get(),
                downloadedTafsirRepository = get(),
                settings = get(),
                tafsirChoices = get(),
                logger = get(),
            )
        }
        viewModel { (start: StudyFocus) ->
            StudyPanelViewModel(
                start = start,
                studyRepository = get(),
                mushafRepository = get(),
                player = get(),
                session = get(),
                logger = get(),
            )
        }
        viewModel { (ayah: AyahKey) ->
            TafsirViewModel(
                ayah = ayah,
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
                logger = get(),
            )
        }
    }
