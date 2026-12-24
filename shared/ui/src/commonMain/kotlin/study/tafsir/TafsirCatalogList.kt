package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.NamedTafsir
import com.haithamassoli.aywabayan.core.study.TafsirCategory
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirSearch
import com.haithamassoli.aywabayan.core.study.TafsirShelves
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.CardRow
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.cardSliceShape
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_open
import com.haithamassoli.aywabayan.ui.resources.downloads_summary
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_search_none
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// The list of the tafsir manager: its books under their categories, or what a search found.

internal typealias ManagedTafsir = Pair<DownloadableTafsir, TafsirDownloadState>

/** The search over the whole catalog, which does not change while the app runs. */
internal val catalogSearch: TafsirSearch by lazy {
    TafsirSearch(DownloadableTafsirs.all.map { NamedTafsir(it.slug, it.nameArabic, it.authorArabic) })
}

/** The books under their categories, or those of the one [chosen]. */
internal fun LazyListScope.shelves(
    books: List<ManagedTafsir>,
    chosen: TafsirCategory?,
    row: @Composable (ManagedTafsir) -> Unit,
) {
    TafsirShelves
        .grouped(books) { it.first.slug }
        .filterKeys { chosen == null || it == chosen }
        .forEach { (category, items) ->
            item(key = "category:$category", contentType = "category") {
                SectionHeader(title = stringResource(category.title), hint = stringResource(category.about))
            }
            bookItems(items, row)
        }
}

/** The books of [found], the best match first, or that there is none. */
internal fun LazyListScope.results(
    found: List<String>,
    books: List<ManagedTafsir>,
    row: @Composable (ManagedTafsir) -> Unit,
) {
    if (found.isEmpty()) {
        item(key = "none") {
            Text(
                text = stringResource(Res.string.study_tafsir_search_none),
                fontSize = 15.sp,
                color = AyWaBayanThemeTokens.colors.secondaryText,
                modifier =
                    Modifier
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        return
    }
    item(key = "results") { Spacer(Modifier.height(16.dp)) }
    val bySlug = books.associateBy { it.first.slug }
    bookItems(found.mapNotNull(bySlug::get), row)
}

/** One card of books, an item each. */
private fun LazyListScope.bookItems(
    books: List<ManagedTafsir>,
    row: @Composable (ManagedTafsir) -> Unit,
) {
    itemsIndexed(books, key = { _, book -> book.first.slug }, contentType = { _, _ -> "book" }) { index, book ->
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = cardSliceShape(first = index == 0, last = index == books.lastIndex),
            color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
        ) {
            Column {
                if (index > 0) CardDivider()
                row(book)
            }
        }
    }
}

@Composable
internal fun DownloadsLink(onClick: () -> Unit) {
    GroupedCard {
        CardRow(
            icon = painterResource(Res.drawable.ic_download_recitation),
            title = stringResource(Res.string.downloads_open),
            subtitle = stringResource(Res.string.downloads_summary),
            onClick = onClick,
        ) {
            Icon(
                painterResource(Res.drawable.ic_study_chevron),
                contentDescription = null,
                tint = AyWaBayanThemeTokens.colors.tertiaryText,
                modifier = Modifier.mirroredInRtl(),
            )
        }
    }
}
