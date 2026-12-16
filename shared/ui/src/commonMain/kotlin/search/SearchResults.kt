package com.haithamassoli.aywabayan.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.components.FadingText
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.safeSides
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.search_all
import com.haithamassoli.aywabayan.ui.resources.search_section
import com.haithamassoli.aywabayan.ui.resources.search_section_ayahs
import com.haithamassoli.aywabayan.ui.resources.search_section_juz
import com.haithamassoli.aywabayan.ui.resources.search_section_pages
import com.haithamassoli.aywabayan.ui.resources.search_section_quarters
import com.haithamassoli.aywabayan.ui.resources.search_section_surahs
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ResultList(
    sections: List<SearchSection>,
    onOpen: (SearchHit) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val hafs = rememberPackFont(PackFont.HAFS) ?: FontFamily.Default
    // Keep the filter local to this result set. A different search starts with every match visible.
    key(sections) {
        var selected by remember { mutableStateOf<SearchSectionKind?>(null) }
        Column(Modifier.fillMaxSize().background(colors.groupedBackground)) {
            if (sections.size > 1) {
                ResultFilters(sections, selected) { selected = it }
            }
            key(selected) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding =
                        WindowInsets.navigationBars
                            .union(WindowInsets.ime)
                            .union(WindowInsets.safeSides)
                            .asPaddingValues(),
                ) {
                    sections.forEach {
                        if (selected == null || it.kind == selected) section(it, hafs, onOpen)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultFilters(
    sections: List<SearchSection>,
    selected: SearchSectionKind?,
    onSelect: (SearchSectionKind?) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            ResultFilter(stringResource(Res.string.search_all), selected == null) { onSelect(null) }
        }
        items(sections, key = { it.kind.name }) { section ->
            ResultFilter(stringResource(section.kind.label), selected == section.kind) { onSelect(section.kind) }
        }
    }
}

@Composable
private fun ResultFilter(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shapes = FilterChipDefaults.shapes(),
        modifier = Modifier.semantics { role = Role.RadioButton },
        colors =
            FilterChipDefaults.filterChipColors(
                containerColor = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
                labelColor = scheme.onSurface,
                selectedContainerColor = scheme.primary,
                selectedLabelColor = scheme.onPrimary,
            ),
    )
}

private fun LazyListScope.section(
    section: SearchSection,
    hafs: FontFamily,
    onOpen: (SearchHit) -> Unit,
) {
    item(key = "header-${section.kind}", contentType = "header") {
        SectionHeader(section.kind.label, section.hits.size)
    }
    // By kind: only ayah, juz and quarter rows have Quran text under their title, so a slot is reused for a row of
    // the same layout.
    itemsIndexed(section.hits, key = { _, hit -> hit.key }, contentType = { _, hit -> hit::class }) { index, hit ->
        SegmentedListItem(
            onClick = { onOpen(hit) },
            shapes = ListItemDefaults.segmentedShapes(index, section.hits.size),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp),
            colors =
                ListItemDefaults.segmentedColors(
                    containerColor = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
                ),
        ) {
            HitRow(hit, hafs)
        }
    }
}

@Composable
private fun SectionHeader(
    label: StringResource,
    count: Int,
) {
    Text(
        text = stringResource(Res.string.search_section, stringResource(label), count.toArabicIndicDigits()),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmallEmphasized,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { heading() },
    )
}

@Composable
private fun HitRow(
    hit: SearchHit,
    hafs: FontFamily,
) {
    val pageNumber = hit.page.toArabicIndicDigits()
    when (hit) {
        is SearchHit.Page -> {
            HitLayout(
                title = stringResource(Res.string.reader_page_number, pageNumber),
                trailing = hit.surahNames.joinToString(SURAH_SEPARATOR),
            )
        }

        is SearchHit.Surah -> {
            HitLayout(
                title = hit.surah.nameArabic,
                trailing = pageNumber,
                subtitle = hit.surah.nameTransliterated,
            )
        }

        is SearchHit.Juz -> {
            HitLayout(
                title = hit.juz.title,
                trailing = pageNumber,
                quranText = hit.text,
                hafs = hafs,
            )
        }

        is SearchHit.Ayah -> {
            HitLayout(
                title = hit.ayah.key.arabicReference(),
                trailing = pageNumber,
                quranText = hit.ayah.text,
                hafs = hafs,
            )
        }

        is SearchHit.Quarter -> {
            HitLayout(
                title = hit.quarter.title,
                trailing = pageNumber,
                quranText = hit.quarter.startText,
                hafs = hafs,
            )
        }
    }
}

/** Keep excerpts full-width below the page number. */
@Composable
private fun HitLayout(
    title: String,
    trailing: String,
    subtitle: String? = null,
    quranText: String? = null,
    hafs: FontFamily = FontFamily.Default,
) {
    val colors = AyWaBayanThemeTokens.colors
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FadingText(
                text = title,
                color = colors.text,
                style = MaterialTheme.typography.titleMediumEmphasized,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(16.dp))
            Text(text = trailing, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, maxLines = 1)
        }
        if (subtitle != null) {
            Text(text = subtitle, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, maxLines = 1)
        }
        if (quranText != null) {
            Spacer(Modifier.size(8.dp))
            Text(
                text = quranText.withoutQuranMarks(),
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = hafs,
                fontSize = 18.sp,
                lineHeight = 36.sp,
            )
        }
    }
}

private val SearchSectionKind.label: StringResource
    get() =
        when (this) {
            SearchSectionKind.PAGES -> Res.string.search_section_pages
            SearchSectionKind.SURAHS -> Res.string.search_section_surahs
            SearchSectionKind.JUZ -> Res.string.search_section_juz
            SearchSectionKind.AYAHS -> Res.string.search_section_ayahs
            SearchSectionKind.QUARTERS -> Res.string.search_section_quarters
        }

private const val SURAH_SEPARATOR = " · "
