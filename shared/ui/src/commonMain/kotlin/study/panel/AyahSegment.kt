package com.haithamassoli.aywabayan.ui.study.panel

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.WordStudy
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.study_irab_ayah
import com.haithamassoli.aywabayan.ui.resources.study_irab_words
import com.haithamassoli.aywabayan.ui.resources.study_tab_irab
import com.haithamassoli.aywabayan.ui.resources.study_tab_mukhtasar
import com.haithamassoli.aywabayan.ui.resources.study_tab_nozool
import com.haithamassoli.aywabayan.ui.resources.study_tab_qiraat
import com.haithamassoli.aywabayan.ui.resources.study_tab_sarf
import com.haithamassoli.aywabayan.ui.resources.study_tab_tafsir
import com.haithamassoli.aywabayan.ui.resources.study_tab_tajweed
import com.haithamassoli.aywabayan.ui.study.AyahCard
import com.haithamassoli.aywabayan.ui.study.StudyBodyFontSize
import com.haithamassoli.aywabayan.ui.study.StudyBodyLineHeight
import com.haithamassoli.aywabayan.ui.study.StudyChip
import com.haithamassoli.aywabayan.ui.study.StudyChips
import com.haithamassoli.aywabayan.ui.study.StudyTextBlock
import com.haithamassoli.aywabayan.ui.study.cardRows
import com.haithamassoli.aywabayan.ui.study.present
import com.haithamassoli.aywabayan.ui.study.rememberStudyTextStyles
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AyahSegment(
    ayah: Loadable<AyahPart>,
    tab: AyahTab?,
    actions: StudyPanelActions,
) {
    // Kept here, above the tab's body, which starts anew with each book: the row stays where the reader left it.
    val booksRow = rememberLazyListState()
    SegmentBody(ayah, item = { listOf(it.ayah, it.tafsirBook?.id, it.irabSource) }) { part ->
        val study = part.content.study
        when (tab) {
            AyahTab.MUKHTASAR -> AyahText(part, part.content.mukhtasar)
            AyahTab.TAFSIR -> TafsirTab(part, booksRow, actions)
            AyahTab.TAJWEED -> AyahText(part, study?.tajweedNotes.present())
            AyahTab.QIRAAT -> QiraatTab(part)
            AyahTab.SARF -> WordList(part) { it.sarf.present() }
            AyahTab.IRAB -> IrabTab(part, actions)
            AyahTab.NOZOOL -> AyahText(part, study?.nozool.present())
            null -> AyahText(part, text = null)
        }
    }
}

/** The ayah over one [text] on it, with the [choices] of the tab between them. */
@Composable
private fun AyahText(
    part: AyahPart,
    text: String?,
    choices: (@Composable () -> Unit)? = null,
) {
    ScrollingBody {
        part.text?.let { AyahCard(it, part.ayah) }
        choices?.invoke()
        TextCard(text)
    }
}

/**
 * The ayah over a card with a [row] for each of [words] and what the tab has on it, with the [choices] of the tab
 * between them. A lazy list, as the longest ayah has 128 words: each brings a text or more, and all of them would be
 * laid out in one frame.
 */
@Composable
private fun <T> AyahWords(
    part: AyahPart,
    words: List<Pair<WordStudy, T>>,
    choices: (@Composable () -> Unit)? = null,
    row: @Composable (WordStudy, T) -> Unit,
) {
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 16.dp)) {
        part.text?.let { ayah ->
            item(key = "ayah", contentType = "ayah") {
                AyahCard(ayah, part.ayah, Modifier.padding(bottom = 16.dp))
            }
        }
        if (choices != null) {
            item(key = "choices", contentType = "choices") {
                Box(Modifier.padding(bottom = 16.dp)) { choices() }
            }
        }
        cardRows(words, key = { it.first.ref.word }, contentType = "word") { (word, study) -> row(word, study) }
    }
}

/** The books of التفسير as chips (only those with text for this ayah), then the chosen book's text under its author. */
@Composable
private fun TafsirTab(
    part: AyahPart,
    booksRow: LazyListState,
    actions: StudyPanelActions,
) {
    val books = part.content.tafsirBooks
    val book = part.tafsirBook ?: return
    LongTextBody(
        text = part.content.tafsirText(book.id).orEmpty(),
        head = {
            Text(text = book.authorArabic, fontSize = 13.sp, color = AyWaBayanThemeTokens.colors.secondaryText)
            Spacer(Modifier.height(8.dp))
        },
    ) {
        part.text?.let { ayah ->
            item(key = "ayah", contentType = "ayah") {
                AyahCard(ayah, part.ayah, Modifier.padding(bottom = 16.dp))
            }
        }
        if (books.size > 1) {
            item(key = "books", contentType = "books") {
                TafsirBooksRow(books, book, booksRow, actions, Modifier.padding(bottom = 16.dp))
            }
        }
    }
}

/**
 * The [books] on one line that scrolls sideways: a reader can have dozens on the device, and on several lines they
 * would push the text off the sheet. The chosen [book] is brought into sight, as it may be one picked for another ayah.
 */
