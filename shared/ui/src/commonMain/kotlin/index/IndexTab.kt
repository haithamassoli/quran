package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.safeSides
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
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

/**
 * The four destinations of the drawer as tabs at its top, under the status bar: the reader opens the drawer from the
 * top bar, so the eye is already there, and the bottom of the drawer stays for the list. Every tab keeps its label,
 * even in a narrow drawer.
 */
@Composable
internal fun IndexTabs(
    selected: IndexTab,
    onSelect: (IndexTab) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val background = AyWaBayanThemeTokens.colors.groupedBackground
    PrimaryTabRow(
        selectedTabIndex = selected.ordinal,
        modifier =
            Modifier
                .background(
                    background,
                ).statusBarsPadding()
                .windowInsetsPadding(WindowInsets.safeSides.only(WindowInsetsSides.Right)),
        containerColor = background,
        contentColor = scheme.primary,
    ) {
        IndexTab.entries.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                text = { TabLabel(stringResource(tab.label)) },
                icon = { Icon(painterResource(tab.icon), contentDescription = null, modifier = Modifier.size(24.dp)) },
                selectedContentColor = scheme.primary,
                unselectedContentColor = scheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * A label that shrinks to fit its tab instead of losing its end: «الملاحظات» is wider than a quarter of the drawer in
 * the iOS font. `BasicText` does not read the theme, so it takes the tab's style, colour and the content direction
 * (docs/rtl.md, rule 7).
 */
@Composable
private fun TabLabel(text: String) {
    val style = LocalTextStyle.current
    BasicText(
        text = text,
        style =
            style.copy(
                color = LocalContentColor.current,
                textAlign = TextAlign.Center,
                textDirection = TextDirection.Content,
            ),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = MinLabelSize, maxFontSize = style.fontSize),
    )
}

private val MinLabelSize = 11.sp
