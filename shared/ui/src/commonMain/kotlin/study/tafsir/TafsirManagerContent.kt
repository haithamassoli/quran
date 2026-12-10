package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove_circle
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_delete
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_download
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The tafsir management screen: all 22 downloadable tafsirs in a scrollable list, each with its name, author,
 * size and a download/delete button. The layout mirrors the grouped-card style of the tafsir viewer.
 */
@Composable
internal fun TafsirManagerContent(
    state: TafsirManagerUiState,
    onDownload: (String) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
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
                        text = stringResource(Res.string.study_tafsir_manager_title),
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
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(top = 16.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "card") {
                GroupedCard {
                    state.items.forEachIndexed { index, (tafsir, downloadState) ->
                        if (index > 0) CardDivider()
                        TafsirRow(tafsir, downloadState, onDownload, onDelete)
                    }
                }
            }
        }
    }
}

@Composable
private fun TafsirRow(
    tafsir: DownloadableTafsir,
    state: TafsirDownloadState,
    onDownload: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = tafsir.nameArabic,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.text,
            )
            Text(text = tafsir.authorArabic, fontSize = 13.sp, color = colors.secondaryText, maxLines = 2)
            Text(text = formatSize(tafsir.sizeBytes), fontSize = 12.sp, color = colors.tertiaryText)
        }
        Spacer(Modifier.width(8.dp))
        when (state) {
            TafsirDownloadState.NotDownloaded -> {
                IconButton(onClick = { onDownload(tafsir.slug) }) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_add),
                        contentDescription = stringResource(Res.string.study_tafsir_manager_download),
                        tint = colors.tint,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            TafsirDownloadState.Unavailable -> {
                Spacer(Modifier.size(48.dp))
            }

            TafsirDownloadState.Queued,
            is TafsirDownloadState.Downloading,
            -> {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { (state as? TafsirDownloadState.Downloading)?.progress ?: 0f },
                        modifier = Modifier.size(24.dp),
                        color = colors.tint,
                        strokeWidth = 2.dp,
                    )
                }
            }

            TafsirDownloadState.Downloaded -> {
                IconButton(onClick = { onDelete(tafsir.slug) }) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_remove_circle),
                        contentDescription = stringResource(Res.string.study_tafsir_manager_delete),
                        tint = colors.redText,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

private const val BYTES_PER_KB = 1024.0
private const val BYTES_PER_MB = BYTES_PER_KB * BYTES_PER_KB
private const val COMPACT_MB_THRESHOLD = 10.0

/** Formats bytes as a human-readable size, e.g. "1.2 MB". */
private fun formatSize(bytes: Long): String {
    val mb = bytes / BYTES_PER_MB
    return if (mb < 1.0) {
        val kb = bytes / BYTES_PER_KB
        "${kb.toInt()} KB"
    } else {
        // Drop the decimal when the number is 10 MB or more.
        if (mb >= COMPACT_MB_THRESHOLD) {
            "${mb.toInt()} MB"
        } else {
            val tenths = (mb * 10).toInt()
            "${tenths / 10}.${tenths % 10} MB"
        }
    }
}
