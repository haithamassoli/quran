package com.haithamassoli.aywabayan.ui.study.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.study.StudyTextBlock

/** الصفحة: its benefits. */
@Composable
internal fun PageSegment(page: Loadable<PagePart>) {
    SegmentBody(page, item = { it.page }) { part ->
        ScrollingBody {
            GroupedCard {
                part.benefits.forEachIndexed { index, benefit ->
                    if (index > 0) CardDivider()
                    Row(Modifier.padding(16.dp)) {
                        Box(
                            Modifier
                                .padding(top = 14.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(AyWaBayanThemeTokens.colors.tint),
                        )
                        Spacer(Modifier.width(12.dp))
                        StudyTextBlock(benefit, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
