package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.LargestFirst
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.stableNavigationBars
import com.haithamassoli.aywabayan.ui.reader.stableStatusBars
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.annotations_title
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark
import com.haithamassoli.aywabayan.ui.resources.ic_highlighter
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
    ANNOTATIONS(Res.string.annotations_title, Res.drawable.ic_highlighter),
}

/**
 * The five destinations of the drawer as tabs at its top, under the status bar, on a phone held upright: the reader
 * opens the drawer from the top bar, so the eye is already there, and the bottom of the drawer stays for the list.
 * Every tab keeps its label, even in a narrow drawer. Wide and short windows get [IndexTabRail] instead.
 *
 * They pad for the status bar as it is when shown ([stableStatusBars]): memorization hides it, and following it would
 * lift the tabs under the camera, and under the bar itself while it comes back.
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
        modifier = Modifier.background(background).windowInsetsPadding(WindowInsets.stableStatusBars),
        containerColor = background,
        contentColor = scheme.primary,
    ) {
        IndexTab.entries.forEach { tab ->
            // Laid out here rather than by Tab's text and icon slots, which keep 16 dp of padding on each side of the
            // label: five tabs leave too little of a phone's drawer for «الملاحظات» even at the smallest size.
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                modifier = Modifier.height(TabHeight),
                selectedContentColor = scheme.primary,
                unselectedContentColor = scheme.onSurfaceVariant,
            ) {
                Icon(painterResource(tab.icon), contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(2.dp))
                ProvideTextStyle(MaterialTheme.typography.titleSmall) {
                    Box(Modifier.padding(horizontal = TabLabelPadding)) { TabLabel(stringResource(tab.label)) }
                }
            }
        }
    }
}

/**
 * The five destinations as a rail at the drawer's right edge, which is the screen's: on a wide or a short window
 * ([WindowShape.sideBars]) the thumb holding that edge reaches it, and the lists keep the whole height. Each item has
 * its icon over its label and the selected one is filled in the tab row's selection colour. The rail is centred in
 * the height it is given and scrolls when large text makes it taller; [IndexDrawerContent] keeps it off a horizontal
 * fold ([railTop]).
 *
 * It pads itself for the status, navigation and cutout insets of [sides] ([railSides]): on a phone on its side the
 * notch or the navigation bar can stand at the right edge.
 */
@Composable
internal fun IndexTabRail(
    selected: IndexTab,
    onSelect: (IndexTab) -> Unit,
    sides: WindowInsetsSides,
    modifier: Modifier = Modifier,
) {
    // The system bars as they are when shown, as in [IndexTabs], and whatever else the system adds to them now.
    val insets =
        WindowInsets.systemBars
            .union(WindowInsets.stableStatusBars)
            .union(WindowInsets.stableNavigationBars)
            .union(WindowInsets.displayCutout)
    Box(
        modifier =
            modifier
                .fillMaxHeight()
                .background(AyWaBayanThemeTokens.colors.groupedBackground)
                .windowInsetsPadding(insets.only(sides))
                .padding(horizontal = RailPadding),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.selectableGroup().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IndexTab.entries.forEach { tab ->
                RailItem(tab, selected = tab == selected, onClick = { onSelect(tab) })
            }
        }
    }
}

@Composable
private fun RailItem(
    tab: IndexTab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // Filled as a connected choice is: primary under onPrimary, the colour the tab row marks its tab with.
    val content = if (selected) scheme.onPrimary else scheme.onSurfaceVariant
    Column(
        modifier =
            Modifier
                .padding(vertical = 4.dp)
                .width(RailItemWidth)
                .heightIn(min = RailItemMinHeight)
                .clip(MaterialTheme.shapes.large)
                .background(if (selected) scheme.primary else Color.Transparent)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            Icon(painterResource(tab.icon), contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            ProvideTextStyle(MaterialTheme.typography.labelMedium) { TabLabel(stringResource(tab.label)) }
        }
    }
}

/**
 * Where the rail's room starts, from the top of the drawer: under a horizontal fold, in the half the hands hold
 * (the lower one when the screen stands like a laptop), so that no tab lies on the fold.
 */
internal fun railTop(shape: WindowShape): Dp =
    shape.fold
        ?.takeIf { !it.vertical }
        ?.bounds
        ?.bottom ?: 0.dp

/**
 * The insets the rail pads for: its right side and the bottom, and the top only while it starts at the top of the
 * drawer. Under a fold ([railTop]) the status bar is far above it, and padding for it again would push the tabs down
 * the lower half.
 */
internal fun railSides(shape: WindowShape): WindowInsetsSides =
    if (railTop(shape) > 0.dp) {
        WindowInsetsSides.Right + WindowInsetsSides.Bottom
    } else {
        WindowInsetsSides.Right + WindowInsetsSides.Vertical
    }

/**
 * A label that shrinks to fit its tab instead of losing its end: «الملاحظات» can be wider than a fifth of the
 * drawer, with larger text or on a narrow phone. `BasicText` does not read the theme, so it takes the tab's style, colour and the content direction
 * (docs/internals/rtl.md, rule 7).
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
        autoSize = LargestFirst(smallest = MinLabelSize, largest = style.fontSize),
    )
}

private val MinLabelSize = 11.sp

/** Material's height for a tab with an icon and a label, which its text and icon slots would give it. */
private val TabHeight = 72.dp
private val TabLabelPadding = 4.dp

/** Wider than Material's 64 dp minimum: «الملاحظات» keeps a readable size under its icon. */
private val RailItemWidth = 72.dp
private val RailItemMinHeight = 64.dp
private val RailPadding = 4.dp
