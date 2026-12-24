package com.haithamassoli.aywabayan.ui.study.panel

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.SurahStudy
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.core.study.WordStudy

/** Content that is read from the pack: loading, missing (or unreadable), or there. */
internal sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>

    data object Unavailable : Loadable<Nothing>

    data class Ready<T>(
        val value: T,
    ) : Loadable<T>
}

internal fun <T : Any> T?.toLoadable(isPresent: (T) -> Boolean = { true }): Loadable<T> =
    if (this != null && isPresent(this)) Loadable.Ready(this) else Loadable.Unavailable

/** Keep pending or missing content as it is. A loaded item may still lack the requested word or tab. */
private inline fun <T, R : Any> Loadable<T>.mapReady(transform: (T) -> R?): Loadable<R> =
    when (this) {
        Loadable.Loading -> Loadable.Loading
        Loadable.Unavailable -> Loadable.Unavailable
        is Loadable.Ready -> transform(value).toLoadable()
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

/**
 * What the pack and the downloaded tafsirs hold for one ayah, before the words (read separately, as the word part
 * needs them too).
 */
internal data class AyahRaw(
    val ayah: AyahKey,
    val study: AyahStudy?,
    /**
     * The texts of the pack's books and the downloaded ones, in the order of the tafsir screen's tabs. Only those with
     * content: finding that out scans the whole text, which runs to 170k characters a book, so it is done once off the
     * main thread and not with every change of the state.
     */
    val tafsirs: List<TafsirEntry>,
)

/** The panel's state from what has been read and what the reader picked; tab choices fall back per item. */
internal fun studyPanelUiState(
    content: StudyPanelContent,
    choices: StudyPanelChoices,
    segment: StudySegment,
): StudyPanelUiState {
    val focus = content.focus
    return StudyPanelUiState(
        segment = segment,
        focus = focus,
        word = content.ayahWords.wordPart(focus.word, choices),
        ayah = content.ayah.ayahPart(content.ayahWords, choices),
        page = content.page.mapReady { PagePart(focus.page, it) },
        surah = content.surah.surahPart(choices),
        canGoBack = canStep(segment, focus, content.ayahWords, forward = false),
        canGoForward = canStep(segment, focus, content.ayahWords, forward = true),
    )
}

private fun Loadable<List<WordStudy>>.wordPart(
    ref: WordRef,
    choices: StudyPanelChoices,
): Loadable<WordPart> =
    mapReady { words ->
        val study = words.firstOrNull { it.ref == ref } ?: return@mapReady null
        val tabs = study.availableTabs()
        WordPart(study, words, tabs, pick(choices.wordTab, tabs))
    }

private fun Loadable<AyahRaw>.ayahPart(
    words: Loadable<List<WordStudy>>,
    choices: StudyPanelChoices,
): Loadable<AyahPart> {
    // Wait for the words too, so the tab row does not change shape once they arrive.
    if (words == Loadable.Loading) return Loadable.Loading
    return mapReady { raw ->
        val ayahContent = AyahContent(raw.study, (words as? Loadable.Ready)?.value.orEmpty(), raw.tafsirs)
        val tabs = ayahContent.availableTabs()
        if (tabs.isEmpty() && raw.study == null) return@mapReady null
        val books = ayahContent.tafsirBooks
        AyahPart(
            ayah = raw.ayah,
            text = raw.study?.textUthmani,
            content = ayahContent,
            tabs = tabs,
            selected = pick(choices.ayahTab, tabs),
            tafsirBook = books.firstOrNull { it.id == choices.tafsirBook } ?: books.firstOrNull(),
            irabSource = pick(choices.irabSource, ayahContent.irabSources),
        )
    }
}

private fun Loadable<SurahStudy>.surahPart(choices: StudyPanelChoices): Loadable<SurahPart> =
    mapReady { study ->
        val tabs = study.availableTabs()
        SurahPart(study, tabs, pick(choices.surahTab, tabs), pick(choices.ayahCountBook, study.ayahCountBooks()))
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
