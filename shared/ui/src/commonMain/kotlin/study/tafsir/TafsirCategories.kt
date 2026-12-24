package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.study.TafsirCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.ChoiceChip
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_categories
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_categories_all
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_concise
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_concise_about
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_context
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_context_about
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_easy
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_easy_about
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_extensive
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_extensive_about
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_general
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_general_about
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_language
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_language_about
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_major
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_major_about
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_narrated
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_narrated_about
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_words
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_category_words_about
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// The categories of TafsirShelves (shared/core) in the reader's words, for every list of tafsirs.

internal val TafsirCategory.title: StringResource
    get() =
        when (this) {
            TafsirCategory.EASY -> Res.string.study_tafsir_category_easy
            TafsirCategory.MAJOR -> Res.string.study_tafsir_category_major
            TafsirCategory.CONCISE -> Res.string.study_tafsir_category_concise
            TafsirCategory.NARRATED -> Res.string.study_tafsir_category_narrated
            TafsirCategory.GENERAL -> Res.string.study_tafsir_category_general
            TafsirCategory.EXTENSIVE -> Res.string.study_tafsir_category_extensive
            TafsirCategory.LANGUAGE -> Res.string.study_tafsir_category_language
            TafsirCategory.WORDS -> Res.string.study_tafsir_category_words
            TafsirCategory.CONTEXT -> Res.string.study_tafsir_category_context
        }

/** Which books the category holds, in one line under its title. */
internal val TafsirCategory.about: StringResource
    get() =
        when (this) {
            TafsirCategory.EASY -> Res.string.study_tafsir_category_easy_about
            TafsirCategory.MAJOR -> Res.string.study_tafsir_category_major_about
            TafsirCategory.CONCISE -> Res.string.study_tafsir_category_concise_about
            TafsirCategory.NARRATED -> Res.string.study_tafsir_category_narrated_about
            TafsirCategory.GENERAL -> Res.string.study_tafsir_category_general_about
            TafsirCategory.EXTENSIVE -> Res.string.study_tafsir_category_extensive_about
            TafsirCategory.LANGUAGE -> Res.string.study_tafsir_category_language_about
            TafsirCategory.WORDS -> Res.string.study_tafsir_category_words_about
            TafsirCategory.CONTEXT -> Res.string.study_tafsir_category_context_about
        }

/** «الكل» (`null`) and the categories, one chosen: the list shows its books alone. */
@Composable
internal fun CategoryChips(
    selected: TafsirCategory?,
    onSelect: (TafsirCategory?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(Res.string.study_tafsir_categories)
    LazyRow(
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label }.selectableGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all") {
            ChoiceChip(stringResource(Res.string.study_tafsir_categories_all), selected == null) { onSelect(null) }
        }
        items(TafsirCategory.entries, key = { it.name }) { category ->
            ChoiceChip(stringResource(category.title), selected == category) { onSelect(category) }
        }
    }
}
