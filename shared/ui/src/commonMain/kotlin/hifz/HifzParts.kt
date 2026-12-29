package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.ReadingWidth
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_ring
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_pages_map
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** A large rounded card, tinted or on the ground of the cards. Pressable when it has [onClick]. */
@Composable
internal fun HifzCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
    contentColor: Color = AyWaBayanThemeTokens.colors.text,
    shape: Shape = CardShape,
    content: @Composable ColumnScope.() -> Unit,
) {
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
    }
    if (onClick == null) {
        Surface(modifier.fillMaxWidth(), shape, color, contentColor, content = body)
    } else {
        Surface(
            onClick,
            modifier.fillMaxWidth(),
            shape = shape,
            color = color,
            contentColor = contentColor,
            content = body,
        )
    }
}

/** An icon, a name with a line under it and, for what opens, a chevron. */
@Composable
internal fun HifzRow(
    title: String,
    line: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    color: Color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = { if (onClick != null) Chevron() },
) {
    HifzCard(modifier, onClick, color, shape = shape) {
        Row(
            Modifier.heightIn(min = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (line != null) Hint(line)
            }
            trailing()
        }
    }
}

/** Rows of settings as one card: the rows of a list are square, so the column rounds them. */
@Composable
internal fun HifzGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(OuterCorner)),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        content = content,
    )
}

@Composable
internal fun Chevron() {
    Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.size(20.dp).mirroredInRtl())
}

@Composable
internal fun IconTile(
    icon: DrawableResource,
    mirrored: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(44.dp).background(scheme.primaryContainer, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            null,
            Modifier.size(24.dp).then(if (mirrored) Modifier.mirroredInRtl() else Modifier),
            tint = scheme.primary,
        )
    }
}

/** The shape of row [index] of [count] rows that belong together: round at the ends, nearly square between them. */
internal fun joinedShape(
    index: Int,
    count: Int,
): Shape {
    val top = if (index == 0) OuterCorner else InnerCorner
    val bottom = if (index == count - 1) OuterCorner else InnerCorner
    return RoundedCornerShape(top, top, bottom, bottom)
}

/** A row for each of [items], which belong together: [row] takes the shape its place gives it ([joinedShape]). */
@Composable
internal fun <T> JoinedRows(
    items: List<T>,
    row: @Composable (item: T, shape: Shape) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        items.forEachIndexed { index, item -> row(item, joinedShape(index, items.size)) }
    }
}

/**
 * How much of today's portion is done, the sign of «حفظي» while that is nothing: a zero in this font is a small dot. A
 * plan that hides its counts keeps the ring alone.
 */
@Composable
internal fun PortionRing(
    done: Int,
    total: Int,
    quiet: Boolean,
    size: Dp = 88.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.primary.copy(alpha = TRACK_ALPHA),
) {
    val said = stringResource(Res.string.hifz_ring, done.toArabicIndicDigits(), total.toArabicIndicDigits())
    val share by animateFloatAsState(
        if (total == 0) 0f else done.toFloat() / total,
        MaterialTheme.motionScheme.slowSpatialSpec(),
    )
    Box(
        Modifier.size(size).clearAndSetSemantics { if (!quiet) contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            progress = { share.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxSize(),
            color = color,
            trackColor = track,
            strokeWidth = size / RING_PARTS,
            gapSize = 0.dp,
        )
        if (done == total && total > 0) {
            Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(size * CHECK_SHARE), tint = color)
        } else if (done == 0 && !quiet) {
            Icon(painterResource(Res.drawable.ic_pages_map), null, Modifier.size(size * SIGN_SHARE), tint = color)
        } else if (!quiet) {
            val style =
                if (size >= 60.dp) {
                    MaterialTheme.typography.titleLargeEmphasized
                } else {
                    MaterialTheme.typography.labelMediumEmphasized
                }
            // The ring does not grow with the text of the system, so the numbers shrink to stay inside it.
            Text(
                "${done.toArabicIndicDigits()}/${total.toArabicIndicDigits()}",
                Modifier.width(size * COUNT_SHARE),
                color = color,
                style = style,
                textAlign = TextAlign.Center,
                // rtl-check: allow. Digits alone, which shrink instead of being cut; wrapping would break at the slash.
                softWrap = false,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
            )
        }
    }
}

/** What goes with the words over it, at their edge; [Quiet] stands a little inside. */
@Composable
internal fun Hint(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier,
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
internal fun Quiet(text: String) = Hint(text, Modifier.padding(horizontal = 4.dp))

internal val HifzWidth = ReadingWidth

internal val CardShape = RoundedCornerShape(28.dp)
private val OuterCorner = 24.dp
private val InnerCorner = 6.dp
internal val GridGap = 6.dp
private const val TRACK_ALPHA = 0.2f
private const val RING_PARTS = 10
private const val COUNT_SHARE = 0.62f
private const val CHECK_SHARE = 0.33f
private const val SIGN_SHARE = 0.4f
