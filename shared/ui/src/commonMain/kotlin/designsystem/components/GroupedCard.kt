package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens

// Cards in the Ayah app's grouped style (specs/02-chrome-ui.md §3), shared by the study sheets and the index.

/** Ayah's cards use Material's default card corner, 12 dp. */
private val CardShape = RoundedCornerShape(12.dp)

/** A rounded card on the grouped background, 16 dp from the sheet edges. */
@Composable
internal fun GroupedCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = CardShape,
        color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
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
    iconTint: Color = AyWaBayanThemeTokens.colors.tint,
    subtitle: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = AyWaBayanThemeTokens.colors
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
    HorizontalDivider(thickness = 0.3.dp, color = AyWaBayanThemeTokens.colors.separator)
}
