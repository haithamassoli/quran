package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.theme.rememberAppFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.progress_report_line
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// What the page of «التقرير» is put together from: figures in frames, lines of text, and lines to write on.

@Composable
internal fun Part(
    title: StringResource,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Words(stringResource(title), Modifier.semantics { heading() }, 14.sp, weight = FontWeight.Bold)
        content()
    }
}

/** Each under what it counts; as wide as a third of the page however few there are. */
@Composable
internal fun Figures(shown: List<Pair<StringResource, String>>) {
    if (shown.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((label, value) in shown) {
            Column(
                Modifier
                    .weight(1f)
                    .border(1.dp, Ink.line, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Words(value, size = 17.sp, weight = FontWeight.Bold)
                Words(stringResource(label), size = 10.sp, color = Ink.quiet)
            }
        }
        repeat(FIGURES - shown.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** «الهدف: …», on as many lines as it takes. */
@Composable
internal fun Line(
    label: StringResource,
    said: String,
) {
    val name = stringResource(Res.string.progress_report_line, stringResource(label))
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(name) }
            append(" ")
            append(said)
        },
    )
}

/** A line to write on, after what belongs there. */
@Composable
internal fun Blank(
    label: StringResource,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        Words(stringResource(label))
        Box(Modifier.weight(1f).padding(bottom = 3.dp)) { Rule(Ink.quiet) }
    }
}

@Composable
internal fun Rule(
    color: Color,
    thick: Boolean = false,
) = Spacer(Modifier.fillMaxWidth().height(if (thick) 1.5.dp else 0.75.dp).background(color))

@Composable
internal fun Words(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 11.sp,
    color: Color = Ink.text,
    weight: FontWeight = FontWeight.Normal,
) = Text(text, modifier, color, fontSize = size, fontWeight = weight)

/** The app's font at a size for paper; each of the [Words] says how it differs. */
@Composable
internal fun pageStyle() =
    TextStyle(
        fontFamily = rememberAppFont(),
        color = Ink.text,
        fontSize = 11.sp,
        lineHeight = 1.6.em,
        textDirection = TextDirection.Rtl,
    )

/** The colours of the paper, which no theme of the app changes: a printer has one white. */
internal object Ink {
    val text = Color(0xFF1C1B1A)
    val quiet = Color(0xFF5C5853)
    val line = Color(0xFFD5D0C9)
    val accent = Color(0xFF00702E)
}

private const val FIGURES = 3
