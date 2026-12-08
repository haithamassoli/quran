package io.github.haithamassoli44.quran.ui.surahdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.haithamassoli44.quran.core.SurahInfo
import io.github.haithamassoli44.quran.ui.components.BackButton
import io.github.haithamassoli44.quran.ui.components.displayName
import io.github.haithamassoli44.quran.ui.components.isArabicUi
import io.github.haithamassoli44.quran.ui.components.localizedLabel
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.ayah_count
import io.github.haithamassoli44.quran.ui.resources.bookmark_add
import io.github.haithamassoli44.quran.ui.resources.bookmark_remove
import io.github.haithamassoli44.quran.ui.resources.detail_ayahs
import io.github.haithamassoli44.quran.ui.resources.detail_number
import io.github.haithamassoli44.quran.ui.resources.detail_revelation
import io.github.haithamassoli44.quran.ui.resources.ic_bookmark
import io.github.haithamassoli44.quran.ui.resources.ic_bookmark_border
import io.github.haithamassoli44.quran.ui.resources.surah_not_found
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun SurahDetailScreen(
    surahNumber: Int,
    onBack: () -> Unit,
    viewModel: SurahDetailViewModel = koinViewModel { parametersOf(surahNumber) },
) {
    val surah = viewModel.surah
    val isBookmarked by viewModel.isBookmarked.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(surah?.displayName().orEmpty()) },
                navigationIcon = { BackButton(onClick = onBack) },
                actions = {
                    if (surah != null) {
                        IconButton(onClick = viewModel::toggleBookmark) {
                            BookmarkIcon(isBookmarked = isBookmarked, withDescription = true)
                        }
                    }
                },
            )
        },
    ) { contentPadding ->
        if (surah == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(contentPadding).padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(Res.string.surah_not_found), textAlign = TextAlign.Center)
            }
        } else {
            SurahDetailContent(
                surah = surah,
                isBookmarked = isBookmarked,
                onToggleBookmark = viewModel::toggleBookmark,
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
            )
        }
    }
}

@Composable
private fun SurahDetailContent(
    surah: SurahInfo,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = surah.nameArabic,
                style = MaterialTheme.typography.displayMedium.copy(textDirection = TextDirection.Content),
                textAlign = TextAlign.Center,
            )
            if (!isArabicUi()) {
                Text(text = surah.nameTransliterated, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = surah.nameEnglish,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            MetadataRow(label = stringResource(Res.string.detail_number), value = surah.number.toString())
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            MetadataRow(
                label = stringResource(Res.string.detail_ayahs),
                value = pluralStringResource(Res.plurals.ayah_count, surah.ayahCount, surah.ayahCount),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            MetadataRow(
                label = stringResource(Res.string.detail_revelation),
                value = surah.revelationPlace.localizedLabel(),
            )
        }

        FilledTonalButton(onClick = onToggleBookmark) {
            BookmarkIcon(
                isBookmarked = isBookmarked,
                withDescription = false,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text(stringResource(if (isBookmarked) Res.string.bookmark_remove else Res.string.bookmark_add))
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MetadataRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.titleMedium)
    }
}

/** @param withDescription `false` when the icon sits next to a text label that already says the same. */
@Composable
private fun BookmarkIcon(
    isBookmarked: Boolean,
    withDescription: Boolean,
    modifier: Modifier = Modifier,
) {
    Icon(
        painter = painterResource(if (isBookmarked) Res.drawable.ic_bookmark else Res.drawable.ic_bookmark_border),
        contentDescription =
            if (withDescription) {
                stringResource(if (isBookmarked) Res.string.bookmark_remove else Res.string.bookmark_add)
            } else {
                null
            },
        modifier = modifier,
    )
}
