package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark
import com.haithamassoli.aywabayan.ui.resources.ic_index
import com.haithamassoli.aywabayan.ui.resources.ic_note
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.index_tab_bookmarks
import com.haithamassoli.aywabayan.ui.resources.index_tab_surahs
import com.haithamassoli.aywabayan.ui.resources.saved_favorites
import com.haithamassoli.aywabayan.ui.resources.saved_notes
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal enum class IndexTab(
    val label: StringResource,
    val icon: DrawableResource,
) {
    SURAHS(Res.string.index_tab_surahs, Res.drawable.ic_index),
    BOOKMARKS(Res.string.index_tab_bookmarks, Res.drawable.ic_bookmark),
    FAVORITES(Res.string.saved_favorites, Res.drawable.ic_star),
    NOTES(Res.string.saved_notes, Res.drawable.ic_note),
}

/** Keep all four destinations labelled even when the drawer itself is narrow. */
@Composable
internal fun IndexBottomBar(
    selected: IndexTab,
    onSelect: (IndexTab) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors =
        ShortNavigationBarItemDefaults.colors(
            selectedIndicatorColor = scheme.primaryContainer,
            selectedIconColor = scheme.onPrimaryContainer,
            selectedTextColorTopIconPosition = scheme.primary,
            unselectedIconColor = scheme.onSurface,
            unselectedTextColor = scheme.onSurface,
        )
    ShortNavigationBar(containerColor = scheme.surfaceContainerHigh) {
        IndexTab.entries.forEach { tab ->
            ShortNavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(painterResource(tab.icon), contentDescription = null, modifier = Modifier.size(24.dp)) },
                label = { Text(stringResource(tab.label)) },
                colors = colors,
            )
        }
    }
}
