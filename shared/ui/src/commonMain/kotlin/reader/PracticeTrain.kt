package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark_outline
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.listen_title
import com.haithamassoli.aywabayan.ui.resources.practice_train
import com.haithamassoli.aywabayan.ui.resources.practice_weak_badge
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_few
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_many
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_none
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_one
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_other
import com.haithamassoli.aywabayan.ui.resources.practice_weak_spots_two
import com.haithamassoli.aywabayan.ui.resources.recite_range
import com.haithamassoli.aywabayan.ui.resources.tools_quiz
import com.haithamassoli.aywabayan.ui.resources.tools_review
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * The «تدرّب» section of the memorization tools: its four cards, in the tools sheet and, on two panes, in the panel
 * beside the page.
 */

/** «تدرّب»: four cards, the weak-spot review first and tinted, with how many ayahs wait for it. */
@Composable
internal fun TrainSection(
    weak: Int,
    select: (PracticeTool) -> Unit,
    reciteRange: () -> Unit,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)) {
        SectionTitle(Res.string.practice_train)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrainCard(
                Res.drawable.ic_bookmark_outline,
                Res.string.tools_review,
                RoundedCornerShape(22.dp, 22.dp, 22.dp, 8.dp),
                badge = weak,
                enabled = enabled,
                compact = compact,
            ) { select(PracticeTool.REVIEW) }
            TrainCard(
                Res.drawable.ic_check,
                Res.string.tools_quiz,
                RoundedCornerShape(22.dp, 22.dp, 8.dp, 22.dp),
                enabled = enabled,
                compact = compact,
            ) { select(PracticeTool.QUIZ) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrainCard(
                Res.drawable.ic_headphones,
                Res.string.listen_title,
                RoundedCornerShape(22.dp, 8.dp, 22.dp, 22.dp),
                enabled = enabled,
                compact = compact,
            ) { select(PracticeTool.LISTEN) }
            TrainCard(
                Res.drawable.ic_recite,
                Res.string.recite_range,
                RoundedCornerShape(8.dp, 22.dp, 22.dp, 22.dp),
                enabled = enabled,
                compact = compact,
                onClick = reciteRange,
            )
        }
    }
}

/**
 * A training tool, as a card with its icon over its name. The weak-spot review is tinted and carries how many
 * ayahs wait, «١٠ للمراجعة», so the count is not taken for the marked words of «راجع»; a screen reader says it
 * after the name.
 */
@Composable
private fun RowScope.TrainCard(
    icon: DrawableResource,
    label: StringResource,
    shape: Shape,
    badge: Int? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val tinted = badge != null
    val count = badge?.let { countString(it, WeakSpotsForms, it.toArabicIndicDigits()) }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = if (tinted) scheme.tertiaryContainer else scheme.surfaceContainerLowest,
        contentColor = if (tinted) scheme.onTertiaryContainer else scheme.onSurface,
        modifier =
            Modifier.weight(1f).heightIn(min = if (compact) 60.dp else 92.dp).semantics {
                count?.let { stateDescription = it }
            },
    ) {
        val iconTint = if (tinted) scheme.tertiary else scheme.primary
        if (compact) {
            // In the tools sheet the icon stands beside the name, as in a row, so the four cards take two short rows;
            // the badge keeps its place at the far end. The panel of two panes has room for the taller cards.
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(icon), null, Modifier.size(22.dp), tint = iconTint)
                Text(
                    stringResource(label),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
                if (badge != null && badge > 0) WeakBadge(badge)
            }
            return@Surface
        }
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The badge shares the icon's row, so a longer label or a larger text size never lays it over the icon.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(icon), null, Modifier.size(24.dp), tint = iconTint)
                Spacer(Modifier.weight(1f))
                if (badge != null && badge > 0) WeakBadge(badge)
            }
            Text(stringResource(label), style = MaterialTheme.typography.titleSmallEmphasized)
        }
    }
}

/** How many ayahs wait for the weak-spot review, «١٠»: the card's state says it whole to a screen reader. */
@Composable
private fun WeakBadge(badge: Int) {
    val scheme = MaterialTheme.colorScheme
    Text(
        stringResource(Res.string.practice_weak_badge, badge.toArabicIndicDigits()),
        Modifier
            .clearAndSetSemantics {}
            .background(scheme.tertiary, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        color = scheme.onTertiary,
        style = MaterialTheme.typography.labelMediumEmphasized,
        textAlign = TextAlign.Center,
    )
}

private val WeakSpotsForms =
    CountForms(
        one = Res.string.practice_weak_spots_one,
        two = Res.string.practice_weak_spots_two,
        few = Res.string.practice_weak_spots_few,
        many = Res.string.practice_weak_spots_many,
        other = Res.string.practice_weak_spots_other,
        none = Res.string.practice_weak_spots_none,
    )
