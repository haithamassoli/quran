package io.github.haithamassoli44.quran.ui.study.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.core.study.SurahStatistics
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.core.text.withArabicIndicDigits
import io.github.haithamassoli44.quran.data.pack.PackFont
import io.github.haithamassoli44.quran.ui.designsystem.components.CardDivider
import io.github.haithamassoli44.quran.ui.designsystem.components.GroupedCard
import io.github.haithamassoli44.quran.ui.designsystem.components.isArabicUi
import io.github.haithamassoli44.quran.ui.designsystem.components.localizedNumber
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.pack.rememberPackFont
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.study_count_dani
import io.github.haithamassoli44.quran.ui.resources.study_count_jabari
import io.github.haithamassoli44.quran.ui.resources.study_irab_ayah
import io.github.haithamassoli44.quran.ui.resources.study_irab_words
import io.github.haithamassoli44.quran.ui.resources.study_none
import io.github.haithamassoli44.quran.ui.resources.study_root_ayahs
import io.github.haithamassoli44.quran.ui.resources.study_root_count
import io.github.haithamassoli44.quran.ui.resources.study_root_rank
import io.github.haithamassoli44.quran.ui.resources.study_root_surahs
import io.github.haithamassoli44.quran.ui.resources.study_stats_about
import io.github.haithamassoli44.quran.ui.resources.study_stats_ayah_count
import io.github.haithamassoli44.quran.ui.resources.study_stats_ayahs
import io.github.haithamassoli44.quran.ui.resources.study_stats_frequent_letter
import io.github.haithamassoli44.quran.ui.resources.study_stats_frequent_words
import io.github.haithamassoli44.quran.ui.resources.study_stats_harakat
import io.github.haithamassoli44.quran.ui.resources.study_stats_harakat_count
import io.github.haithamassoli44.quran.ui.resources.study_stats_harakat_every_ayah
import io.github.haithamassoli44.quran.ui.resources.study_stats_harakat_missing
import io.github.haithamassoli44.quran.ui.resources.study_stats_length
import io.github.haithamassoli44.quran.ui.resources.study_stats_letter_count
import io.github.haithamassoli44.quran.ui.resources.study_stats_letters
import io.github.haithamassoli44.quran.ui.resources.study_stats_letters_every_ayah
import io.github.haithamassoli44.quran.ui.resources.study_stats_letters_missing
import io.github.haithamassoli44.quran.ui.resources.study_stats_longest_word
import io.github.haithamassoli44.quran.ui.resources.study_stats_opening
import io.github.haithamassoli44.quran.ui.resources.study_stats_order
import io.github.haithamassoli44.quran.ui.resources.study_stats_period
import io.github.haithamassoli44.quran.ui.resources.study_stats_repeated_ayahs
import io.github.haithamassoli44.quran.ui.resources.study_stats_unique_ayahs
import io.github.haithamassoli44.quran.ui.resources.study_stats_word_count
import io.github.haithamassoli44.quran.ui.resources.study_stats_words
import io.github.haithamassoli44.quran.ui.resources.study_tab_ayah_count
import io.github.haithamassoli44.quran.ui.resources.study_tab_benefits
import io.github.haithamassoli44.quran.ui.resources.study_tab_goals
import io.github.haithamassoli44.quran.ui.resources.study_tab_irab
import io.github.haithamassoli44.quran.ui.resources.study_tab_meaning
import io.github.haithamassoli44.quran.ui.resources.study_tab_mukhtasar
import io.github.haithamassoli44.quran.ui.resources.study_tab_names
import io.github.haithamassoli44.quran.ui.resources.study_tab_nozool
import io.github.haithamassoli44.quran.ui.resources.study_tab_qiraat
import io.github.haithamassoli44.quran.ui.resources.study_tab_rasm
import io.github.haithamassoli44.quran.ui.resources.study_tab_revelation
import io.github.haithamassoli44.quran.ui.resources.study_tab_sarf
import io.github.haithamassoli44.quran.ui.resources.study_tab_stats
import io.github.haithamassoli44.quran.ui.resources.study_tab_tafsir
import io.github.haithamassoli44.quran.ui.resources.study_tab_tajweed
import io.github.haithamassoli44.quran.ui.resources.study_tab_virtues
import io.github.haithamassoli44.quran.ui.resources.study_word_ayahs
import io.github.haithamassoli44.quran.ui.resources.study_word_count
import io.github.haithamassoli44.quran.ui.resources.study_word_rank
import io.github.haithamassoli44.quran.ui.resources.study_word_root
import io.github.haithamassoli44.quran.ui.resources.study_word_surahs
import io.github.haithamassoli44.quran.ui.study.AyahCard
import io.github.haithamassoli44.quran.ui.study.StudyChips
import io.github.haithamassoli44.quran.ui.study.StudyTextBlock
import io.github.haithamassoli44.quran.ui.study.present
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// The bodies of الآية، الصفحة and علوم السورة, and the statistics of الكلمة.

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

