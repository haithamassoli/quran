package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.widgets_how
import com.haithamassoli.aywabayan.ui.resources.widgets_how_title
import com.haithamassoli.aywabayan.ui.resources.widgets_pin
import com.haithamassoli.aywabayan.ui.resources.widgets_pin_named
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.min

/*
 * What the pictures of the widgets are made of. A picture is laid out by Compose and not taken from the widget: the
 * widgets are RemoteViews on Android and SwiftUI on iOS. They share one look (`WidgetDesign.swift`), so a picture
 * branches only where the two lay a widget out differently.
 */

/**
 * A widget as wide as the page, up to the widest it gets on a phone's home screen: its [picture], then its name and the
 * button that adds it. A [hint] says what a name alone does not.
 */
@Composable
internal fun WideSample(
    widget: HomeWidget,
    title: StringResource,
    adder: WidgetAdder,
    height: Dp,
    color: Color,
    hint: StringResource? = null,
    picture: @Composable BoxScope.() -> Unit,
) {
    if (!widget.offered) return
    Column(Modifier.widthIn(max = WideWidth).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WidgetPicture(color, Modifier.fillMaxWidth().height(height), picture)
        Row(
            Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SampleName(title, hint, Modifier.weight(1f))
            AddButton(title, widget, adder)
        }
    }
}

/** A widget half as wide, two of which stand beside each other as they do on the home screen. */
@Composable
internal fun SmallSample(
    widget: HomeWidget,
    title: StringResource,
    adder: WidgetAdder,
    color: Color,
    modifier: Modifier = Modifier,
    hint: StringResource? = null,
    picture: @Composable BoxScope.() -> Unit,
) {
    if (!widget.offered) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WidgetPicture(color, Modifier.fillMaxWidth().height(SmallHeight), picture)
        SampleName(title, hint, Modifier.fillMaxWidth().padding(horizontal = 4.dp))
        AddButton(title, widget, adder)
    }
}

/**
 * The panel of a widget. Its text grows with the reader's size a little only, as the widget's own room does not grow;
 * the names under the pictures follow it all the way.
 */
@Composable
internal fun WidgetPicture(
    color: Color,
    modifier: Modifier = Modifier,
    picture: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, min(density.fontScale, MOST_TEXT))) {
        Box(
            modifier
                .clip(PanelShape)
                .background(color)
                // The panel can be the colour of the page behind it.
                .border(1.dp, AyWaBayanThemeTokens.colors.separator, PanelShape)
                .semantics(mergeDescendants = true) {},
            content = picture,
        )
    }
}

@Composable
internal fun SampleName(
    title: StringResource,
    hint: StringResource?,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmallEmphasized)
        hint?.let {
            Text(
                stringResource(it),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * «إضافة» where the launcher places it, «طريقة الإضافة» where only the reader can (iOS, some launchers). A dozen of
 * these are on one page, so each names its widget for a screen reader: on the label, which the button reads out in
 * place of the visible text, as both Android and iOS would otherwise read the two together.
 */
@Composable
internal fun AddButton(
    name: StringResource,
    widget: HomeWidget,
    adder: WidgetAdder,
) {
    val title = stringResource(name)
    val label =
        stringResource(if (adder.direct) Res.string.widgets_pin_named else Res.string.widgets_how_title, title)
    FilledTonalButton({ adder.add(widget) }, shapes = ButtonDefaults.shapes()) {
        if (adder.direct) {
            Icon(painterResource(Res.drawable.ic_add), null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        }
        Text(
            stringResource(if (adder.direct) Res.string.widgets_pin else Res.string.widgets_how),
            Modifier.semantics { contentDescription = label },
        )
    }
}

/** An icon on a cookie. The words beside it say the same. */
@Composable
internal fun WidgetBadge(
    icon: DrawableResource,
    color: Color,
    onColor: Color,
    size: Dp = 40.dp,
) {
    Icon(
        painterResource(icon),
        null,
        Modifier.size(size).background(color, WidgetCookie).padding(size * BADGE_PADDING),
        tint = onColor,
    )
}

/** The large cookie over the lower left corner of a widget that holds one short text, as faint as [alpha]. */
@Composable
internal fun BoxScope.WidgetDecor(
    color: Color,
    alpha: Float,
) {
    Spacer(
        Modifier
            .align(Alignment.BottomEnd)
            .offset(x = 46.dp, y = 54.dp)
            .size(150.dp)
            .background(color.copy(alpha = alpha), WidgetCookie),
    )
}

/** One line of a widget, in the phone's own font as the widgets are, cut where its room ends. */
@Composable
internal fun WidgetText(
    text: String,
    color: Color,
    size: TextUnit,
    modifier: Modifier = Modifier,
    bold: Boolean = true,
    centered: Boolean = false,
    lines: Int = 1,
) {
    Text(
        text,
        modifier,
        color = color,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        style = widgetStyle(size, bold, centered),
    )
}

/** A text as large as its room takes, up to [most]. */
@Composable
internal fun FittedText(
    text: String,
    color: Color,
    most: TextUnit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    lines: Int = Int.MAX_VALUE,
) {
    Text(
        text,
        modifier,
        color = color,
        maxLines = lines,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = most, stepSize = 1.sp),
        style = widgetStyle(most, bold = true, centered = centered),
    )
}

@Composable
private fun widgetStyle(
    size: TextUnit,
    bold: Boolean,
    centered: Boolean,
): TextStyle {
    // On top of the theme's style, which puts Arabic on the right.
    val base = MaterialTheme.typography.bodyMedium
    return base.copy(
        fontFamily = FontFamily.Default,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontSize = size,
        lineHeight = LINE_HEIGHT.em,
        letterSpacing = 0.sp,
        textAlign = if (centered) TextAlign.Center else base.textAlign,
    )
}

/** What the widgets call `padding`, `gap`, `joint` and `corner`. */
internal val WidgetPadding = 8.dp
internal val WidgetGap = 4.dp
private val Joint = 6.dp
private val Corner = 16.dp
internal val WidgetTile = RoundedCornerShape(Corner)

/** A tile of a row of connected ones: large corners at the ends of the row, small ones where two meet. */
internal fun connectedTile(
    first: Boolean,
    last: Boolean,
) = RoundedCornerShape(
    topStart = if (first) Corner else Joint,
    bottomStart = if (first) Corner else Joint,
    topEnd = if (last) Corner else Joint,
    bottomEnd = if (last) Corner else Joint,
)

private val PanelShape = RoundedCornerShape(24.dp)
internal val WideWidth = 400.dp
internal val SmallHeight = 176.dp
private const val MOST_TEXT = 1.15f
private const val BADGE_PADDING = 0.26f
private const val LINE_HEIGHT = 1.35f
