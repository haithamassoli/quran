package com.haithamassoli.aywabayan.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirSnippet
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirMatch
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.search_others_few
import com.haithamassoli.aywabayan.ui.resources.search_others_many
import com.haithamassoli.aywabayan.ui.resources.search_others_one
import com.haithamassoli.aywabayan.ui.resources.search_others_two

/** An ayah, the book that speaks of it there, and the sentence that was found. */
@Composable
internal fun MatchRow(match: TafsirMatch) {
    val colors = AyWaBayanThemeTokens.colors
    val accent = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(accent, fontWeight = FontWeight.SemiBold)) { append(match.ayah.arabicReference()) }
                append(" · ")
                append(match.book.nameArabic)
            },
            color = colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            remember(match.snippet, accent) { match.snippet.marked(accent) },
            color = colors.text,
            style = MaterialTheme.typography.bodyLarge,
        )
        if (match.others > 0) {
            Text(
                countString(match.others, OTHERS, match.others.toArabicIndicDigits()),
                color = colors.secondaryText,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** The words found stand out by their weight as well as their colour. */
private fun TafsirSnippet.marked(accent: Color): AnnotatedString =
    buildAnnotatedString {
        if (cutStart) append("…$NO_BREAK")
        val from = length
        append(text)
        highlights.forEach {
            addStyle(
                SpanStyle(accent, fontWeight = FontWeight.Bold),
                from + it.first,
                from + it.last + 1,
            )
        }
        if (cutEnd) append("$NO_BREAK…")
    }

private val OTHERS =
    CountForms(
        one = Res.string.search_others_one,
        two = Res.string.search_others_two,
        few = Res.string.search_others_few,
        many = Res.string.search_others_many,
    )

/** Keeps the ellipsis on the line of the words it cuts. */
private const val NO_BREAK = '\u00A0'
