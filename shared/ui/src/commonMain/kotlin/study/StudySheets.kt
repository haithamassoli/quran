package com.haithamassoli.aywabayan.ui.study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.study.actions.AyahActionsContent
import com.haithamassoli.aywabayan.ui.study.actions.AyahActionsViewModel
import com.haithamassoli.aywabayan.ui.study.actions.rememberTextSharer
import com.haithamassoli.aywabayan.ui.study.panel.StudyFocus
import com.haithamassoli.aywabayan.ui.study.panel.StudyPanelContent
import com.haithamassoli.aywabayan.ui.study.panel.StudyPanelViewModel
import com.haithamassoli.aywabayan.ui.study.panel.WordAudioPlayer
import com.haithamassoli.aywabayan.ui.study.panel.createWordAudioPlayer
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirContent
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirManagerContent
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirManagerViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module

/**
 * Modal bottom sheet shown on long-press of an ayah, in the Ayah app style: title «البقرة: ٦٧» with the share
 * action, the bookmark card (الفواصل), and the «المكتبة — التفسير ومعاني الكلمات» card opening [onOpenTafsir].
 * Placing or removing a bookmark closes the sheet, so the reader sees the ayah take the bookmark's colour.
 */
@Composable
fun AyahActionsSheet(
    ayah: AyahKey,
    onDismiss: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
) {
    val viewModel =
        koinViewModel<AyahActionsViewModel>(viewModelStoreOwner = rememberSheetViewModelStoreOwner(ayah)) {
            parametersOf(ayah)
        }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val share = rememberTextSharer()
    StudySheet(onDismiss = onDismiss) {
        AyahActionsContent(
            state = state,
            onToggleBookmark = { id -> viewModel.toggleBookmark(id, onDone = onDismiss) },
            onCreateBookmark = { name, color -> viewModel.createBookmark(name, color, onDone = onDismiss) },
            onShare = share,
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

/** Full screen: browsing, downloading and deleting the 22 additional tafsirs. */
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
    }
