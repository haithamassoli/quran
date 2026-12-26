package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.data.settings.WordMark
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkDot
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asQuranWord
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.practice_mark_label
import com.haithamassoli.aywabayan.ui.resources.practice_marks
import com.haithamassoli.aywabayan.ui.resources.practice_no_marks
import com.haithamassoli.aywabayan.ui.resources.practice_unmark
import com.haithamassoli.aywabayan.ui.resources.tools_review
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Every marked word of the mushaf, in reading order. A row names the word itself (from the study data, when it
 * has it), its surah, ayah and page; a tap opens the page, the cross removes the mark.
 */
@Composable
internal fun MarksSheet(
    practice: Memorization,
    navigate: (Int) -> Unit,
    review: () -> Unit,
    close: () -> Unit,
) {
    val marks =
        practice.options.marks.entries
            .mapNotNull { (key, mark) -> MarkedWord.of(key, mark) }
            .sortedWith(compareBy({ it.word.ayah }, { it.word.word }))
    val texts = rememberWordTexts(marks.map { it.word })
    PracticeSheet(Res.string.practice_marks, close) {
        TextButton(onClick = {
            close()
            review()
        }) {
            Text(stringResource(Res.string.tools_review))
        }
        if (marks.isEmpty()) {
            Text(stringResource(Res.string.practice_no_marks), color = AyWaBayanThemeTokens.colors.secondaryText)
        }
        // A long list takes the rest of the open sheet and scrolls there, a short one only its own height.
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(marks, key = { it.key }) { marked ->
                MarkRow(
                    marked,
                    texts[marked.word],
                    remove = { practice.marks.remove(marked.key) },
                    Modifier.animateItem(),
                ) {
                    close()
                    navigate(marked.page)
                }
            }
        }
    }
}

@Composable
private fun MarkRow(
    marked: MarkedWord,
    text: String?,
    remove: () -> Unit,
    modifier: Modifier = Modifier,
    open: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = open)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MarkDot(marked.color)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            text?.let { Text(it, style = MaterialTheme.typography.titleMedium.asQuranWord()) }
            Text(
                stringResource(
                    Res.string.practice_mark_label,
                    marked.word.ayah.surahInfo.nameArabic,
                    marked.word.ayah.ayah
                        .toArabicIndicDigits(),
                    marked.page.toArabicIndicDigits(),
                ),
                color = colors.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        IconButton(onClick = remove, shapes = IconButtonDefaults.shapes()) {
            Icon(
                painterResource(Res.drawable.ic_study_close),
                stringResource(Res.string.practice_unmark),
                Modifier.size(20.dp),
                tint = colors.secondaryText,
            )
        }
    }
}

private class MarkedWord(
    val key: String,
    val word: WordRef,
    val page: Int,
    val color: MarkColor,
) {
    companion object {
        fun of(
            key: String,
            mark: WordMark,
        ): MarkedWord? {
            val ayah = AyahKey.parse(key.substringBeforeLast(':')) ?: return null
            val word = key.substringAfterLast(':').toIntOrNull()?.takeIf { it >= 1 }
            return word?.let { MarkedWord(key, WordRef(ayah, it), mark.page, mark.color) }
        }
    }
}
