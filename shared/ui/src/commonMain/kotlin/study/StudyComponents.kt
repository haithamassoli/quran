package com.haithamassoli.aywabayan.ui.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetHandle
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetPlace
import com.haithamassoli.aywabayan.ui.designsystem.components.cardSliceShape
import com.haithamassoli.aywabayan.ui.designsystem.components.largeText
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont

// Building blocks of the study sheets in the Ayah app's grouped style (specs/02-chrome-ui.md §3).

/**
 * A full-height modal sheet on [AyWaBayanThemeTokens.colors]' grouped background. Its [SheetHeader] draws the handle, on
 * whichever of its pages the reader is.
 *
 * @param onBack the page before, while the sheet shows one of its inner pages (the share page, the actions opened
 *   from the word study panel): the system back then goes there instead of closing the sheet, as the arrow does.
 */
@Composable
internal fun StudySheet(
    onDismiss: () -> Unit,
    onBack: (() -> Unit)? = null,
    place: SheetPlace = SheetPlace(),
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalSheet(
        onDismiss = onDismiss,
        modifier = place.modifier,
        maxWidth = place.maxWidth,
        scrimColor = place.scrim ?: BottomSheetDefaults.ScrimColor,
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        contentColor = AyWaBayanThemeTokens.colors.text,
        dragHandle = null,
        onBack = onBack,
        content = content,
    )
}

/**
 * The 64 dp header of a sheet on the lighter card colour: [title] at the start edge, [actions] at the end, under
 * the handle. 52 dp on a phone on its side, where the sheet's body has a third of the height
 * it has upright; its buttons keep their 48 dp. Higher only for a title on two lines ([SheetHeaderTitle]).
 */
@Composable
internal fun SheetHeader(
    title: @Composable RowScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val sideways = LocalWindowShape.current.sideways
    Surface(color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground) {
        // Over the title's line, in the room above it: a handle of its own height would push every sheet down.
        Box(Modifier.fillMaxWidth(), Alignment.TopCenter) { SheetHandle(Modifier.padding(top = 6.dp)) }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (sideways) 52.dp else 64.dp)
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
 * The title of a [SheetHeader], at most [size]: smaller where the buttons leave it too little room, and on two lines
 * with large text. It ends with the ayah's number, which an ellipsis would take first.
 */
@Composable
internal fun SheetHeaderTitle(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = size),
        style = LocalTextStyle.current.asHeading(),
        fontWeight = FontWeight.SemiBold,
        color = AyWaBayanThemeTokens.colors.text,
        maxLines = if (largeText) 2 else 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { heading() },
    )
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
            fontFamily = rememberQuranFont(),
            fontSize = 24.sp,
            lineHeight = 48.sp,
            textAlign = TextAlign.Center,
            color = AyWaBayanThemeTokens.colors.text,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
}

/**
 * One card with a [row] for each of [rows] and a hairline between them, each row an item of a lazy list: what a
 * [GroupedCard] of all of them looks like, without the rows that are off the screen.
 */
internal fun <T> LazyListScope.cardRows(
    rows: List<T>,
    key: (T) -> Any,
    contentType: Any,
    row: @Composable (T) -> Unit,
) {
    itemsIndexed(rows, key = { _, item -> key(item) }, contentType = { _, _ -> contentType }) { index, item ->
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = cardSliceShape(first = index == 0, last = index == rows.lastIndex),
            color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
        ) {
            Column {
                if (index > 0) CardDivider()
                row(item)
            }
        }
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
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            StudyChip(label, checked = index == selectedIndex, onSelect = { onSelect(index) })
        }
    }
}

/** One of a group of choices, such as the books of a tab: a screen reader hears a radio button. */
@Composable
internal fun StudyChip(
    label: String,
    checked: Boolean,
    onSelect: () -> Unit,
) {
    ToggleButton(
        checked = checked,
        onCheckedChange = { if (it) onSelect() },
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
