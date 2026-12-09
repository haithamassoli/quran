package io.github.haithamassoli44.quran.ui.study

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 * key terms in semi-bold tint. The words of a quotation are set in the Hafs font; its ornate brackets are not, as
 * the font has no glyphs for them. Until the pack font is loaded, quotations use the default font.
 */
@Composable
internal fun rememberStudyText(raw: String): AnnotatedString {
    val colors = QuranThemeTokens.colors
    val hafs = rememberPackFont(PackFont.HAFS)
    return remember(raw, colors, hafs) {
        val quranStyle = SpanStyle(color = colors.tafsirReference)
        val quranWordsStyle = SpanStyle(fontFamily = hafs)
        val emphasisStyle = SpanStyle(color = colors.tint, fontWeight = FontWeight.SemiBold)
        buildAnnotatedString {
            parseStudyText(raw).forEach { span ->
                when (span.kind) {
                    StudySpanKind.PLAIN -> {
                        append(span.text)
                    }

                    StudySpanKind.QURAN -> {
                        withStyle(quranStyle) {
                            append(QURAN_OPEN)
                            withStyle(
                                quranWordsStyle,
                            ) { append(span.text.removeSurrounding("$QURAN_OPEN", "$QURAN_CLOSE")) }
                            append(QURAN_CLOSE)
                        }
                    }

                    StudySpanKind.EMPHASIS -> {
                        withStyle(emphasisStyle) { append(span.text) }
                    }
                }
            }
        }
    }
}

/** Comfortable reading size for long Arabic text: tall line height for the stacked diacritics. */
internal val StudyBodyFontSize = 18.sp
internal val StudyBodyLineHeight = 34.sp
