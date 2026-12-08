package io.github.haithamassoli44.quran.ui.surahlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.haithamassoli44.quran.core.SurahInfo
import io.github.haithamassoli44.quran.ui.components.displayName
import io.github.haithamassoli44.quran.ui.components.isArabicUi
import io.github.haithamassoli44.quran.ui.components.localizedLabel
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.action_settings
import io.github.haithamassoli44.quran.ui.resources.ayah_count
import io.github.haithamassoli44.quran.ui.resources.ic_bookmark
import io.github.haithamassoli44.quran.ui.resources.ic_close
import io.github.haithamassoli44.quran.ui.resources.ic_search
import io.github.haithamassoli44.quran.ui.resources.ic_settings
import io.github.haithamassoli44.quran.ui.resources.search_clear
import io.github.haithamassoli44.quran.ui.resources.search_no_results
import io.github.haithamassoli44.quran.ui.resources.search_placeholder
import io.github.haithamassoli44.quran.ui.resources.surah_bookmarked
import io.github.haithamassoli44.quran.ui.resources.surah_list_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun SurahListScreen(
    onSurahClick: (surahNumber: Int) -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: SurahListViewModel = koinViewModel(),
) {
    val bookmarkedSurahs by viewModel.bookmarkedSurahs.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.surah_list_title)) },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_settings),
                            contentDescription = stringResource(Res.string.action_settings),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = contentPadding.calculateTopPadding())
                    // Keep the end of the list reachable while the keyboard is open.
                    .consumeWindowInsets(contentPadding)
                    .imePadding(),
        ) {
            SearchField(
                query = viewModel.query,
                onQueryChange = viewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (viewModel.surahs.isEmpty()) {
                NoResults(query = viewModel.query.trim())
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                ) {
                    items(viewModel.surahs, key = { it.number }) { surah ->
                        SurahRow(
                            surah = surah,
                            isBookmarked = surah.number in bookmarkedSurahs,
                            onClick = { onSurahClick(surah.number) },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(stringResource(Res.string.search_placeholder)) },
        leadingIcon = { Icon(painterResource(Res.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_close),
                        contentDescription = stringResource(Res.string.search_clear),
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    )
}

@Composable
private fun SurahRow(
    surah: SurahInfo,
    isBookmarked: Boolean,
    onClick: () -> Unit,
) {
    val ayahCount = pluralStringResource(Res.plurals.ayah_count, surah.ayahCount, surah.ayahCount)
    val showArabicName = !isArabicUi()

    ListItem(
        onClick = onClick,
        leadingContent = { SurahNumber(surah.number) },
        supportingContent = {
            val details = "${surah.revelationPlace.localizedLabel()} · $ayahCount"
            Text(if (showArabicName) "${surah.nameEnglish} · $details" else details)
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isBookmarked) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_bookmark),
                        contentDescription = stringResource(Res.string.surah_bookmarked),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                if (showArabicName) {
                    Text(
                        text = surah.nameArabic,
                        // The name is Arabic inside a left-to-right screen: let the text decide its direction.
                        style = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Content),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
    ) {
        Text(surah.displayName())
    }
}

@Composable
private fun SurahNumber(number: Int) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = number.toString(), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun NoResults(query: String) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.TopCenter) {
        Text(
            text = stringResource(Res.string.search_no_results, query),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
