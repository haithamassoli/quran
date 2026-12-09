package io.github.haithamassoli44.quran.ui.study.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.data.pack.PackFont
import io.github.haithamassoli44.quran.ui.designsystem.components.CardDivider
import io.github.haithamassoli44.quran.ui.designsystem.components.GroupedCard
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.pack.rememberPackFont
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.study_irab_ayah
import io.github.haithamassoli44.quran.ui.resources.study_irab_words
import io.github.haithamassoli44.quran.ui.resources.study_tab_irab
import io.github.haithamassoli44.quran.ui.resources.study_tab_mukhtasar
import io.github.haithamassoli44.quran.ui.resources.study_tab_nozool
import io.github.haithamassoli44.quran.ui.resources.study_tab_qiraat
import io.github.haithamassoli44.quran.ui.resources.study_tab_sarf
import io.github.haithamassoli44.quran.ui.resources.study_tab_tafsir
import io.github.haithamassoli44.quran.ui.resources.study_tab_tajweed
import io.github.haithamassoli44.quran.ui.study.AyahCard
import io.github.haithamassoli44.quran.ui.study.StudyBodyFontSize
import io.github.haithamassoli44.quran.ui.study.StudyBodyLineHeight
import io.github.haithamassoli44.quran.ui.study.StudyChips
import io.github.haithamassoli44.quran.ui.study.StudyTextBlock
import io.github.haithamassoli44.quran.ui.study.present
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AyahSegment(
    ayah: Loadable<AyahPart>,
    actions: StudyPanelActions,
) {
    SegmentBody(
        loadable = ayah,
        tabs = { part -> part.tabs.map { stringResource(it.title) } },
        selectedTab = { part -> part.tabs.indexOf(part.selected) },
        onSelectTab = { part, index -> actions.selectAyahTab(part.tabs[index]) },
    ) { part ->
        part.text?.let { AyahCard(it, part.ayah) }
        when (part.selected) {
            AyahTab.MUKHTASAR -> {
                TextCard(part.content.mukhtasar)
            }

            AyahTab.TAFSIR -> {
                TafsirTab(part, actions)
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

            null -> {
                Unit
            }
        }
    }
}

/** The books of التفسير as chips (only those with text for this ayah), then the chosen book's text. */
@Composable
private fun TafsirTab(
    part: AyahPart,
    actions: StudyPanelActions,
) {
    val books = part.content.tafsirBooks.filter { part.content.tafsirText(it.id) != null }
    val book = part.tafsirBook ?: return
    if (books.size > 1) {
        StudyChips(
            labels = books.map { it.nameArabic },
            selectedIndex = books.indexOf(book),
            onSelect = { actions.selectTafsirBook(books[it].id) },
        )
    }
    GroupedCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = book.authorArabic, fontSize = 13.sp, color = QuranThemeTokens.colors.secondaryText)
            part.content.tafsirText(book.id)?.let { StudyTextBlock(it) }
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
    val colors = QuranThemeTokens.colors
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
        fontFamily = rememberPackFont(PackFont.HAFS),
        fontSize = 22.sp,
        lineHeight = 40.sp,
        color = QuranThemeTokens.colors.tafsirReference,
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
