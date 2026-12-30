package com.haithamassoli.aywabayan.ui.study.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import com.haithamassoli.aywabayan.core.study.SurahStatistics
import com.haithamassoli.aywabayan.core.study.WordStudy
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.study_none
import com.haithamassoli.aywabayan.ui.resources.study_root_ayahs
import com.haithamassoli.aywabayan.ui.resources.study_root_count
import com.haithamassoli.aywabayan.ui.resources.study_root_rank
import com.haithamassoli.aywabayan.ui.resources.study_root_surahs
import com.haithamassoli.aywabayan.ui.resources.study_stats_about
import com.haithamassoli.aywabayan.ui.resources.study_stats_ayah_count
import com.haithamassoli.aywabayan.ui.resources.study_stats_ayahs
import com.haithamassoli.aywabayan.ui.resources.study_stats_frequent_letter
import com.haithamassoli.aywabayan.ui.resources.study_stats_frequent_words
import com.haithamassoli.aywabayan.ui.resources.study_stats_harakat
import com.haithamassoli.aywabayan.ui.resources.study_stats_harakat_count
import com.haithamassoli.aywabayan.ui.resources.study_stats_harakat_every_ayah
import com.haithamassoli.aywabayan.ui.resources.study_stats_harakat_missing
import com.haithamassoli.aywabayan.ui.resources.study_stats_length
import com.haithamassoli.aywabayan.ui.resources.study_stats_letter_count
import com.haithamassoli.aywabayan.ui.resources.study_stats_letters
import com.haithamassoli.aywabayan.ui.resources.study_stats_letters_every_ayah
import com.haithamassoli.aywabayan.ui.resources.study_stats_letters_missing
import com.haithamassoli.aywabayan.ui.resources.study_stats_longest_word
import com.haithamassoli.aywabayan.ui.resources.study_stats_opening
import com.haithamassoli.aywabayan.ui.resources.study_stats_order
import com.haithamassoli.aywabayan.ui.resources.study_stats_period
import com.haithamassoli.aywabayan.ui.resources.study_stats_repeated_ayahs
import com.haithamassoli.aywabayan.ui.resources.study_stats_unique_ayahs
import com.haithamassoli.aywabayan.ui.resources.study_stats_word_count
import com.haithamassoli.aywabayan.ui.resources.study_stats_words
import com.haithamassoli.aywabayan.ui.resources.study_word_ayahs
import com.haithamassoli.aywabayan.ui.resources.study_word_count
import com.haithamassoli.aywabayan.ui.resources.study_word_rank
import com.haithamassoli.aywabayan.ui.resources.study_word_root
import com.haithamassoli.aywabayan.ui.resources.study_word_surahs
import com.haithamassoli.aywabayan.ui.study.present
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// The statistics of الكلمة and علوم السورة.

/** إحصائيات الكلمة: the word form and its root, how often and where they occur, and this occurrence's rank. */
@Composable
internal fun WordStatistics(study: WordStudy) {
    val rows =
        listOf(
            Res.string.study_word_count to study.wordFrequency?.toArabicIndicDigits(),
            Res.string.study_word_surahs to study.wordSurahCount?.toArabicIndicDigits(),
            Res.string.study_word_ayahs to study.wordAyahCount?.toArabicIndicDigits(),
            Res.string.study_word_rank to study.wordRank?.toArabicIndicDigits(),
            Res.string.study_word_root to study.root.present(),
            Res.string.study_root_count to study.rootFrequency?.toArabicIndicDigits(),
            Res.string.study_root_surahs to study.rootSurahCount?.toArabicIndicDigits(),
            Res.string.study_root_ayahs to study.rootAyahCount?.toArabicIndicDigits(),
            Res.string.study_root_rank to study.rootRank?.toArabicIndicDigits(),
        )
    Column { StatRows(rows.filter { (_, value) -> value != null }) }
}

/** إحصائيات السورة in five titled cards. */
@Composable
internal fun SurahStatisticsCards(stats: SurahStatistics) {
    StatsCard(
        Res.string.study_stats_about,
        listOf(
            Res.string.study_stats_order to stats.revelationOrder.toArabicIndicDigits(),
            Res.string.study_stats_period to stats.period,
            Res.string.study_stats_length to stats.lengthClass,
            Res.string.study_stats_opening to stats.opening,
        ),
    )
    StatsCard(
        Res.string.study_stats_ayahs,
        listOf(
            Res.string.study_stats_ayah_count to stats.ayahCount.toArabicIndicDigits(),
            Res.string.study_stats_unique_ayahs to stats.uniqueAyahCount?.toArabicIndicDigits(),
            Res.string.study_stats_repeated_ayahs to listed(stats.repeatedAyahs),
        ),
    )
    StatsCard(
        Res.string.study_stats_words,
        listOf(
            Res.string.study_stats_word_count to stats.wordCount?.toArabicIndicDigits(),
            Res.string.study_stats_longest_word to stats.longestWord,
            Res.string.study_stats_frequent_words to listed(stats.mostFrequentWords),
        ),
    )
    StatsCard(
        Res.string.study_stats_letters,
        listOf(
            Res.string.study_stats_letter_count to stats.letterCount?.toArabicIndicDigits(),
            Res.string.study_stats_letters_missing to listed(stats.lettersMissing),
            Res.string.study_stats_letters_every_ayah to listed(stats.lettersInEveryAyah),
            Res.string.study_stats_frequent_letter to stats.mostFrequentLetter,
        ),
    )
    StatsCard(
        Res.string.study_stats_harakat,
        listOf(
            Res.string.study_stats_harakat_count to stats.harakatCount?.toArabicIndicDigits(),
            Res.string.study_stats_harakat_missing to listed(stats.harakatMissing),
            Res.string.study_stats_harakat_every_ayah to listed(stats.harakatInEveryAyah),
        ),
    )
}

/**
 * A `/`-separated source list («ز/ض/ظ») as «ز، ض، ظ», its numbers (the repeated ayahs) in Arabic-Indic digits; `null`
 * when nothing is in it.
 */
private fun listed(value: String?): String? =
    value
        ?.split('/')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.ifEmpty { null }
        ?.joinToString("، ")
        ?.withArabicIndicDigits()

@Composable
private fun StatsCard(
    title: StringResource,
    rows: List<Pair<StringResource, String?>>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(title),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = AyWaBayanThemeTokens.colors.secondaryText,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
        GroupedCard { StatRows(rows) }
    }
}

/** Each label with its value. A missing one reads «لا يوجد», as in the Surah app. */
@Composable
private fun ColumnScope.StatRows(rows: List<Pair<StringResource, String?>>) {
    rows.forEachIndexed { index, (label, value) ->
        if (index > 0) CardDivider()
        StatRow(stringResource(label), value ?: stringResource(Res.string.study_none))
    }
}

/** A label at the start and its value in tint at the end; a long value wraps under its own width. */
@Composable
private fun StatRow(
    label: String,
    value: String,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, fontSize = 16.sp, color = colors.text, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.tint,
            // The end of the right-to-left row. TextAlign.End would follow the text's own direction (see AyWaBayanTheme)
            // and push a wrapped value that starts with a Latin letter to the right.
            textAlign = TextAlign.Left,
            // All of its half: a short value that took only its own width would stand in the middle of the row.
            modifier = Modifier.weight(1f),
        )
    }
}
