package com.haithamassoli.aywabayan.ui.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont

// Building blocks of the study sheets in the Ayah app's grouped style (specs/02-chrome-ui.md §3).

/** Top corners of the Ayah sheets, measured at ≈ 24 dp (Material's default 28 dp does not match the curve). */
private val SheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

/** A full-height modal sheet on [AyWaBayanThemeTokens.colors]' grouped background, without a drag handle. */
@Composable
internal fun StudySheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val bodyFling = remember { BodyFlingToSheet() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Hidden or fully expanded only: the sheets are short enough that a half-open state would only add a step.
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        shape = SheetShape,
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        contentColor = AyWaBayanThemeTokens.colors.text,
        dragHandle = null,
    ) {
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
 * the Ayah app's long-press sheet.
 */
@Composable
internal fun SheetHeader(
    title: @Composable RowScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Surface(color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground) {
        Row(
            modifier = Modifier.fillMaxWidth().height(64.dp).padding(start = 20.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            title()
            Spacer(Modifier.weight(1f))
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
 * [raw] study text styled for display (see [parseStudyText]): Quran quotations in the tafsir reference colour,
 * key terms and heading lines in semi-bold tint, footnotes as small numbered markers (their notes are listed by
 * [StudyTextBlock]). The words of a quotation are set in the Hafs font; its ornate brackets are not, as the font
 * has no glyphs for them. Until the pack font is loaded, quotations use the default font.
 */
@Composable
internal fun rememberStudyText(raw: String): AnnotatedString = rememberStudyDocument(raw).text

/** [raw] parsed once: the styled running text and the notes of its footnote markers, in marker order. */
internal class StudyDocument(
    val text: AnnotatedString,
    val footnotes: List<String>,
)

@Composable
private fun rememberStudyDocument(raw: String): StudyDocument {
    val colors = AyWaBayanThemeTokens.colors
    val hafs = rememberPackFont(PackFont.HAFS)
    return remember(raw, colors, hafs) {
        val quranStyle = SpanStyle(color = colors.tafsirReference)
        val quranWordsStyle = SpanStyle(fontFamily = hafs)
        val emphasisStyle = SpanStyle(color = colors.tint, fontWeight = FontWeight.SemiBold)
        val footnoteStyle =
            SpanStyle(color = colors.tint, fontSize = 0.7.em, baselineShift = BaselineShift.Superscript)
        val footnotes = mutableListOf<String>()
        val text =
            buildAnnotatedString {
                parseStudyText(raw).forEach { span ->
                    when (span.kind) {
                        StudySpanKind.PLAIN -> {
                            append(span.text)
                        }

                        StudySpanKind.QURAN -> {
                            withStyle(quranStyle) {
                                append(QURAN_OPEN)
                                withStyle(quranWordsStyle) {
                                    append(span.text.removeSurrounding("$QURAN_OPEN", "$QURAN_CLOSE"))
                                }
                                append(QURAN_CLOSE)
                            }
                        }

                        StudySpanKind.EMPHASIS, StudySpanKind.HEADING -> {
                            withStyle(emphasisStyle) { append(span.text) }
                        }

                        StudySpanKind.FOOTNOTE -> {
                            footnotes += span.text
                            withStyle(footnoteStyle) { append(footnoteMarker(footnotes.size)) }
                        }
                    }
                }
            }
        StudyDocument(text, footnotes)
    }
}

/** «(٣)»: footnote markers cite Arabic notes, so they always use Arabic-Indic digits. */
private fun footnoteMarker(number: Int): String = "(${number.toArabicIndicDigits()})"

/**
 * Long study text in the reading size, followed by its footnotes (if any) in a smaller size under a hairline,
 * each starting with the marker it belongs to.
 */
@Composable
internal fun StudyTextBlock(
    raw: String,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val document = rememberStudyDocument(raw)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = document.text,
            fontSize = StudyBodyFontSize,
            lineHeight = StudyBodyLineHeight,
            color = colors.text,
        )
        if (document.footnotes.isNotEmpty()) {
            CardDivider()
            document.footnotes.forEachIndexed { index, note ->
                Text(
                    text = footnoteLine(index + 1, rememberStudyText(note), colors.tint),
                    fontSize = 14.sp,
                    lineHeight = 24.sp,
                    color = colors.secondaryText,
                )
            }
        }
    }
}

private fun footnoteLine(
    number: Int,
    note: AnnotatedString,
    tint: Color,
): AnnotatedString =
    buildAnnotatedString {
        withStyle(SpanStyle(color = tint)) { append(footnoteMarker(number)) }
        append(' ')
        append(note)
    }

/** Comfortable reading size for long Arabic text: tall line height for the stacked diacritics. */
internal val StudyBodyFontSize = 18.sp
internal val StudyBodyLineHeight = 34.sp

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

/**
 * A wrapping row of choice chips drawn like Ayah's outlined buttons: 4 dp corners, a 1 dp stroke, and the chosen
 * one in tint on a light tint fill. Picks a book or a source inside a tab.
 */
@Composable
internal fun StudyChips(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            Box(
                modifier =
                    Modifier
                        .heightIn(min = 36.dp)
                        .clip(ChipShape)
                        .background(if (isSelected) colors.tintHighlight else colors.secondaryGroupedBackground)
                        .border(1.dp, if (isSelected) colors.tint else colors.pillBorder, ChipShape)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(index) })
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) colors.tint else colors.secondaryText,
                )
            }
        }
    }
}

/**
 * Ayah's segmented control (an MDC toggle group of outlined buttons) stretched over the width: equal segments,
 * only the outer corners rounded, the checked one in tint on a light tint fill and drawn over its neighbours'
 * strokes.
 */
@Composable
internal fun StudySegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup()) {
        labels.forEachIndexed { index, label ->
            val checked = index == selectedIndex
            val shape =
                when (index) {
                    0 -> RoundedCornerShape(topStart = SegmentCorner, bottomStart = SegmentCorner)
                    labels.lastIndex -> RoundedCornerShape(topEnd = SegmentCorner, bottomEnd = SegmentCorner)
                    else -> RectangleShape
                }
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .offset(x = (-1).dp * index)
                        .zIndex(if (checked) 1f else 0f)
                        .heightIn(min = 40.dp)
                        .clip(shape)
                        .background(if (checked) colors.tintHighlight else colors.groupedBackground)
                        .border(1.dp, if (checked) colors.tint else colors.pillBorder, shape)
                        .selectable(selected = checked, role = Role.Tab, onClick = { onSelect(index) })
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (checked) colors.tint else colors.secondaryText,
                    maxLines = 1,
                )
            }
        }
    }
}

private val ChipShape = RoundedCornerShape(4.dp)
private val SegmentCorner = 4.dp
