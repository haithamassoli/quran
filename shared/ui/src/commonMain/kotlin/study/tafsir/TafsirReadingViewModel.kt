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
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.ReadingTextSettings
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.study.StudyCardPart
import com.haithamassoli.aywabayan.ui.study.StudyDocument
import com.haithamassoli.aywabayan.ui.study.basmala
import com.haithamassoli.aywabayan.ui.study.cardParts
import com.haithamassoli.aywabayan.ui.study.opensWithBasmala
import com.haithamassoli.aywabayan.ui.study.present
import com.haithamassoli.aywabayan.ui.study.studyDocument
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * One page of the tafsir mode: the ayahs that end on that page of the mushaf, each with the chosen tafsirs, and the
 * [basmala] when a surah that opens with it starts among them (`null` also when it could not be read).
 */
@Immutable
internal data class TafsirPage(
    val ayahs: List<TafsirPageAyah>,
    val basmala: String? = null,
)

@Immutable
internal data class TafsirPageAyah(
    val key: AyahKey,
    /** Uthmani text; `null` when it could not be read. */
    val text: String?,
    /** The chosen sources that have text for this ayah, in the reader's order. */
    val tafsirs: List<TafsirText>,
)

/**
 * The text of [source] for one ayah. It is parsed, cut into chunks and its segments placed in them ([document]) as it
 * is made, which [TafsirReadingViewModel.loadPage] does off the main thread; equality goes by the text alone.
 */
@Immutable
internal data class TafsirText(
    val source: TafsirSource,
    val text: String,
) {
    val document: StudyDocument = studyDocument(text, segmented = true)
}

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

/**
 * The items of a page's list, flattened so that each ayah scrolls on its own and each tafsir card is cut into parts
 * ([StudyCardPart]): a lazy list can only skip whole items, so a long tafsir in one item would be laid out whole as
 * soon as any of it shows.
 */
internal sealed interface TafsirRow {
    val key: String

    data object NoneChosen : TafsirRow {
        override val key: String = "none-chosen"
    }

    /** The number of the page that starts here, in the text mushaf's one column ([ColumnRows]). */
    data class PageStart(
        val page: Int,
    ) : TafsirRow {
        override val key: String get() = "page:$page"
    }

    data class SurahTitle(
        val surah: Int,
    ) : TafsirRow {
        override val key: String get() = "surah:$surah"
    }

    /** The basmala between the surah's name and its first ayah, as the mushaf prints it. */
    data class Basmala(
        val surah: Int,
        val text: String,
    ) : TafsirRow {
        override val key: String get() = "basmala:$surah"
    }

    data class Ayah(
        val ayah: TafsirPageAyah,
    ) : TafsirRow {
        override val key: String get() = keyOf(ayah.key)

        companion object {
            fun keyOf(ayah: AyahKey): String = "ayah:$ayah"
        }
    }

    /** A row of the tafsirs under an ayah, which the text mushaf has none of. */
    sealed interface OfTafsir : TafsirRow

    /**
     * The top of a tafsir's card: its source's name and marks. It carries the whole [text] and the ayah's
     * [ayahText] for «نسخ النص», which copies the tafsir whatever part of it is on screen.
     */
    data class TafsirName(
        val ayah: AyahKey,
        val source: TafsirSource,
        val text: String,
        val ayahText: String?,
    ) : OfTafsir {
        override val key: String get() = "tafsir:$ayah:${source.id}:name"
    }

    /** One part of a tafsir's card, under its [TafsirName]; [last] says which carries the card's rounded end. */
    data class TafsirPart(
        val ayah: AyahKey,
        val source: TafsirSource,
        val part: StudyCardPart,
        val last: Boolean,
    ) : OfTafsir {
        override val key: String get() = "tafsir:$ayah:${source.id}:${part.key}"
    }

