package com.haithamassoli.aywabayan.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuCheck
import com.haithamassoli.aywabayan.ui.designsystem.components.selectedMenuItemColors
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.search_all_books
import com.haithamassoli.aywabayan.ui.resources.search_all_surahs
import com.haithamassoli.aywabayan.ui.resources.search_books
import com.haithamassoli.aywabayan.ui.resources.search_books_few
import com.haithamassoli.aywabayan.ui.resources.search_books_many
import com.haithamassoli.aywabayan.ui.resources.search_books_two
import com.haithamassoli.aywabayan.ui.resources.search_filter
import com.haithamassoli.aywabayan.ui.resources.search_more_books
import com.haithamassoli.aywabayan.ui.resources.search_surah
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The filters of «في التفاسير»: the books, several at once or all, and one surah or all. */
@Composable
internal fun TafsirFilterChips(
    books: List<TafsirBook>,
    surahs: List<SurahEntry>,
    filters: TafsirFilters,
    onChange: (TafsirFilters) -> Unit,
    onOpenManager: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BooksChip(books, filters.books, onOpenManager) { onChange(filters.copy(books = it)) }
        SurahChip(surahs, filters.surah) { onChange(filters.copy(surah = it)) }
    }
}

@Composable
private fun BooksChip(
    books: List<TafsirBook>,
    chosen: Set<String>,
    onOpenManager: () -> Unit,
    onChange: (Set<String>) -> Unit,
) {
    val label =
        when (chosen.size) {
            0 -> stringResource(Res.string.search_all_books)
            1 -> books.firstOrNull { it.slug in chosen }?.nameArabic.orEmpty()
            else -> countString(chosen.size, BOOKS, chosen.size.toArabicIndicDigits())
        }
    MenuChip(stringResource(Res.string.search_books), label, active = chosen.isNotEmpty(), below = { close ->
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.search_more_books)) },
            shape = MenuDefaults.standaloneItemShape,
            onClick = {
                close()
                onOpenManager()
            },
        )
    }) {
        val count = books.size + 1
        // It stays open: several books are chosen one after the other, over the results they change.
        FilterItem(stringResource(Res.string.search_all_books), chosen.isEmpty(), 0, count) {
            onChange(emptySet())
        }
        books.forEachIndexed { index, book ->
            FilterItem(book.nameArabic, book.slug in chosen, index + 1, count) {
                onChange(if (book.slug in chosen) chosen - book.slug else chosen + book.slug)
            }
        }
    }
}

@Composable
private fun SurahChip(
    surahs: List<SurahEntry>,
    chosen: Int?,
    onChange: (Int?) -> Unit,
) {
    val all = stringResource(Res.string.search_all_surahs)
    val label = surahs.firstOrNull { it.number == chosen }?.nameArabic ?: all
    MenuChip(stringResource(Res.string.search_surah), label, active = chosen != null) { close ->
        FilterItem(all, chosen == null, 0, surahs.size + 1) {
            close()
            onChange(null)
        }
        surahs.forEachIndexed { index, surah ->
            FilterItem(surah.nameArabic, surah.number == chosen, index + 1, surahs.size + 1) {
                close()
                onChange(surah.number)
            }
        }
    }
}

/** A chip that shows what is chosen of [about] and opens the menu to choose it from, with [below] in a group apart. */
@Composable
private fun MenuChip(
    about: String,
    label: String,
    active: Boolean,
    below: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null,
    items: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val description = stringResource(Res.string.search_filter, about, label)
    Box {
        FilterChip(
            selected = active,
            onClick = { open = true },
            label = {
                // The chip's description says it, after what it is about.
                val quiet = Modifier.widthIn(max = 200.dp).clearAndSetSemantics {}
                Text(label, quiet, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            trailingIcon = {
                Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.rotate(DOWN).size(18.dp))
            },
            shapes = FilterChipDefaults.shapes(),
            modifier =
                Modifier.semantics {
                    role = Role.DropdownList
                    contentDescription = description
                },
            colors =
                FilterChipDefaults.filterChipColors(
                    containerColor = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
                    labelColor = scheme.onSurface,
                    selectedContainerColor = scheme.primaryContainer,
                    selectedLabelColor = scheme.onPrimaryContainer,
                    selectedTrailingIconColor = scheme.onPrimaryContainer,
                ),
        )
        DropdownMenuPopup(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShapes(), border = AyWaBayanThemeTokens.colors.edgeStroke) {
                items { open = false }
            }
            if (below != null) {
                Spacer(Modifier.height(MenuDefaults.GroupSpacing))
                DropdownMenuGroup(
                    shapes = MenuDefaults.groupShapes(),
                    border = AyWaBayanThemeTokens.colors.edgeStroke,
                ) {
                    below { open = false }
                }
            }
        }
    }
}

@Composable
private fun FilterItem(
    name: String,
    chosen: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    SelectableDropdownMenuItem(
        selected = chosen,
        colors = selectedMenuItemColors(),
        shapes = MenuDefaults.itemShape(index, count),
        text = { Text(name) },
        trailingContent = { MenuCheck(chosen) },
        onClick = onClick,
    )
}

private val BOOKS =
    CountForms(
        // One is shown by its name.
        one = Res.string.search_books_two,
        two = Res.string.search_books_two,
        few = Res.string.search_books_few,
        many = Res.string.search_books_many,
    )

private const val DOWN = 90f
