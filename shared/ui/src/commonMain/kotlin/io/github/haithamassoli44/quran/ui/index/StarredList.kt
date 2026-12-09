package io.github.haithamassoli44.quran.ui.index

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.ui.components.FadingText
import io.github.haithamassoli44.quran.ui.components.displayName
import io.github.haithamassoli44.quran.ui.components.isArabicUi
import io.github.haithamassoli44.quran.ui.components.localizedNumber
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.index_load_failed
import io.github.haithamassoli44.quran.ui.resources.starred_ayah
import io.github.haithamassoli44.quran.ui.resources.starred_empty
import io.github.haithamassoli44.quran.ui.resources.starred_page
import io.github.haithamassoli44.quran.ui.resources.starred_title
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens
import org.jetbrains.compose.resources.stringResource

/** The مميزة بنجمة tab: the starred ayahs, newest first, in Ayah's simple list rows. */
@Composable
internal fun StarredTabContent(
    state: IndexUiState,
    quranFont: FontFamily,
    onNavigateToPage: (Int) -> Unit,
) {
    val starred = (state as? IndexUiState.Ready)?.starred
    LazyColumn(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        item(key = "title") { DrawerTitle(stringResource(Res.string.starred_title)) }
        when {
            state == IndexUiState.Failed -> {
                item { IndexMessage(stringResource(Res.string.index_load_failed)) }
            }

            starred == null -> {
                item { CenteredProgress() }
            }

            starred.isEmpty() -> {
                item { IndexMessage(stringResource(Res.string.starred_empty)) }
            }

            else -> {
                items(starred, key = { it.key.toString() }) { ayah ->
                    StarredRow(ayah, quranFont, onClick = { onNavigateToPage(ayah.page) })
                }
            }
        }
    }
}

@Composable
private fun StarredRow(
    ayah: StarredAyah,
    quranFont: FontFamily,
    onClick: () -> Unit,
) {
    val colors = QuranThemeTokens.colors
    // Ayah sets these rows at 15 sp, and at 18 sp in Arabic, whose letters need the extra size.
    val fontSize = if (isArabicUi()) 18.sp else 15.sp
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text =
                    stringResource(
                        Res.string.starred_ayah,
                        ayah.surah.displayName(),
                        localizedNumber(ayah.key.ayah),
                    ),
                color = colors.textLegacy,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(Res.string.starred_page, localizedNumber(ayah.page)),
                color = colors.secondaryText,
                fontSize = fontSize,
                maxLines = 1,
            )
        }
        if (ayah.text != null) {
            FadingText(
                text = ayah.text,
                color = colors.secondaryText,
                style = TextStyle(fontFamily = quranFont, fontSize = 18.sp),
            )
        }
    }
}
