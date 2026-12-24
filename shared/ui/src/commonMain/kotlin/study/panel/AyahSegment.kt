package com.haithamassoli.aywabayan.ui.study.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.WordStudy
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.CardSlice
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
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
import com.haithamassoli.aywabayan.ui.study.StudyCardPart
import com.haithamassoli.aywabayan.ui.study.StudyCardPartText
import com.haithamassoli.aywabayan.ui.study.StudyChip
import com.haithamassoli.aywabayan.ui.study.StudyChips
import com.haithamassoli.aywabayan.ui.study.StudyTextBlock
import com.haithamassoli.aywabayan.ui.study.cardParts
import com.haithamassoli.aywabayan.ui.study.present
import com.haithamassoli.aywabayan.ui.study.rememberStudyTextStyles
import com.haithamassoli.aywabayan.ui.study.studyDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AyahSegment(
    ayah: Loadable<AyahPart>,
    actions: StudyPanelActions,
) {
    // Kept here, above the tab's body, which starts anew with each book: the row stays where the reader left it.
    val booksRow = rememberLazyListState()
    SegmentFrame(
        loadable = ayah,
        tabs = { part -> part.tabs.map { stringResource(it.title) } },
        selectedTab = { part -> part.tabs.indexOf(part.selected) },
        onSelectTab = { part, index -> actions.selectAyahTab(part.tabs[index]) },
    ) { part ->
        if (part.selected == AyahTab.TAFSIR) {
            TafsirTab(part, booksRow, actions)
        } else {
            ScrollingBody { AyahTabBody(part, actions) }
        }
    }
}

/** The ayah over the text of the selected tab, for every tab but التفسير ([TafsirTab]). */
@Composable
private fun AyahTabBody(
    part: AyahPart,
    actions: StudyPanelActions,
) {
    part.text?.let { AyahCard(it, part.ayah) }
    when (part.selected) {
        AyahTab.MUKHTASAR -> {
            TextCard(part.content.mukhtasar)
        }

        AyahTab.TAJWEED -> {
            TextCard(
                part.content.study
                    ?.tajweedNotes
                    .present(),
            )
        }

        AyahTab.QIRAAT -> {
            QiraatTab(part.content)
        }

        AyahTab.SARF -> {
            WordList(part.content.words) { it.sarf.present() }
        }

        AyahTab.IRAB -> {
            IrabTab(part, actions)
        }

        AyahTab.NOZOOL -> {
            TextCard(
                part.content.study
                    ?.nozool
                    .present(),
            )
        }

        AyahTab.TAFSIR, null -> {}
    }
}

/**
 * The books of التفسير as chips (only those with text for this ayah), then the chosen book's text. A downloaded book
 * runs to 170k characters for one ayah, so the text is parsed off the main thread and its card is cut into the items
 * of a lazy list, as on the tafsir screen.
 */
@Composable
private fun TafsirTab(
    part: AyahPart,
    booksRow: LazyListState,
    actions: StudyPanelActions,
) {
    val books = part.content.tafsirBooks
    val book = part.tafsirBook ?: return
    val text = part.content.tafsirText(book.id).orEmpty()
    val parts by
        produceState<List<StudyCardPart>?>(null, text) {
            value = withContext(Dispatchers.Default) { studyDocument(text).cardParts() }
        }
    val styles = rememberStudyTextStyles()
    // The saved place is taken up once the text is there: the few items shown before would clamp it to the top, and a
    // reader back from «خيارات الآية» would have to find their line again.
    val listState = if (parts == null) remember { LazyListState() } else rememberLazyListState()
    LazyColumn(Modifier.fillMaxWidth(), state = listState, contentPadding = PaddingValues(vertical = 16.dp)) {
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
        item(key = "author", contentType = "author") {
            TafsirSlice(first = true) {
                Text(text = book.authorArabic, fontSize = 13.sp, color = AyWaBayanThemeTokens.colors.secondaryText)
                Spacer(Modifier.height(8.dp))
            }
        }
        val shown = parts
        if (shown == null) {
            item(key = "parsing", contentType = "parsing") {
                TafsirSlice(last = true) {
                    LoadingIndicator(
                        color = AyWaBayanThemeTokens.colors.tint,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        } else {
            items(shown, key = { it.key }, contentType = { it::class }) { piece ->
                TafsirSlice(last = piece === shown.last()) { StudyCardPartText(piece, styles) }
            }
        }
    }
}

@Composable
private fun TafsirSlice(
    first: Boolean = false,
    last: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    CardSlice(
        first = first,
        last = last,
        color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
        modifier = Modifier.padding(horizontal = 16.dp),
        content = content,
    )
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
        modifier = modifier.fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(books, key = { it.id }) {
            StudyChip(it.nameArabic, checked = it == book, onSelect = { actions.selectTafsirBook(it.id) })
        }
    }
}

/** The words of the ayah whose readers differ, each followed by its القراءات. */
@Composable
private fun QiraatTab(content: AyahContent) {
    GroupedCard {
        content.qiraatWords.forEachIndexed { index, (word, sections) ->
            if (index > 0) CardDivider()
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuotedWord(word)
                QiraatView(sections)
            }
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
    val sources = part.content.irabSources
    val source = part.irabSource ?: return
    if (sources.size > 1) {
        StudyChips(
            labels = sources.map { stringResource(it.title) },
            selectedIndex = sources.indexOf(source),
            onSelect = { actions.selectIrabSource(sources[it]) },
        )
    }
    when (source) {
        IrabSource.WORDS -> {
            WordList(part.content.words) { it.irab.present() }
        }

        IrabSource.AYAH -> {
            TextCard(
                part.content.study
                    ?.irab
                    .present(),
            )
        }
    }
}

/**
 * One card listing [text] of every word that has it, each under the word. The Surah app's التصريف texts already
 * open with the word in braces, so those are not given a second title.
 */
@Composable
private fun WordList(
    words: List<WordStudy>,
    text: (WordStudy) -> String?,
) {
    val entries = words.mapNotNull { word -> text(word)?.let { word to it } }
    GroupedCard {
        entries.forEachIndexed { index, (word, body) ->
            if (index > 0) CardDivider()
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!body.trimStart().startsWith('{')) QuotedWord(word)
                StudyTextBlock(body)
            }
        }
    }
}

/** The word an entry is about, in the reference colour and the Hafs font. */
@Composable
private fun QuotedWord(word: WordStudy) {
    Text(
        text = word.displayText,
        fontFamily = rememberQuranFont(),
        fontSize = 22.sp,
        lineHeight = 40.sp,
        color = AyWaBayanThemeTokens.colors.tafsirReference,
    )
}

private val AyahTab.title: StringResource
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
