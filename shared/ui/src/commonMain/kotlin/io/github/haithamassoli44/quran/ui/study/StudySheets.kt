package io.github.haithamassoli44.quran.ui.study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module

/**
 * Modal bottom sheet shown on long-press of an ayah, in the Ayah app style: title «البقرة: ٦٧», share and
 * star (bookmark) actions, grouped cards, and «المكتبة — التفسير ومعاني الكلمات» opening [onOpenTafsir].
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
            onToggleBookmark = viewModel::toggleBookmark,
            onShare = share,
            onOpenLibrary = {
                onDismiss()
                onOpenTafsir(ayah)
            },
        )
    }
}

/**
 * Modal bottom sheet shown on long-press of a word: the Surah app's word panel (المعنى، الإعراب، التصريف،
 * الرسم، القراءات، الإحصاءات, with the translation in the header) and a button that streams the word's
 * recitation. The audio stops when the sheet closes.
 */
@Composable
fun WordStudySheet(
    word: WordRef,
    onDismiss: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
) {
    val viewModel =
        koinViewModel<WordStudyViewModel>(viewModelStoreOwner = rememberSheetViewModelStoreOwner(word)) {
            parametersOf(word)
        }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    StudySheet(onDismiss = onDismiss) {
        WordStudyContent(
            state = state,
            playback = playback,
            onTogglePlayback = viewModel::togglePlayback,
            onSelectTab = viewModel::selectTab,
            onOpenTafsir = {
                onDismiss()
                onOpenTafsir(word.ayah)
            },
            footerSubtitle = word.ayah.reference(isArabicUi()),
        )
    }
}

/**
 * Full screen: the six tafsirs (المختصر، الميسر، السعدي، البغوي، ابن كثير، الطبري) and the ayah's i'rab / nozool.
 * The section picked last stays selected for the next ayah opened in this session.
 */
@Composable
fun TafsirScreen(
    ayah: AyahKey,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The navigation entry owns this view model; the key keeps two tafsir entries on the stack apart.
    val viewModel = koinViewModel<TafsirViewModel>(key = "tafsir:$ayah") { parametersOf(ayah) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    TafsirContent(ayah = ayah, state = state, onSelect = viewModel::select, onBack = onBack, modifier = modifier)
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
                bookmarkRepository = get(),
                mushafRepository = get(),
                logger = get(),
            )
        }
        viewModel { (word: WordRef) ->
            WordStudyViewModel(word = word, studyRepository = get(), player = get(), session = get(), logger = get())
        }
        viewModel { (ayah: AyahKey) ->
            TafsirViewModel(ayah = ayah, studyRepository = get(), session = get(), logger = get())
        }
    }
