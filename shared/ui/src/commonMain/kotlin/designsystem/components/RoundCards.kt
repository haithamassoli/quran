package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

// The large round cards and rows of the plans, «وردي», «حفظي» and «تقدّمي», and what else looks like them.

/** A large rounded card, tinted or on the ground of the cards. Pressable when it has [onClick]. */
@Composable
internal fun RoundCard(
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
internal fun RoundRow(
    title: String,
    line: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    color: Color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = { if (onClick != null) Chevron() },
) {
    RoundCard(modifier, onClick, color, shape = shape) {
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
internal fun RoundGroup(content: @Composable ColumnScope.() -> Unit) {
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

internal val CardShape = RoundedCornerShape(28.dp)
private val OuterCorner = 24.dp
private val InnerCorner = 6.dp
