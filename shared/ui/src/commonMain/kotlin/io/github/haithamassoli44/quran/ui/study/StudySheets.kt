package io.github.haithamassoli44.quran.ui.study

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import org.koin.core.module.Module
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
    TODO("study agent")
}

/**
 * Modal bottom sheet shown on long-press of a word: the Surah app's word panel (المعنى، الإعراب، التصريف،
 * الرسم، القراءات، الترجمة، الإحصاءات) with a button that plays the word's recitation.
 */
@Composable
fun WordStudySheet(
    word: WordRef,
    onDismiss: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
) {
    TODO("study agent")
}

/** Full screen: the six tafsirs (المختصر، الميسر، السعدي، البغوي، ابن كثير، الطبري) and the ayah's i'rab / nozool. */
@Composable
fun TafsirScreen(
    ayah: AyahKey,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TODO("study agent")
}

/** Koin bindings of the study feature. */
val studyModule: Module = module { }
