package io.github.haithamassoli44.quran.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.index_list_quarters
import io.github.haithamassoli44.quran.ui.resources.index_list_surahs
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The two lists of the السور tab. */
internal enum class IndexListKind(
    val label: StringResource,
) {
    SURAHS(Res.string.index_list_surahs),
    QUARTERS(Res.string.index_list_quarters),
}

/**
 * The top of the drawer: a band in the grouped background, under the status bar, holding Ayah's segmented
 * control (an MDC `MaterialButtonToggleGroup` of two outlined buttons). Exactly one segment is always checked.
 */
@Composable
internal fun IndexListSwitch(
    selected: IndexListKind,
    onSelect: (IndexListKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .background(QuranThemeTokens.colors.groupedBackground)
                .statusBarsPadding()
                .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(modifier = Modifier.selectableGroup()) {
            IndexListKind.entries.forEachIndexed { position, kind ->
                Segment(
                    label = stringResource(kind.label),
                    checked = kind == selected,
                    first = position == 0,
                    onClick = { onSelect(kind) },
                    // The strokes of neighbouring buttons overlap, as in MDC; the checked one is drawn on top.
                    modifier = Modifier.offset(x = (-1).dp * position).zIndex(if (kind == selected) 1f else 0f),
                )
            }
        }
    }
}

@Composable
private fun Segment(
    label: String,
    checked: Boolean,
    first: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = QuranThemeTokens.colors.tint
    val onSurface = MaterialTheme.colorScheme.onSurface
    val corner = 4.dp
    // Only the outer corners of the group are rounded; start and end follow the layout direction.
    val shape =
        if (first) {
            RoundedCornerShape(topStart = corner, bottomStart = corner)
        } else {
            RoundedCornerShape(topEnd = corner, bottomEnd = corner)
        }
    Box(
        modifier =
            modifier
                .minimumInteractiveComponentSize()
                .size(width = 88.dp, height = 36.dp)
                .clip(shape)
                .background(if (checked) tint.copy(alpha = 0.08f) else QuranThemeTokens.colors.groupedBackground)
                .border(width = 1.dp, color = if (checked) tint else onSurface.copy(alpha = 0.12f), shape = shape)
                .selectable(selected = checked, onClick = onClick, role = Role.RadioButton),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (checked) tint else onSurface.copy(alpha = 0.6f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
