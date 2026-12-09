package io.github.haithamassoli44.quran.ui.index

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.ic_index
import io.github.haithamassoli44.quran.ui.resources.ic_star
import io.github.haithamassoli44.quran.ui.resources.index_tab_starred
import io.github.haithamassoli44.quran.ui.resources.index_tab_surahs
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The tabs of the drawer. Ayah also has الختمة, الفواصل (coloured bookmarks) and الملاحظات; they are left out
 * until the app has the data behind them, rather than shown as tabs that do nothing. The app's single kind of
 * bookmark is the star of the ayah sheet, so it lives in مميزة بنجمة.
 */
internal enum class IndexTab(
    val label: StringResource,
    val icon: DrawableResource,
) {
    SURAHS(Res.string.index_tab_surahs, Res.drawable.ic_index),
    STARRED(Res.string.index_tab_starred, Res.drawable.ic_star),
}

/** Ayah's drawer bottom navigation (MDC `BottomNavigationView`): 56 dp, labelled, accent on the selected tab. */
@Composable
internal fun IndexBottomBar(
    selected: IndexTab,
    onSelect: (IndexTab) -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 8.dp) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(56.dp)
                    .selectableGroup(),
        ) {
            IndexTab.entries.forEach { tab ->
                val color =
                    if (tab == selected) {
                        QuranThemeTokens.colors.tint
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    }
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(selected = tab == selected, onClick = { onSelect(tab) }, role = Role.Tab),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        painter = painterResource(tab.icon),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(text = stringResource(tab.label), color = color, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}