    data class NoText(
        val ayah: AyahKey,
    ) : OfTafsir {
        override val key: String get() = "no-text:$ayah"
    }
}

/**
 * The list item type of a row: rows of the same type share their item slots as the list scrolls, and a footnote is
 * laid out unlike a paragraph.
 */
internal fun TafsirRow.contentType(): Any =
    when (this) {
        is TafsirRow.TafsirPart -> part::class
        else -> this::class
    }

/**
 * The rows of [page]: the surah's name and the basmala before its first ayah, each ayah, then its tafsirs, or one
 * line saying the chosen books have nothing on it. Without a chosen source, the page opens with a way to choose one,
 * unless the reader chose the Quran text alone ([quranTextOnly]).
 */
internal fun tafsirRows(
    page: TafsirPage,
    sources: List<TafsirSource>,
    quranTextOnly: Boolean = false,
): List<TafsirRow> =
    buildList {
        if (sources.isEmpty() && !quranTextOnly) add(TafsirRow.NoneChosen)
        page.ayahs.forEach { ayah ->
            addSurahOpening(ayah.key, page.basmala)
            add(TafsirRow.Ayah(ayah))
            ayah.tafsirs.forEach { tafsir ->
                // Every card names its source, even the only one chosen: its marks and «…» sit beside the name.
                add(TafsirRow.TafsirName(ayah.key, tafsir.source, tafsir.text, ayah.text))
                val parts = tafsir.document.cardParts()
                parts.forEachIndexed { index, part ->
                    add(TafsirRow.TafsirPart(ayah.key, tafsir.source, part, last = index == parts.lastIndex))
                }
            }
            if (ayah.tafsirs.isEmpty() && sources.isNotEmpty()) add(TafsirRow.NoText(ayah.key))
        }
    }

/** Adds the surah's name over its first [ayah], and the [basmala] when the surah opens with it. */
internal fun MutableList<TafsirRow>.addSurahOpening(
    ayah: AyahKey,
    basmala: String?,
) {
    if (ayah.ayah != 1) return
    add(TafsirRow.SurahTitle(ayah.surah))
    if (basmala != null && opensWithBasmala(ayah.surah)) add(TafsirRow.Basmala(ayah.surah, basmala))
}

/**
 * Data of the reader's tafsir mode and text mushaf: the chosen tafsirs ([selection]), the pages ([loadPage]), the
 * text sizes the reader pinched ([textScale]) and whether the pinch tip was seen ([tipSeen]). Scoped to the
 * reader's navigation entry, so the bar's title and the pages share one instance.
 *
 * @param loadDispatcher where pages are read and their texts parsed. Off the main thread: a page of الطبري holds
 *   up to 235k characters, and the pager loads the neighbouring pages while the reader swipes.
 */
