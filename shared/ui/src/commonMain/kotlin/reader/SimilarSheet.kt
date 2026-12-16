package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.SimilarPassages
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.search.SearchRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.sheetWindowInsets
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.similar_count
import com.haithamassoli.aywabayan.ui.resources.similar_empty
import com.haithamassoli.aywabayan.ui.resources.similar_hint
import com.haithamassoli.aywabayan.ui.resources.similar_none_saved
import com.haithamassoli.aywabayan.ui.resources.similar_page
import com.haithamassoli.aywabayan.ui.resources.similar_pair
import com.haithamassoli.aywabayan.ui.resources.similar_saved
import com.haithamassoli.aywabayan.ui.resources.similar_title
import com.haithamassoli.aywabayan.ui.resources.study_back
import com.haithamassoli.aywabayan.ui.resources.study_close
import com.haithamassoli.aywabayan.ui.resources.study_forward
import com.haithamassoli.aywabayan.ui.study.StudyTabRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

internal class ComparisonRequest(
    val start: AyahKey?,
)

internal fun Memorization.compare(ayah: AyahKey? = null) {
    if (recitation.phase != Recitation.Phase.IDLE) return
    playing = false
    comparison = ComparisonRequest(ayah)
}

/** Only references and the mnemonic are persisted. Opening either ayah finds the same saved comparison. */
internal data class VersePair(
    val first: SearchableAyah,
    val second: SearchableAyah,
) {
    val id = listOf(first.key, second.key).sorted().joinToString("|")

    @Composable
    fun label() = stringResource(Res.string.similar_pair, recitationPlace(first.key), recitationPlace(second.key))
}

internal class PageComparisons(
    rows: List<SearchableAyah>,
    page: Set<AyahKey>,
) {
    private val byKey = rows.associateBy { it.key }
    val groups =
        buildMap {
            val index = SimilarPassages(rows.map { it.text })
            rows.forEachIndexed { i, row ->
                if (row.key in page) {
                    val pairs = index.matches(i).map { VersePair(row, rows[it]) }
                    if (pairs.isNotEmpty()) put(row.key, pairs)
                }
            }
        }

    fun following(key: AyahKey) = byKey[AyahKey.of(key.surah, key.ayah + 1)]

    fun saved(ids: Set<String>) =
        ids.mapNotNull { id ->
            val a = byKey[AyahKey.parse(id.substringBefore('|'))]
            val b = byKey[AyahKey.parse(id.substringAfter('|'))]
            if (a != null && b != null && a != b) VersePair(a, b) else null
        }
}

@Composable
internal fun SimilarSheet(practice: Memorization) {
    val search = koinInject<SearchRepository>()
    val logger = koinInject<Logger>()
    var retry by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val data by produceState<PageComparisons?>(null, practice, retry) {
        failed = false
        val keys = practice.words.map { it.ayah }.toSet()
        value =
            logger.loadOrNull("similar passages") {
                val rows = search.searchableAyahs()
                withContext(Dispatchers.Default) { PageComparisons(rows, keys) }
            }
        failed = value == null
    }
    ModalBottomSheet(
        onDismissRequest = { practice.comparison = null },
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        contentColor = AyWaBayanThemeTokens.colors.text,
        contentWindowInsets = { sheetWindowInsets() },
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                failed -> TextButton(onClick = { retry++ }) { Text(stringResource(Res.string.pack_retry)) }
                data == null -> CircularProgressIndicator()
                else -> data?.let { ComparisonBrowser(practice, it) }
            }
        }
    }
}

@Composable
private fun ComparisonBrowser(
    practice: Memorization,
    data: PageComparisons,
) {
    var saved by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf(practice.comparison?.start) }
    var position by remember { mutableStateOf(if (source == null) null else 0) }
    val savedPairs = remember(practice.options.comparisons) { data.saved(practice.options.comparisons.keys) }
    val items = if (saved) savedPairs else data.groups[source].orEmpty()
    val current = position
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (current != null) BackButton({ position = null })
            Text(
                stringResource(Res.string.similar_title),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
            )
            TextButton(onClick = { practice.comparison = null }) { Text(stringResource(Res.string.study_close)) }
        }
        val arriving = Modifier.fadesInOn(listOf(source, position, saved))
        if (current == null) {
            StudyTabRow(
                listOf(stringResource(Res.string.similar_page), stringResource(Res.string.similar_saved)),
                if (saved) 1 else 0,
                { saved = it == 1 },
            )
            ComparisonList(data, if (saved) savedPairs else null, arriving) { ayah, index ->
                source = ayah
                position = index
            }
        } else {
            val pair = items.getOrNull(current)
            if (pair == null) {
                Text(stringResource(Res.string.similar_empty), Modifier.padding(20.dp))
            } else {
                if (items.size > 1) ComparisonPager(current, items.size) { position = it }
                key(pair.id) {
                    ComparisonBody(pair, data, saved, practice.options.comparisons[pair.id], arriving) { note ->
                        practice.saveComparison(pair.id, note)
                        if (saved && note == null) position = null
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonList(
    data: PageComparisons,
    saved: List<VersePair>?,
    modifier: Modifier = Modifier,
    open: (AyahKey?, Int) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    LazyColumn(modifier.fillMaxWidth()) {
        if (saved == null) {
            item {
                Text(
                    stringResource(Res.string.similar_hint),
                    Modifier.padding(20.dp),
                    color = colors.secondaryText,
                )
            }
            if (data.groups.isEmpty()) item { Text(stringResource(Res.string.similar_empty), Modifier.padding(20.dp)) }
            items(data.groups.keys.toList()) { ayah ->
                Text(recitationPlace(ayah), Modifier.fillMaxWidth().clickable { open(ayah, 0) }.padding(20.dp, 14.dp))
            }
        } else {
            if (saved.isEmpty()) item { Text(stringResource(Res.string.similar_none_saved), Modifier.padding(20.dp)) }
            items(saved.size) { i ->
                Text(saved[i].label(), Modifier.fillMaxWidth().clickable { open(null, i) }.padding(20.dp, 14.dp))
            }
        }
    }
}

@Composable
private fun ComparisonPager(
    current: Int,
    size: Int,
    move: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        TextButton(
            onClick = { move(current - 1) },
            enabled = current > 0,
        ) { Text(stringResource(Res.string.study_back)) }
        Text(stringResource(Res.string.similar_count, (current + 1).toArabicIndicDigits(), size.toArabicIndicDigits()))
        TextButton(onClick = { move(current + 1) }, enabled = current < size - 1) {
            Text(stringResource(Res.string.study_forward))
        }
    }
}
