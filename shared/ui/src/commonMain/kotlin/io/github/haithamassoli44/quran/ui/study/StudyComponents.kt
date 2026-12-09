package io.github.haithamassoli44.quran.ui.study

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.haithamassoli44.quran.core.toArabicIndicDigits
import io.github.haithamassoli44.quran.data.pack.PackFont
import io.github.haithamassoli44.quran.ui.pack.rememberPackFont
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens

// Building blocks of the study sheets in the Ayah app's grouped style (specs/02-chrome-ui.md §3).

/** Top corners of the Ayah sheets, measured at ≈ 24 dp (Material's default 28 dp does not match the curve). */
private val SheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

/** Ayah's cards use Material's default card corner, 12 dp. */
private val CardShape = RoundedCornerShape(12.dp)

/** A full-height modal sheet on [QuranThemeTokens.colors]' grouped background, without a drag handle. */
@Composable
internal fun StudySheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Hidden or fully expanded only: the sheets are short enough that a half-open state would only add a step.
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        shape = SheetShape,
        containerColor = QuranThemeTokens.colors.groupedBackground,
        contentColor = QuranThemeTokens.colors.text,
        dragHandle = null,
        content = content,
    )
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
    Surface(color = QuranThemeTokens.colors.secondaryGroupedBackground) {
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

/** A rounded card on the grouped background, 16 dp from the sheet edges. */
@Composable
internal fun GroupedCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = CardShape,
        color = QuranThemeTokens.colors.secondaryGroupedBackground,
    ) {
        Column(content = content)
    }
}

/** A tappable card row: a 24 dp [icon], 16 dp gap, then a 18 sp title over an optional subtitle. */
@Composable
internal fun CardRow(
    icon: Painter,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = QuranThemeTokens.colors.tint,
    subtitle: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = QuranThemeTokens.colors
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painter = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = colors.text)
            if (subtitle != null) Text(text = subtitle, fontSize = 13.sp, color = colors.secondaryText)
        }
        trailing()
    }
}

/** Ayah's hairline divider between rows of one card. */
@Composable
internal fun CardDivider() {
    HorizontalDivider(thickness = 0.3.dp, color = QuranThemeTokens.colors.separator)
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
    val colors = QuranThemeTokens.colors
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
    val colors = QuranThemeTokens.colors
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
    val colors = QuranThemeTokens.colors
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
    val colors = QuranThemeTokens.colors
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
    val colors = QuranThemeTokens.colors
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
