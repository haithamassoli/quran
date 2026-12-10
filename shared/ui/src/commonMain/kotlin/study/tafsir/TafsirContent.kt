package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.isArabicUi
import com.haithamassoli.aywabayan.ui.designsystem.components.reference
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_irab
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_button
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_missing
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_nozool
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_title
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_unavailable
import com.haithamassoli.aywabayan.ui.study.AyahCard
import com.haithamassoli.aywabayan.ui.study.StudyTabRow
import com.haithamassoli.aywabayan.ui.study.StudyTextBlock
import org.jetbrains.compose.resources.painterResource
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
    onOpenManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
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
                actions = {
                    CompositionLocalProvider(LocalContentColor provides colors.tint) {
                        IconButton(onClick = onOpenManager) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_add),
                                contentDescription = stringResource(Res.string.study_tafsir_manager_button),
                                tint = colors.tint,
                            )
                        }
                    }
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
    val colors = AyWaBayanThemeTokens.colors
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
                        StudyTextBlock(text)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTabs(
    state: TafsirUiState.Loaded,
    onSelect: (TafsirSectionKey) -> Unit,
) {
    StudyTabRow(
        titles = state.sections.map { it.title() },
        selectedIndex = state.sections.indexOfFirst { it.key == state.selected },
        onSelect = { onSelect(state.sections[it].key) },
    )
}

@Composable
private fun TafsirSection.title(): String =
    when (this) {
        is TafsirSection.Book -> book.nameArabic
        is TafsirSection.Irab -> stringResource(Res.string.study_tafsir_irab)
        is TafsirSection.Nozool -> stringResource(Res.string.study_tafsir_nozool)
    }
