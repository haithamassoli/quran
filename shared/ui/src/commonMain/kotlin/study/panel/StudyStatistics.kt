package io.github.haithamassoli44.quran.ui.study.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.core.study.SurahStatistics
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.core.text.withArabicIndicDigits
import io.github.haithamassoli44.quran.ui.designsystem.components.CardDivider
import io.github.haithamassoli44.quran.ui.designsystem.components.GroupedCard
import io.github.haithamassoli44.quran.ui.designsystem.components.isArabicUi
import io.github.haithamassoli44.quran.ui.designsystem.components.localizedNumber
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.resources.Res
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
import io.github.haithamassoli44.quran.ui.resources.study_word_ayahs
import io.github.haithamassoli44.quran.ui.resources.study_word_count
import io.github.haithamassoli44.quran.ui.resources.study_word_rank
import io.github.haithamassoli44.quran.ui.resources.study_word_root
import io.github.haithamassoli44.quran.ui.resources.study_word_surahs
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// The statistics of الكلمة and علوم السورة.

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
internal fun SurahStatisticsCards(stats: SurahStatistics) {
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
            // The end of the right-to-left row. TextAlign.End would follow the text's own direction (see QuranTheme)
            // and push a wrapped English value to the right.
            textAlign = TextAlign.Left,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