@Composable
private fun TafsirBooksRow(
    books: List<TafsirBook>,
    book: TafsirBook,
    state: LazyListState,
    actions: StudyPanelActions,
    modifier: Modifier = Modifier,
) {
    val selected = books.indexOf(book)
    LaunchedEffect(state, selected) {
        val layout = snapshotFlow { state.layoutInfo }.first { it.totalItemsCount == books.size }
        val chip = layout.visibleItemsInfo.firstOrNull { it.index == selected }
        val whole = chip != null && chip.offset >= 0 && chip.offset + chip.size <= layout.viewportEndOffset
        if (!whole) state.scrollToItem(selected)
    }
    LazyRow(
        state = state,
        modifier = modifier.nestedScroll(remember(state) { KeepsSideways(state) }).fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(books, key = { it.id }) {
            StudyChip(it.nameArabic, checked = it == book, onSelect = { actions.selectTafsirBook(it.id) })
        }
    }
}

/**
 * Keeps what is left of a drag at the end of a [row] that scrolls sideways: the pager around it would turn to a tab.
 * A row that is all in sight has nothing to scroll, and leaves the drag to the pager.
 */
private class KeepsSideways(
    private val row: ScrollableState,
) : NestedScrollConnection {
    private val scrolls get() = row.canScrollForward || row.canScrollBackward

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = if (scrolls) available.copy(y = 0f) else Offset.Zero

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity = if (scrolls) available.copy(y = 0f) else Velocity.Zero
}

/** The words of the ayah whose readers differ, each followed by its القراءات. */
@Composable
private fun QiraatTab(part: AyahPart) {
    val font = rememberQuranFont()
    AyahWords(part, part.content.qiraatWords) { word, sections ->
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuotedWord(word, font)
            QiraatView(sections)
        }
    }
}

/** القراءات of one word: each section under its title, each reader in tint before the reading. */
@Composable
internal fun QiraatView(sections: List<QiraatSection>) {
    val colors = AyWaBayanThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sections.forEach { section ->
            section.title?.let {
                Text(text = it, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.tafsirReference)
            }
            section.entries.forEach { entry ->
                val text =
                    buildAnnotatedString {
                        entry.reader?.let { reader ->
                            withStyle(SpanStyle(color = colors.tint, fontWeight = FontWeight.SemiBold)) {
                                append(reader)
                            }
                            append(": ")
                        }
                        append(entry.reading)
                    }
                Text(text = text, fontSize = StudyBodyFontSize, lineHeight = StudyBodyLineHeight, color = colors.text)
            }
        }
    }
}

/** إعراب الآية: word by word, or the ayah's own i'rab; chips switch when the ayah has both. */
@Composable
private fun IrabTab(
    part: AyahPart,
    actions: StudyPanelActions,
) {
    val content = part.content
    val sources = content.irabSources
    val source = part.irabSource ?: return
    val chips: (@Composable () -> Unit)? =
        if (sources.size > 1) {
            {
                StudyChips(
                    labels = sources.map { stringResource(it.title) },
                    selectedIndex = sources.indexOf(source),
                    onSelect = { actions.selectIrabSource(sources[it]) },
                )
            }
        } else {
            null
        }
    when (source) {
        IrabSource.WORDS -> WordList(part, chips) { it.irab.present() }
        IrabSource.AYAH -> AyahText(part, content.study?.irab.present(), chips)
    }
}

/**
 * One card listing [text] of every word that has it, each under the word. The Surah app's التصريف texts already
 * open with the word in braces, so those are not given a second title.
 */
@Composable
private fun WordList(
    part: AyahPart,
    choices: (@Composable () -> Unit)? = null,
    text: (WordStudy) -> String?,
) {
    val font = rememberQuranFont()
    val styles = rememberStudyTextStyles()
    val entries = part.content.words.mapNotNull { word -> text(word)?.let { word to it } }
    AyahWords(part, entries, choices) { word, body ->
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!body.trimStart().startsWith('{')) QuotedWord(word, font)
            StudyTextBlock(body, styles = styles)
        }
    }
}

/** The word an entry is about, in the reference colour and the Hafs font. */
@Composable
private fun QuotedWord(
    word: WordStudy,
    font: FontFamily,
) {
    Text(
        text = word.displayText,
        fontFamily = font,
        fontSize = 22.sp,
        lineHeight = 40.sp,
        color = AyWaBayanThemeTokens.colors.tafsirReference,
    )
}

internal val AyahTab.title: StringResource
    get() =
        when (this) {
            AyahTab.MUKHTASAR -> Res.string.study_tab_mukhtasar
            AyahTab.TAFSIR -> Res.string.study_tab_tafsir
            AyahTab.TAJWEED -> Res.string.study_tab_tajweed
            AyahTab.QIRAAT -> Res.string.study_tab_qiraat
            AyahTab.SARF -> Res.string.study_tab_sarf
            AyahTab.IRAB -> Res.string.study_tab_irab
            AyahTab.NOZOOL -> Res.string.study_tab_nozool
        }

private val IrabSource.title: StringResource
    get() =
        when (this) {
            IrabSource.WORDS -> Res.string.study_irab_words
            IrabSource.AYAH -> Res.string.study_irab_ayah
        }
