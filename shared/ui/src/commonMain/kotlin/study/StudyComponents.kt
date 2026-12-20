package com.haithamassoli.aywabayan.ui.study

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont

// Building blocks of the study sheets in the Ayah app's grouped style (specs/02-chrome-ui.md §3).

/**
 * A full-height modal sheet on [AyWaBayanThemeTokens.colors]' grouped background, without a drag handle.
 *
 * @param onBack the page before, while the sheet shows one of its inner pages (the share page, the actions opened
 *   from the word study panel): the system back then goes there instead of closing the sheet, as the arrow does.
 */
@Composable
internal fun StudySheet(
    onDismiss: () -> Unit,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val bodyFling = remember { BodyFlingToSheet() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Hidden or fully expanded only: the sheets are short enough that a half-open state would only add a step.
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        contentColor = AyWaBayanThemeTokens.colors.text,
        dragHandle = null,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = onBack == null),
    ) {
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = onBack != null,
            onBackCompleted = { onBack?.invoke() },
        )
        // Between the scrolling bodies and the sheet's own nested scroll handling, so it sees their flings first.
        Column(Modifier.nestedScroll(bodyFling), content = content)
    }
}

/**
 * Gives the sheet the release velocity of a drag that pulled it down by its scrolling body.
 *
 * Once a body is scrolled to its top, the rest of a downward drag moves the sheet, and on release the body flings
 * first and hands the sheet what it did not use. On iOS a scroll container swallows a fling slower than 500 px/s
 * without moving, as UIScrollView does, so the sheet would settle as if the finger had stopped: it would close only
 * when pulled past half its height, where the same drag by the header closes it after 56 dp. When the drag moved
 * the sheet and the body kept the whole fling, this passes it on. Android's scroll containers hand back what they
 * cannot scroll, so nothing changes there.
 */
private class BodyFlingToSheet : NestedScrollConnection {
    private var movedSheet = false

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        // What the body leaves of a drag goes to the sheet.
        if (source == NestedScrollSource.UserInput && available.y != 0f) movedSheet = true
        return Offset.Zero
    }

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity {
        val swallowed = movedSheet && available.y == 0f
        movedSheet = false
        // The sheet, the next parent, receives what is available minus what this returns.
        return if (swallowed) Velocity(0f, -consumed.y) else Velocity.Zero
    }
}

/**
 * The 64 dp header of a sheet on the lighter card colour: [title] at the start edge, [actions] at the end, as in
 * the Ayah app's long-press sheet. 52 dp on a phone on its side, where the sheet's body has a third of the height
 * it has upright; its buttons keep their 48 dp.
 */
@Composable
internal fun SheetHeader(
    title: @Composable RowScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Surface(color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(if (LocalWindowShape.current.sideways) 52.dp else 64.dp)
                    .padding(start = 20.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The title gets every width the actions leave, in a row of its own: a title that ellipsizes with a
            // weight of its own beside a weighted spacer would take only half of that width, and the actions
            // would sit in the middle of a wide sheet instead of at its end.
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, content = title)
            actions()
        }
    }
}

/**
 * The ayah in the Hafs font, ending with its number as the ornate medallion printed in the mushaf: the font draws
 * a run of Arabic-Indic digits as that medallion. The no-break space keeps it from wrapping onto a line alone.
 */
@Composable
internal fun AyahCard(
    text: String,
    ayah: AyahKey,
    modifier: Modifier = Modifier,
) {
    GroupedCard(modifier) {
        Text(
            text = "$text\u00A0${ayah.ayah.toArabicIndicDigits()}",
            fontFamily = rememberPackFont(PackFont.HAFS),
            fontSize = 24.sp,
            lineHeight = 48.sp,
            textAlign = TextAlign.Center,
            color = AyWaBayanThemeTokens.colors.text,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
}

/**
 * Scrolling tabs under a tint indicator as wide as the label, on the grouped background with a hairline under
 * them: the tab row of the tafsir screen and of every segment of the study panel.
 */
@Composable
internal fun StudyTabRow(
    titles: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val selected = selectedIndex.coerceAtLeast(0)
    PrimaryScrollableTabRow(
        selectedTabIndex = selected,
        modifier = modifier,
        containerColor = colors.groupedBackground,
        contentColor = colors.tint,
        edgePadding = 16.dp,
        minTabWidth = 0.dp,
        indicator = {
            TabRowDefaults.PrimaryIndicator(
                modifier = Modifier.tabIndicatorOffset(selected, matchContentSize = true),
                color = colors.tint,
            )
        },
        divider = { CardDivider() },
    ) {
        titles.forEachIndexed { index, title ->
            val isSelected = index == selectedIndex
            Tab(
                selected = isSelected,
                onClick = { onSelect(index) },
                selectedContentColor = colors.tint,
                unselectedContentColor = colors.secondaryText,
                text = {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

/** Sources can have long names, so unlike the fixed segments these choices flow onto more lines. */
@Composable
internal fun StudyChips(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val checked = index == selectedIndex
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it) onSelect(index) },
                modifier =
                    Modifier.semantics {
                        role = Role.RadioButton
                        selected = checked
                    },
                colors =
                    ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
            ) {
                Text(label, textAlign = TextAlign.Center)
            }
        }
    }
}
