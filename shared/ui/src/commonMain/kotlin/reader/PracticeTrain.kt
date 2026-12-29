package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark_outline
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_test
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
import com.haithamassoli.aywabayan.ui.resources.tools_review
import com.haithamassoli.aywabayan.ui.resources.tools_test
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * The «تدرّب» section of the memorization tools: its four cards, in the tools sheet and, on two panes, in the panel
 * beside the page.
 */

/**
 * «تدرّب»: the weak-spot review first and tinted, with how many ayahs wait for it, and under it three cards of a kind: to
 * listen, to recite and to be tested.
 */
@Composable
internal fun TrainSection(
    weak: Int,
    select: (PracticeTool) -> Unit,
    reciteRange: () -> Unit,
    test: () -> Unit,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)) {
        SectionTitle(Res.string.practice_train)
        ReviewCard(weak, { select(PracticeTool.REVIEW) }, enabled, compact)
        // As high as the highest: at a large text size one name can take two lines and the others one.
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val cards = Modifier.weight(1f).fillMaxHeight()
            TrainTile(
                Res.drawable.ic_headphones,
                Res.string.listen_title,
                RoundedCornerShape(8.dp, 8.dp, 8.dp, 22.dp),
                { select(PracticeTool.LISTEN) },
                enabled,
                compact,
                cards,
            )
            TrainTile(
                Res.drawable.ic_recite,
                Res.string.recite_range,
                RoundedCornerShape(8.dp),
                reciteRange,
                enabled,
                compact,
                cards,
            )
            TrainTile(
                Res.drawable.ic_test,
                Res.string.tools_test,
                RoundedCornerShape(8.dp, 8.dp, 22.dp, 8.dp),
                test,
                enabled,
                compact,
                cards,
            )
        }
    }
}

/** One of three tools in a row: its icon over its name, both in the middle, so that a third of a phone is enough. */
@Composable
private fun TrainTile(
    icon: DrawableResource,
    label: StringResource,
    shape: Shape,
    onClick: () -> Unit,
    enabled: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
        modifier = modifier.heightIn(min = if (compact) 76.dp else 92.dp),
    ) {
        Column(
            Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(painterResource(icon), null, Modifier.size(24.dp), tint = scheme.primary)
            Text(
                stringResource(label),
                style = MaterialTheme.typography.titleSmallEmphasized,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * «راجع مواضع ضعفي», tinted, with how many ayahs wait, «١٠ للمراجعة», so the count is not taken for the marked words of
 * «راجع»; a screen reader says it after the name.
 */
@Composable
private fun ReviewCard(
    weak: Int,
    onClick: () -> Unit,
    enabled: Boolean,
    compact: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val count = countString(weak, WeakSpotsForms, weak.toArabicIndicDigits())
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(22.dp, 22.dp, 8.dp, 8.dp),
        color = scheme.tertiaryContainer,
        contentColor = scheme.onTertiaryContainer,
        modifier =
            Modifier.fillMaxWidth().heightIn(min = if (compact) 60.dp else 72.dp).semantics {
                stateDescription = count
            },
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(Res.drawable.ic_bookmark_outline), null, Modifier.size(24.dp), tint = scheme.tertiary)
            Text(
                stringResource(Res.string.tools_review),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmallEmphasized,
            )
            if (weak > 0) WeakBadge(weak)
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
