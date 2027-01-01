package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.haithamassoli.aywabayan.core.text.ArabicNormalizer
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_search
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.listening_search_clear
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A search field over a long list: the surahs and reciters of the listening mode, the downloads. [label] names it
 * for a screen reader, [hint] shows while it is empty.
 */
@Composable
internal fun ListSearchField(
    field: TextFieldState,
    label: String,
    hint: String,
) {
    val scheme = MaterialTheme.colorScheme
    SearchBarDefaults.InputField(
        textFieldState = field,
        searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Collapsed),
        onSearch = {},
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        textStyle = MaterialTheme.typography.bodyLarge,
        colors =
            SearchBarDefaults.inputFieldColors(
                focusedPlaceholderColor = scheme.onSurface.copy(alpha = HINT),
                unfocusedPlaceholderColor = scheme.onSurface.copy(alpha = HINT),
                focusedContainerColor = scheme.surfaceVariant,
                unfocusedContainerColor = scheme.surfaceVariant,
            ),
        // The field announces its label, also once the placeholder has gone.
        placeholder = {
            Text(
                hint,
                Modifier.clearAndSetSemantics {},
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = { Icon(painterResource(Res.drawable.ic_search), null) },
        trailingIcon =
            if (field.text.isEmpty()) {
                null
            } else {
                {
                    IconButton(
                        shapes = IconButtonDefaults.shapes(),
                        onClick = { field.setTextAndPlaceCursorAtEnd("") },
                    ) {
                        Icon(
                            painterResource(Res.drawable.ic_study_close),
                            stringResource(Res.string.listening_search_clear),
                        )
                    }
                }
            },
    )
}

/**
 * The items whose [text], a person's name, holds every word of [query], in their order, however the reader spells
 * hamza or ta marbuta and whether «عبدالله» is typed as one word or two; all of them for an empty query.
 */
internal fun <T> List<T>.matching(
    query: String,
    text: (T) -> String,
): List<T> = NameIndex(this, text).matching(query)

/** [matching] for a list so long that its names are folded once, and not again with every letter typed. */
internal class NameIndex<T>(
    private val items: List<T>,
    text: (T) -> String,
) {
    private val names by lazy { items.map { foldName(text(it)).replace(" ", "") } }

    fun matching(query: String): List<T> {
        val words = foldName(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return items
        return items.filterIndexed { index, _ -> words.all { it in names[index] } }
    }
}

/** Beyond the normalizer's folding, which the search of the mushaf shares: a hamza on its seat is the bare letter. */
private fun foldName(text: String): String = ArabicNormalizer.normalize(text).replace('ئ', 'ي').replace('ؤ', 'و')

/** The placeholder against the field: readable, yet plainly not typed text. */
private const val HINT = 0.76f
