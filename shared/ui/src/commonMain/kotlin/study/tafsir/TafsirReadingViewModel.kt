package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.study.present
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One page of the tafsir mode: the ayahs that end on mushaf page [number], each with the chosen tafsirs. */
@Immutable
internal data class TafsirPage(
    val number: Int,
    val ayahs: List<TafsirPageAyah>,
)

@Immutable
internal data class TafsirPageAyah(
    val key: AyahKey,
    /** Uthmani text; `null` when it could not be read. */
    val text: String?,
    /** The chosen sources that have text for this ayah, in the reader's order. */
    val tafsirs: List<TafsirText>,
)

@Immutable
internal data class TafsirText(
    val source: TafsirSource,
    val text: String,
)

/**
 * The ayahs the tafsir mode shows for [page]: those whose end marker is on it, in reading order. An ayah that runs
 * over two pages is shown once, with its whole text, on the page where it ends, as the Ayah app does.
 */
internal fun tafsirPageAyahs(page: MushafPage): List<AyahKey> {
    val ending = page.markers.mapTo(HashSet()) { it.ayah }
    return page.ayahs.map { it.key }.filter { it in ending }
}

/**
 * The texts of [sources] for one ayah, in their order. A source without text for the ayah is left out: most
 * ayahs have no occasion of revelation, and many downloaded books comment on several ayahs at once, so an empty
 * card under each ayah would only be noise.
 */
internal fun tafsirTexts(
    sources: List<TafsirSource>,
    study: AyahStudy?,
    entries: List<TafsirEntry>,
): List<TafsirText> {
    val textBySlug = entries.associate { it.book.slug to it.text }
    return sources.mapNotNull { source ->
        val text =
            when (source) {
                is TafsirSource.Book -> textBySlug[source.book.slug]
                TafsirSource.Irab -> study?.irab
                TafsirSource.Nozool -> study?.nozool
            }
        text.present()?.let { TafsirText(source, it) }
    }
}

/** The items of a page's list, flattened so that each ayah and each of its tafsirs scrolls on its own. */
internal sealed interface TafsirRow {
    val key: String

    data object NoneChosen : TafsirRow {
        override val key: String = "none-chosen"
    }

    data class SurahTitle(
        val surah: Int,
    ) : TafsirRow {
        override val key: String get() = "surah:$surah"
    }

    data class Ayah(
        val ayah: TafsirPageAyah,
    ) : TafsirRow {
        override val key: String get() = "ayah:${ayah.key}"
    }

    /** [named]: the card names its source, which it needs only when several are chosen. */
    data class Tafsir(
        val ayah: AyahKey,
        val text: TafsirText,
        val named: Boolean,
    ) : TafsirRow {
        override val key: String get() = "tafsir:$ayah:${text.source.id}"
    }

    data class NoText(
        val ayah: AyahKey,
    ) : TafsirRow {
        override val key: String get() = "no-text:$ayah"
    }
}

/**
 * The rows of [page]: the surah's name before its first ayah, each ayah, then its tafsirs, or one line saying the
 * chosen books have nothing on it. Without a chosen source, the page opens with a way to choose one, unless the
 * reader chose the Quran text alone ([quranTextOnly]).
 */
internal fun tafsirRows(
    page: TafsirPage,
    sources: List<TafsirSource>,
    quranTextOnly: Boolean = false,
): List<TafsirRow> =
    buildList {
        if (sources.isEmpty() && !quranTextOnly) add(TafsirRow.NoneChosen)
        page.ayahs.forEach { ayah ->
            if (ayah.key.ayah == 1) add(TafsirRow.SurahTitle(ayah.key.surah))
            add(TafsirRow.Ayah(ayah))
            ayah.tafsirs.forEach { add(TafsirRow.Tafsir(ayah.key, it, named = sources.size > 1)) }
            if (ayah.tafsirs.isEmpty() && sources.isNotEmpty()) add(TafsirRow.NoText(ayah.key))
        }
    }

/**
 * Data of the reader's tafsir mode: the chosen tafsirs ([selection]) and the pages ([loadPage]). Scoped to the
 * reader's navigation entry, so the bar's title and the pages share one instance.
 */
internal class TafsirReadingViewModel(
    private val mushaf: MushafRepository,
    private val studyRepository: StudyRepository,
    private val downloadedTafsirRepository: DownloadedTafsirRepository,
    choiceReader: TafsirChoiceReader,
    logger: Logger,
) : ViewModel() {
    private val log = logger.withTag("TafsirMode")

    /** What the tafsir mode shows under each ayah; `null` until read. */
    val selection: StateFlow<TafsirModeChoice?> =
        choiceReader.choices
            .map { it.shown }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    /**
     * Page [number] with the texts of [sources]; `null` when the page cannot be read (logged). A single ayah whose
     * study texts cannot be read is shown without them rather than taking the page down.
     */
    suspend fun loadPage(
        number: Int,
        sources: List<TafsirSource>,
    ): TafsirPage? {
        val keys = log.loadOrNull("page $number") { tafsirPageAyahs(mushaf.page(number)) } ?: return null
        val books = sources.filterIsInstance<TafsirSource.Book>()
        val bundled = books.any { it.book.id > 0 }
        val downloaded = books.filter { it.book.id < 0 }.mapTo(HashSet()) { it.book.slug }
        val ayahs =
            keys.map { key ->
                val study = log.loadOrNull("study of $key") { studyRepository.ayah(key) }
                val entries =
                    buildList {
                        if (bundled) log.loadOrNull("tafsirs of $key") { studyRepository.tafsirs(key) }?.let(::addAll)
                        if (downloaded.isNotEmpty()) {
                            log
                                .loadOrNull("downloaded tafsirs of $key") {
                                    downloadedTafsirRepository.downloadedTafsirs(key, downloaded)
                                }?.let { read ->
                                    read.issues.forEach { log.w { "${it.book.slug} not read for $key: ${it.detail}" } }
                                    addAll(read.entries)
                                }
                        }
                    }
                TafsirPageAyah(key, study?.textUthmani, tafsirTexts(sources, study, entries))
            }
        return TafsirPage(number, ayahs)
    }
}
