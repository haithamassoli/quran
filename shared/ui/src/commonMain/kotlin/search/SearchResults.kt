package com.haithamassoli.aywabayan.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.FadingText
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.search_clear
import com.haithamassoli.aywabayan.ui.resources.search_failed
import com.haithamassoli.aywabayan.ui.resources.search_hint
import com.haithamassoli.aywabayan.ui.resources.search_no_results
import com.haithamassoli.aywabayan.ui.resources.search_section
import com.haithamassoli.aywabayan.ui.resources.search_section_ayahs
import com.haithamassoli.aywabayan.ui.resources.search_section_juz
import com.haithamassoli.aywabayan.ui.resources.search_section_pages
import com.haithamassoli.aywabayan.ui.resources.search_section_quarters
import com.haithamassoli.aywabayan.ui.resources.search_section_surahs
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * The results of the reader's search, in Ayah's `SearchResultsView` layout: a 14 sp header per group with its
 * count, then one `index_simple_row_item` per hit.
 */

@Composable
internal fun ResultList(
    sections: List<SearchSection>,
    onOpen: (SearchHit) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val hafs = rememberPackFont(PackFont.HAFS) ?: FontFamily.Default
    val listState = rememberLazyListState()
    // A new query starts at its first result, not where the previous list was scrolled to.
    LaunchedEffect(sections) { listState.scrollToItem(0) }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(colors.groupedBackground),
        contentPadding = WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues(),
    ) {
        sections.forEach { section(it, hafs, onOpen) }
    }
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
    items(section.hits, key = { it.key }, contentType = { it::class }) { hit ->
        HitRow(hit, hafs, onClick = { onOpen(hit) })
    }
}

/** «الآيات (٧٥)»: Ayah's `header` layout, 14 sp tertiary text. */
@Composable
private fun SectionHeader(
    label: StringResource,
    count: Int,
) {
    Text(
        text = stringResource(Res.string.search_section, stringResource(label), count.toArabicIndicDigits()),
        color = AyWaBayanThemeTokens.colors.tertiaryText,
        fontSize = 14.sp,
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
    onClick: () -> Unit,
) {
    val pageNumber = hit.page.toArabicIndicDigits()
    when (hit) {
        is SearchHit.Page -> {
            HitLayout(
                title = stringResource(Res.string.reader_page_number, pageNumber),
                trailing = hit.surahNames.joinToString(SURAH_SEPARATOR),
                onClick = onClick,
            )
        }

        is SearchHit.Surah -> {
            HitLayout(
                title = hit.surah.nameArabic,
                trailing = pageNumber,
                onClick = onClick,
                subtitle = hit.surah.nameTransliterated,
            )
        }

        is SearchHit.Juz -> {
            HitLayout(
                title = hit.juz.title,
                trailing = pageNumber,
                onClick = onClick,
                quranText = hit.text,
                hafs = hafs,
            )
        }

        is SearchHit.Ayah -> {
            HitLayout(
                title = hit.ayah.key.arabicReference(),
                trailing = pageNumber,
                onClick = onClick,
                quranText = hit.ayah.text,
                hafs = hafs,
            )
        }

        is SearchHit.Quarter -> {
            HitLayout(
                title = hit.quarter.title,
                trailing = pageNumber,
                onClick = onClick,
                quranText = hit.quarter.startText,
                hafs = hafs,
            )
        }
    }
}

/**
 * Ayah's `index_simple_row_item`: 16 dp padding on `secondary_grouped_background`; a 15 sp bold title with the
 * page (or the surahs of a page) in secondary text at the other end; then, 8 dp below, the Quran text in the Hafs
 * font at 18 sp, or a small Latin subtitle.
 */
@Composable
private fun HitLayout(
    title: String,
    trailing: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    quranText: String? = null,
    hafs: FontFamily = FontFamily.Default,
) {
    val colors = AyWaBayanThemeTokens.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.secondaryGroupedBackground)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FadingText(
                text = title,
                color = colors.text,
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(16.dp))
            Text(text = trailing, color = colors.secondaryText, fontSize = 15.sp, maxLines = 1)
        }
        if (subtitle != null) {
            Text(text = subtitle, color = colors.secondaryText, fontSize = 13.sp, maxLines = 1)
        }
        if (quranText != null) {
            Spacer(Modifier.size(8.dp))
            Text(
                text = quranText.withoutQuranMarks(),
                color = colors.secondaryText,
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
