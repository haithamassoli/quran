package com.haithamassoli.mathani.ui.study.panel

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
import com.haithamassoli.mathani.ui.designsystem.components.CardDivider
import com.haithamassoli.mathani.ui.designsystem.components.GroupedCard
import com.haithamassoli.mathani.ui.designsystem.theme.MathaniThemeTokens
import com.haithamassoli.mathani.ui.resources.Res
import com.haithamassoli.mathani.ui.resources.study_tab_benefits
import com.haithamassoli.mathani.ui.study.StudyTextBlock
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PageSegment(page: Loadable<PagePart>) {
    val tabs = listOf(stringResource(PageTab.BENEFITS.title))
    SegmentBody(
        loadable = page,
        tabs = { tabs },
        selectedTab = { 0 },
        onSelectTab = { _, _ -> },
    ) { part ->
        GroupedCard {
            part.benefits.forEachIndexed { index, benefit ->
                if (index > 0) CardDivider()
                Row(Modifier.padding(16.dp)) {
                    Box(
                        Modifier
                            .padding(top = 14.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MathaniThemeTokens.colors.tint),
                    )
                    Spacer(Modifier.width(12.dp))
                    StudyTextBlock(benefit, Modifier.weight(1f))
                }
            }
        }
    }
}

private val PageTab.title: StringResource
    get() =
        when (this) {
            PageTab.BENEFITS -> Res.string.study_tab_benefits
        }
