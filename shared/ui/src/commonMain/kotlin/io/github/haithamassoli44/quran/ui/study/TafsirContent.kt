package io.github.haithamassoli44.quran.ui.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.toArabicIndicDigits
import io.github.haithamassoli44.quran.data.pack.PackFont
import io.github.haithamassoli44.quran.ui.components.BackButton
import io.github.haithamassoli44.quran.ui.components.isArabicUi
import io.github.haithamassoli44.quran.ui.pack.rememberPackFont
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.study_tafsir_irab
import io.github.haithamassoli44.quran.ui.resources.study_tafsir_missing
import io.github.haithamassoli44.quran.ui.resources.study_tafsir_nozool
import io.github.haithamassoli44.quran.ui.resources.study_tafsir_title
import io.github.haithamassoli44.quran.ui.resources.study_tafsir_unavailable
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens
import org.jetbrains.compose.resources.stringResource

/**
 * The tafsir screen in the Ayah style: a `quranBars` top bar, the ayah in a card, the sections as scrolling tabs
 * pinned under the bar while the text scrolls, and the selected text in a card.
 */
@Composable
internal fun TafsirContent(
    ayah: AyahKey,
    state: TafsirUiState,
    onSelect: (TafsirSectionKey) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuranThemeTokens.colors
    Scaffold(
        modifier = modifier,
        containerColor = colors.groupedBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(Res.string.study_tafsir_title, ayah.reference(isArabicUi())),
                        fontSize = 22.sp,
                        color = colors.text,
                    )
                },
                navigationIcon = {
                    CompositionLocalProvider(LocalContentColor provides colors.tint) { BackButton(onClick = onBack) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.quranBars),
            )
        },
    ) { padding ->
        when (state) {
            TafsirUiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.tint)
                }
            }

            TafsirUiState.Unavailable -> {
                Text(
                    text = stringResource(Res.string.study_tafsir_unavailable),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(padding).padding(24.dp),
                )
            }

            is TafsirUiState.Loaded -> {
                TafsirBody(ayah, state, onSelect, padding)
            }
        }
    }
}

@Composable
private fun TafsirBody(
    ayah: AyahKey,
    state: TafsirUiState.Loaded,
    onSelect: (TafsirSectionKey) -> Unit,
    padding: PaddingValues,
) {
    val colors = QuranThemeTokens.colors
    LazyColumn(
        // Padding the list itself, not its content, keeps the pinned tab row below the top bar instead of under it.
        modifier = Modifier.padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        state.ayahText?.let { text ->
            item(key = "ayah") { AyahCard(text, ayah, Modifier.padding(top = 16.dp)) }
        }
        stickyHeader(key = "tabs") { SectionTabs(state, onSelect) }
        item(key = state.selected.toString()) {
            val section = state.selectedSection
            GroupedCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (section is TafsirSection.Book) {
                        Text(text = section.book.authorArabic, fontSize = 13.sp, color = colors.secondaryText)
                    }
                    val text = section.text
                    if (text == null) {
                        Text(text = stringResource(Res.string.study_tafsir_missing), color = colors.secondaryText)
                    } else {
                        Text(
                            text = rememberStudyText(text),
                            fontSize = StudyBodyFontSize,
                            lineHeight = StudyBodyLineHeight,
                            color = colors.text,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The ayah in the Hafs font, ending with its number as the ornate medallion printed in the mushaf: the font draws
 * a run of Arabic-Indic digits as that medallion. The no-break space keeps it from wrapping onto a line alone.
 */
@Composable
private fun AyahCard(
    text: String,
    ayah: AyahKey,
    modifier: Modifier = Modifier,
) {
    GroupedCard(modifier) {
        Text(
            text = "$text\u00A0${ayah.ayah.toArabicIndicDigits()}",
            fontFamily = rememberPackFont(PackFont.HAFS),
            fontSize = 24.sp,
            lineHeight = 48.sp,
            textAlign = TextAlign.Center,
            color = QuranThemeTokens.colors.text,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
}

@Composable
private fun SectionTabs(
    state: TafsirUiState.Loaded,
    onSelect: (TafsirSectionKey) -> Unit,
) {
    val colors = QuranThemeTokens.colors
    val selectedIndex = state.sections.indexOfFirst { it.key == state.selected }
    PrimaryScrollableTabRow(
        selectedTabIndex = selectedIndex,
        containerColor = colors.groupedBackground,
        contentColor = colors.tint,
        edgePadding = 16.dp,
        indicator = {
            TabRowDefaults.PrimaryIndicator(
                modifier = Modifier.tabIndicatorOffset(selectedIndex, matchContentSize = true),
                color = colors.tint,
            )
        },
        divider = { CardDivider() },
    ) {
        state.sections.forEach { section ->
            val selected = section.key == state.selected
            Tab(
                selected = selected,
                onClick = { onSelect(section.key) },
                selectedContentColor = colors.tint,
                unselectedContentColor = colors.secondaryText,
                text = {
                    Text(
                        text = section.title(),
                        fontSize = 15.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                },
            )
        }
    }
}

@Composable
private fun TafsirSection.title(): String =
    when (this) {
        is TafsirSection.Book -> book.nameArabic
        is TafsirSection.Irab -> stringResource(Res.string.study_tafsir_irab)
        is TafsirSection.Nozool -> stringResource(Res.string.study_tafsir_nozool)
    }
