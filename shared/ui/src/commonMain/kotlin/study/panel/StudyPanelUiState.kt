package io.github.haithamassoli44.quran.ui.study.panel

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.TOTAL_SURAHS
import io.github.haithamassoli44.quran.core.mushaf.Mushaf
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.core.study.SurahStudy
import io.github.haithamassoli44.quran.core.study.TafsirBook
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.core.study.WordStudy

/** Content that is read from the pack: loading, missing (or unreadable), or there. */
internal sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>

    data object Unavailable : Loadable<Nothing>

    data class Ready<T>(
        val value: T,
    ) : Loadable<T>
}

/** Where the panel is: the word studied (which fixes its ayah and surah) and the page whose benefits it shows. */
internal data class StudyFocus(
    val word: WordRef,
    val page: Int,
) {
    val ayah: AyahKey get() = word.ayah
}

internal data class WordPart(
    val study: WordStudy,
    /** Every word of the ayah, to show the word in its ayah. */
    val ayahWords: List<WordStudy>,
    val tabs: List<WordTab>,
    val selected: WordTab?,
)

internal data class AyahPart(
    val ayah: AyahKey,
    /** Uthmani text of the ayah; `null` when it could not be read. */
    val text: String?,
    val content: AyahContent,
    val tabs: List<AyahTab>,
    val selected: AyahTab?,
    /** The book shown in التفسير. */
    val tafsirBook: TafsirBook?,
    /** The source shown in الإعراب. */
    val irabSource: IrabSource?,
)

internal data class PagePart(
    val page: Int,
    val benefits: List<String>,
)

internal data class SurahPart(
    val study: SurahStudy,
    val tabs: List<SurahTab>,
    val selected: SurahTab?,
    val ayahCountBook: AyahCountBook?,
)

internal data class StudyPanelUiState(
    val segment: StudySegment,
    val focus: StudyFocus,
    val word: Loadable<WordPart>,
    val ayah: Loadable<AyahPart>,
    val page: Loadable<PagePart>,
    val surah: Loadable<SurahPart>,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
)

/** What has been read for the current [focus]; combined with the reader's choices into [StudyPanelUiState]. */
internal data class StudyPanelContent(
    val focus: StudyFocus,
    val ayahWords: Loadable<List<WordStudy>> = Loadable.Loading,
    val ayah: Loadable<AyahRaw> = Loadable.Loading,
    val page: Loadable<List<String>> = Loadable.Loading,
    val surah: Loadable<SurahStudy> = Loadable.Loading,
)

/** The pack's answer for one ayah, before the words (read separately, as the word part needs them too). */
internal data class AyahRaw(
    val ayah: AyahKey,
    val study: AyahStudy?,
    val books: List<TafsirBook>,
    val tafsirs: List<TafsirEntry>,
)

/** The panel's state from what has been read and what the reader picked; tab choices fall back per item. */
internal fun studyPanelUiState(
    content: StudyPanelContent,
    choices: StudyPanelChoices,
): StudyPanelUiState {
    val focus = content.focus
    return StudyPanelUiState(
        segment = choices.segment,
        focus = focus,
        word = content.ayahWords.wordPart(focus.word, choices),
        ayah = content.ayah.ayahPart(content.ayahWords, choices),
        page =
            when (val page = content.page) {
                Loadable.Loading -> Loadable.Loading
                Loadable.Unavailable -> Loadable.Unavailable
                is Loadable.Ready -> Loadable.Ready(PagePart(focus.page, page.value))
            },
        surah = content.surah.surahPart(choices),
        canGoBack = canStep(choices.segment, focus, content.ayahWords, forward = false),
        canGoForward = canStep(choices.segment, focus, content.ayahWords, forward = true),
    )
}

private fun Loadable<List<WordStudy>>.wordPart(
    ref: WordRef,
    choices: StudyPanelChoices,
): Loadable<WordPart> =
    when (this) {
        Loadable.Loading -> {
            Loadable.Loading
        }

        Loadable.Unavailable -> {
            Loadable.Unavailable
        }

        is Loadable.Ready -> {
            val study = value.firstOrNull { it.ref == ref }
            if (study == null) {
                Loadable.Unavailable
            } else {
                val tabs = study.availableTabs()
                Loadable.Ready(WordPart(study, value, tabs, pick(choices.wordTab, tabs)))
            }
        }
    }

private fun Loadable<AyahRaw>.ayahPart(
    words: Loadable<List<WordStudy>>,
    choices: StudyPanelChoices,
): Loadable<AyahPart> {
    // Wait for the words too, so the tab row does not change shape once they arrive.
    if (this == Loadable.Loading || words == Loadable.Loading) return Loadable.Loading
    val raw = (this as? Loadable.Ready)?.value ?: return Loadable.Unavailable
    val ayahContent = AyahContent(raw.study, (words as? Loadable.Ready)?.value.orEmpty(), raw.books, raw.tafsirs)
    val tabs = ayahContent.availableTabs()
    if (tabs.isEmpty() && raw.study == null) return Loadable.Unavailable
    val books = ayahContent.tafsirBooks.filter { ayahContent.tafsirText(it.id) != null }
    return Loadable.Ready(
        AyahPart(
            ayah = raw.ayah,
            text = raw.study?.textUthmani,
            content = ayahContent,
            tabs = tabs,
            selected = pick(choices.ayahTab, tabs),
            tafsirBook = books.firstOrNull { it.id == choices.tafsirBook } ?: books.firstOrNull(),
            irabSource = pick(choices.irabSource, ayahContent.irabSources),
        ),
    )
}

private fun Loadable<SurahStudy>.surahPart(choices: StudyPanelChoices): Loadable<SurahPart> =
    when (this) {
        Loadable.Loading -> {
            Loadable.Loading
        }

        Loadable.Unavailable -> {
            Loadable.Unavailable
        }

        is Loadable.Ready -> {
            val tabs = value.availableTabs()
            Loadable.Ready(
                SurahPart(
                    value,
                    tabs,
                    pick(choices.surahTab, tabs),
                    pick(choices.ayahCountBook, value.ayahCountBooks()),
                ),
            )
        }
    }

/** Whether the arrows can move in [segment]; they stop at the first and last word, ayah, page and surah. */
private fun canStep(
    segment: StudySegment,
    focus: StudyFocus,
    words: Loadable<List<WordStudy>>,
    forward: Boolean,
): Boolean =
    when (segment) {
        StudySegment.WORD -> {
            val count = (words as? Loadable.Ready)?.value?.size
            when {
                count == null -> false
                forward -> focus.word.word < count || focus.ayah.next() != null
                else -> focus.word.word > 1 || focus.ayah.previous() != null
            }
        }

        StudySegment.AYAH -> {
            (if (forward) focus.ayah.next() else focus.ayah.previous()) != null
        }

        StudySegment.PAGE -> {
            Mushaf.isValidPage(focus.page + if (forward) 1 else -1)
        }

        StudySegment.SURAH -> {
            (focus.ayah.surah + if (forward) 1 else -1) in 1..TOTAL_SURAHS
        }
    }
