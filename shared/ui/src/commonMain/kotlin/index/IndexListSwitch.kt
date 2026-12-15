package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.index_list_quarters
import com.haithamassoli.aywabayan.ui.resources.index_list_surahs
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The two lists of the السور tab. */
internal enum class IndexListKind(
    val label: StringResource,
) {
    SURAHS(Res.string.index_list_surahs),
    QUARTERS(Res.string.index_list_quarters),
}

@Composable
internal fun IndexListSwitch(
    selected: IndexListKind,
    onSelect: (IndexListKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    ConnectedChoices(
        labels = IndexListKind.entries.map { stringResource(it.label) },
        selectedIndex = selected.ordinal,
        onSelect = { onSelect(IndexListKind.entries[it]) },
        modifier =
            modifier
                .background(AyWaBayanThemeTokens.colors.groupedBackground)
                // The same room under the tabs as the switch of the favorites and notes tabs.
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 8.dp),
    )
}