internal class TafsirReadingViewModel(
    private val mushaf: MushafRepository,
    private val studyRepository: StudyRepository,
    private val downloadedTafsirRepository: DownloadedTafsirRepository,
    choiceReader: TafsirChoiceReader,
    private val textSettings: ReadingTextSettings,
    logger: Logger,
    private val loadDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val log = logger.withTag("TafsirMode")

    /** What the tafsir mode shows under each ayah; `null` until read. */
    val selection: StateFlow<TafsirModeChoice?> =
        choiceReader.choices
            .map { it.shown }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    private val textMushafScale = textSettings.textMushafScale.readEagerly()

    private val tafsirScale = textSettings.tafsirTextScale.readEagerly()

    /** The modes whose pinch tip the reader has seen; `null` until read, when no tip shows. */
    val tipsSeen: StateFlow<Set<PageMode>?> = textSettings.pinchTipsSeen.readEagerly()

    /** The text size of the text mushaf ([quranText]) or of the tafsir mode; `null` until read. */
    fun textScale(quranText: Boolean): StateFlow<Float?> = if (quranText) textMushafScale else tafsirScale

    fun saveTextScale(
        quranText: Boolean,
        scale: Float,
    ) {
        viewModelScope.launch {
            log.attempt("save the text size") {
                if (quranText) textSettings.setTextMushafScale(scale) else textSettings.setTafsirTextScale(scale)
            }
        }
    }

    /** The reader closed the pinch tip of [mode], or pinched there: it does not show again. */
    fun tipSeen(mode: PageMode) {
        viewModelScope.launch {
            log.attempt("save the pinch tip") { textSettings.markPinchTipSeen(mode) }
        }
    }

    private fun <T> Flow<T>.readEagerly(): StateFlow<T?> =
        catch { e -> log.w(e) { "Could not read the text settings" } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    /**
     * Page [number] with the texts of [sources]; `null` when the page cannot be read (logged). A single ayah whose
     * study texts cannot be read is shown without them rather than taking the page down.
     */
    suspend fun loadPage(
        number: Int,
        sources: List<TafsirSource>,
    ): TafsirPage? = withContext(loadDispatcher) { readPage(number, sources) }

    /** The rows of the vertical text mushaf, once read: another visit opens it without waiting. */
    var columnRows: ColumnRows? = null
        private set

    private val columnLoad = Mutex()

    /** The whole Quran for the vertical text mushaf, read once; `null` when it cannot be read (logged). */
    suspend fun loadColumn(): ColumnRows? =
        columnLoad.withLock {
            columnRows ?: withContext(loadDispatcher) {
                log.loadOrNull("the text of the Quran") {
                    studyRepository.quranText().takeIf { it.isNotEmpty() }?.let(::ColumnRows)
                }
            }.also { columnRows = it }
        }

    private suspend fun readPage(
        number: Int,
        sources: List<TafsirSource>,
    ): TafsirPage? {
        val keys = log.loadOrNull("page $number") { tafsirPageAyahs(mushaf.page(number)) } ?: return null
        // The study of an ayah is read for its إعراب and أسباب النزول only, and brings the Quran text with it;
        // without it the Quran text comes in one query a surah.
        val readsStudy = TafsirSource.Irab in sources || TafsirSource.Nozool in sources
        val texts = if (readsStudy) emptyMap() else ayahTexts(keys)
        val books = sources.filterIsInstance<TafsirSource.Book>()
        // Only the chosen books: the others' texts (up to 170k characters an ayah) would be read and thrown away.
        val bundled = books.filter { it.book.id > 0 }.mapTo(HashSet()) { it.book.id }
        val downloaded = books.filter { it.book.id < 0 }.mapTo(HashSet()) { it.book.slug }
        val ayahs =
            keys.map { key ->
                val study = if (readsStudy) log.loadOrNull("study of $key") { studyRepository.ayah(key) } else null
                val entries =
                    buildList {
                        if (bundled.isNotEmpty()) {
                            log.loadOrNull("tafsirs of $key") { studyRepository.tafsirs(key, bundled) }?.let(::addAll)
                        }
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
                TafsirPageAyah(key, study?.textUthmani ?: texts[key], tafsirTexts(sources, study, entries))
            }
        val opening = keys.any { it.ayah == 1 && opensWithBasmala(it.surah) }
        val basmala = if (opening) log.loadOrNull("basmala") { studyRepository.basmala() } else null
        return TafsirPage(ayahs, basmala)
    }

    /** The Uthmani texts of [keys], one query for the ayahs of each surah; an ayah not read is left out. */
    private suspend fun ayahTexts(keys: List<AyahKey>): Map<AyahKey, String> =
        buildMap {
            keys.groupBy { it.surah }.forEach { (surah, ayahs) ->
                val range = ayahs.minOf { it.ayah }..ayahs.maxOf { it.ayah }
                log
                    .loadOrNull("texts of $surah:$range") { studyRepository.ayahTexts(surah, range) }
                    ?.forEach { put(it.key, it.uthmani) }
            }
        }
}
