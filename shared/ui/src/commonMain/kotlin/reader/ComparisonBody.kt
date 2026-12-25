package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.search.ComparedWord
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.comparePassages
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.DialogTextField
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import com.haithamassoli.aywabayan.ui.resources.saved_save
import com.haithamassoli.aywabayan.ui.resources.similar_confirm
import com.haithamassoli.aywabayan.ui.resources.similar_edit
import com.haithamassoli.aywabayan.ui.resources.similar_end
import com.haithamassoli.aywabayan.ui.resources.similar_identical
import com.haithamassoli.aywabayan.ui.resources.similar_note
import com.haithamassoli.aywabayan.ui.resources.similar_remove
import com.haithamassoli.aywabayan.ui.resources.similar_reveal
import com.haithamassoli.aywabayan.ui.resources.similar_save
import com.haithamassoli.aywabayan.ui.resources.similar_test
import com.haithamassoli.aywabayan.ui.similar.SimilarNotes
import com.haithamassoli.aywabayan.ui.similar.SimilarSource
import org.jetbrains.compose.resources.stringResource

/** Never render an answer in a hidden span: the accessibility tree must also omit it. */
@Composable
internal fun ComparisonBody(
    pair: VersePair,
    data: PageComparisons,
    reviewing: Boolean,
    note: String?,
    modifier: Modifier = Modifier,
    save: (String?) -> Unit,
) {
    val diff = remember(pair) { comparePassages(pair.first.text, pair.second.text) }
    var testing by remember { mutableStateOf(reviewing || diff.identical) }
    var editing by remember { mutableStateOf(false) }
    val notes = remember(pair, data) { data.notes(pair) }
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (diff.identical) Text(stringResource(Res.string.similar_identical), Modifier.padding(horizontal = 20.dp))
        val continuation = diff.identical && !testing
        VerseCard(pair.first, diff.first, testing, continuation, data)
        VerseCard(pair.second, diff.second, testing, continuation, data)
        if (!testing && !note.isNullOrEmpty()) Text(note, Modifier.padding(horizontal = 20.dp))
        // «الضابط» names the very words a test hides.
        if (!testing && notes.isNotEmpty()) {
            GroupedCard { SimilarNotes(notes) }
            SimilarSource(Modifier.padding(horizontal = 20.dp))
        }
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { testing = !testing }) {
                Text(stringResource(if (testing) Res.string.similar_reveal else Res.string.similar_test))
            }
            TextButton(onClick = { editing = true }) {
                Text(stringResource(if (note == null) Res.string.similar_save else Res.string.similar_edit))
            }
        }
    }
    if (editing) {
        ComparisonEditor(pair, note, { editing = false }) {
            editing = false
            save(it)
        }
    }
}

@Composable
internal fun VerseCard(
    row: SearchableAyah,
    words: List<ComparedWord>,
    testing: Boolean,
    continuation: Boolean = false,
    data: PageComparisons? = null,
) {
    val colors = AyWaBayanThemeTokens.colors
    val hafs = rememberQuranFont()
    // The words both verses share stay still. What differs fades in, whether that is the words or their blanks.
    val answers by animateFloatAsState(if (testing) 0f else 1f, MaterialTheme.motionScheme.slowEffectsSpec())
    val shown = (if (testing) 1f - answers else answers).coerceIn(0f, 1f)
    val tint = colors.tint.copy(alpha = colors.tint.alpha * shown)
    val background = colors.tintHighlight.copy(alpha = colors.tintHighlight.alpha * shown)
    val highlight = SpanStyle(background = background, color = tint)
    val blank = SpanStyle(fontFamily = FontFamily.Default, color = tint)
    val text =
        buildAnnotatedString {
            words.forEachIndexed { index, word ->
                if (index > 0) append(' ')
                when {
                    !word.different -> append(word.text)
                    testing -> withStyle(blank) { append("ـــ") }
                    else -> withStyle(highlight) { append(word.text) }
                }
            }
        }
    GroupedCard {
        Column(
            Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .animateContentSize(MaterialTheme.motionScheme.defaultEffectsSpec()),
        ) {
            Text(recitationPlace(row.key), color = colors.tint, style = MaterialTheme.typography.labelLarge)
            Text(text, fontFamily = hafs, fontSize = 23.sp, lineHeight = 42.sp)
            if (continuation) {
                val next = data?.following(row.key)
                if (next == null) {
                    Text(stringResource(Res.string.similar_end))
                } else {
                    Text(recitationPlace(next.key), color = colors.tint, style = MaterialTheme.typography.labelLarge)
                    Text(next.text, fontFamily = hafs, fontSize = 23.sp, lineHeight = 42.sp)
                }
            }
        }
    }
}

@Composable
private fun ComparisonEditor(
    pair: VersePair,
    note: String?,
    close: () -> Unit,
    save: (String?) -> Unit,
) {
    val draft = rememberTextFieldState(note.orEmpty())
    var deleting by remember { mutableStateOf(false) }
    val cancel = { if (deleting) deleting = false else close() }
    AppDialog(
        onDismissRequest = cancel,
        title = { Text(if (deleting) stringResource(Res.string.similar_confirm) else pair.label()) },
        text = {
            if (!deleting) {
                Column {
                    DialogTextField(
                        draft,
                        stringResource(Res.string.similar_note),
                        TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 5),
                    )
                    if (note != null) {
                        TextButton(onClick = { deleting = true }) {
                            Text(stringResource(Res.string.similar_remove), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { save(if (deleting) null else draft.text.toString().trim()) }) {
                Text(stringResource(if (deleting) Res.string.similar_remove else Res.string.saved_save))
            }
        },
        dismissButton = { TextButton(onClick = cancel) { Text(stringResource(Res.string.saved_cancel)) } },
    )
}