@Composable
internal fun PageSegment(page: Loadable<PagePart>) {
    val tabs = listOf(stringResource(PageTab.BENEFITS.title))
    SegmentBody(
        loadable = page,
        tabs = { tabs },
        selectedTab = { 0 },
        onSelectTab = { _, _ -> },
    ) { part ->
        GroupedCard {
            part.benefits.forEachIndexed { index, benefit ->
                if (index > 0) CardDivider()
                Row(Modifier.padding(16.dp)) {
                    Box(
                        Modifier
                            .padding(top = 14.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(QuranThemeTokens.colors.tint),
                    )
                    Spacer(Modifier.width(12.dp))
                    StudyTextBlock(benefit, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun SurahSegment(
    surah: Loadable<SurahPart>,
    actions: StudyPanelActions,
) {
    SegmentBody(
        loadable = surah,
        tabs = { part -> part.tabs.map { stringResource(it.title) } },
        selectedTab = { part -> part.tabs.indexOf(part.selected) },
        onSelectTab = { part, index -> actions.selectSurahTab(part.tabs[index]) },
    ) { part ->
        val study = part.study
        when (part.selected) {
            SurahTab.NAMES -> {
                TextCard(study.names.present())
            }

            SurahTab.REVELATION -> {
                TextCard(study.revelation.present())
            }

            SurahTab.GOALS -> {
                TextCard(study.goals.present())
            }

            SurahTab.VIRTUES -> {
                TextCard(study.virtues.present())
            }

            SurahTab.AYAH_COUNT -> {
                val books = study.ayahCountBooks()
                val book = part.ayahCountBook
                if (books.size > 1 && book != null) {
                    StudyChips(
                        labels = books.map { stringResource(it.title) },
                        selectedIndex = books.indexOf(book),
                        onSelect = { actions.selectAyahCountBook(books[it]) },
                    )
                }
                TextCard(book?.let { study.ayahCountText(it) })
            }

            SurahTab.STATS -> {
                SurahStatisticsCards(study.statistics)
            }

            null -> {
                Unit
            }
        }
    }
}

/** Study text in a card; nothing when [text] is `null`. */
@Composable
private fun TextCard(text: String?) {
    if (text == null) return
    GroupedCard { StudyTextBlock(text, Modifier.padding(16.dp)) }
}

/** إحصائيات الكلمة: the word form and its root, how often and where they occur, and this occurrence's rank. */
@Composable
internal fun WordStatistics(study: WordStudy) {
    Column {
        val rows =
            listOfNotNull(
                study.wordFrequency?.let { Res.string.study_word_count to localizedNumber(it) },
                study.wordSurahCount?.let { Res.string.study_word_surahs to localizedNumber(it) },
                study.wordAyahCount?.let { Res.string.study_word_ayahs to localizedNumber(it) },
                study.wordRank?.let { Res.string.study_word_rank to localizedNumber(it) },
                study.presentRoot?.let { Res.string.study_word_root to it },
                study.rootFrequency?.let { Res.string.study_root_count to localizedNumber(it) },
                study.rootSurahCount?.let { Res.string.study_root_surahs to localizedNumber(it) },
                study.rootAyahCount?.let { Res.string.study_root_ayahs to localizedNumber(it) },
                study.rootRank?.let { Res.string.study_root_rank to localizedNumber(it) },
            )
        rows.forEachIndexed { index, (label, value) ->
            if (index > 0) CardDivider()
            StatRow(stringResource(label), value)
        }
    }
}

/** إحصائيات السورة in five titled cards. Missing values read «لا يوجد», as in the Surah app. */
@Composable
private fun SurahStatisticsCards(stats: SurahStatistics) {
    val none = stringResource(Res.string.study_none)
    StatsCard(
        Res.string.study_stats_about,
        listOf(
            Res.string.study_stats_order to localizedNumber(stats.revelationOrder),
            Res.string.study_stats_period to stats.period,
            Res.string.study_stats_length to (stats.lengthClass ?: none),
            Res.string.study_stats_opening to (stats.opening ?: none),
        ),
    )
    StatsCard(
        Res.string.study_stats_ayahs,
        listOf(
            Res.string.study_stats_ayah_count to localizedNumber(stats.ayahCount),
            Res.string.study_stats_unique_ayahs to countOrNone(stats.uniqueAyahCount),
            Res.string.study_stats_repeated_ayahs to listOrNone(stats.repeatedAyahs),
        ),
    )
    StatsCard(
        Res.string.study_stats_words,
        listOf(
            Res.string.study_stats_word_count to countOrNone(stats.wordCount),
            Res.string.study_stats_longest_word to (stats.longestWord ?: none),
            Res.string.study_stats_frequent_words to listOrNone(stats.mostFrequentWords),
        ),
    )
    StatsCard(
        Res.string.study_stats_letters,
        listOf(
            Res.string.study_stats_letter_count to countOrNone(stats.letterCount),
            Res.string.study_stats_letters_missing to listOrNone(stats.lettersMissing),
            Res.string.study_stats_letters_every_ayah to listOrNone(stats.lettersInEveryAyah),
            Res.string.study_stats_frequent_letter to (stats.mostFrequentLetter ?: none),
        ),
    )
    StatsCard(
        Res.string.study_stats_harakat,
        listOf(
            Res.string.study_stats_harakat_count to countOrNone(stats.harakatCount),
            Res.string.study_stats_harakat_missing to listOrNone(stats.harakatMissing),
            Res.string.study_stats_harakat_every_ayah to listOrNone(stats.harakatInEveryAyah),
        ),
    )
}

@Composable
private fun countOrNone(value: Int?): String =
    value?.let { localizedNumber(it) } ?: stringResource(Res.string.study_none)

/**
 * A `/`-separated source list («ز/ض/ظ») as «ز، ض، ظ»; its numbers (the repeated ayahs) in the UI's digits and
 * separated by the UI's comma.
 */
@Composable
private fun listOrNone(value: String?): String {
    val arabic = isArabicUi()
    val items =
        value
            ?.split('/')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
    if (items.isEmpty()) return stringResource(Res.string.study_none)
    return if (arabic) items.joinToString("، ").withArabicIndicDigits() else items.joinToString(", ")
}

@Composable
private fun StatsCard(
    title: StringResource,
    rows: List<Pair<StringResource, String>>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(title),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = QuranThemeTokens.colors.secondaryText,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
        GroupedCard {
            rows.forEachIndexed { index, (label, value) ->
                if (index > 0) CardDivider()
                StatRow(stringResource(label), value)
            }
        }
    }
}

/** A label at the start and its value in tint at the end; a long value wraps under its own width. */
@Composable
private fun StatRow(
    label: String,
    value: String,
) {
    val colors = QuranThemeTokens.colors
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, fontSize = 16.sp, color = colors.text, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.tint,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

internal val WordTab.title: StringResource
    get() =
        when (this) {
            WordTab.MEANING -> Res.string.study_tab_meaning
            WordTab.QIRAAT -> Res.string.study_tab_qiraat
            WordTab.SARF -> Res.string.study_tab_sarf
            WordTab.IRAB -> Res.string.study_tab_irab
            WordTab.RASM -> Res.string.study_tab_rasm
            WordTab.STATS -> Res.string.study_tab_stats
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

private val PageTab.title: StringResource
    get() =
        when (this) {
            PageTab.BENEFITS -> Res.string.study_tab_benefits
        }

private val SurahTab.title: StringResource
    get() =
        when (this) {
            SurahTab.NAMES -> Res.string.study_tab_names
            SurahTab.REVELATION -> Res.string.study_tab_revelation
            SurahTab.GOALS -> Res.string.study_tab_goals
            SurahTab.VIRTUES -> Res.string.study_tab_virtues
            SurahTab.AYAH_COUNT -> Res.string.study_tab_ayah_count
            SurahTab.STATS -> Res.string.study_tab_stats
        }

private val IrabSource.title: StringResource
    get() =
        when (this) {
            IrabSource.WORDS -> Res.string.study_irab_words
            IrabSource.AYAH -> Res.string.study_irab_ayah
        }

private val AyahCountBook.title: StringResource
    get() =
        when (this) {
            AyahCountBook.DANI -> Res.string.study_count_dani
            AyahCountBook.JABARI -> Res.string.study_count_jabari
        }
