package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.ic_visibility_off
import com.haithamassoli.aywabayan.ui.resources.tour_goal_listening
import com.haithamassoli.aywabayan.ui.resources.tour_goal_listening_body
import com.haithamassoli.aywabayan.ui.resources.tour_goal_memorizing
import com.haithamassoli.aywabayan.ui.resources.tour_goal_memorizing_body
import com.haithamassoli.aywabayan.ui.resources.tour_goal_reading
import com.haithamassoli.aywabayan.ui.resources.tour_goal_reading_body
import com.haithamassoli.aywabayan.ui.resources.tour_goal_study
import com.haithamassoli.aywabayan.ui.resources.tour_goal_study_body
import com.haithamassoli.aywabayan.ui.resources.tour_goals
import com.haithamassoli.aywabayan.ui.resources.tour_goals_body
import com.haithamassoli.aywabayan.ui.resources.tour_goals_count
import com.haithamassoli.aywabayan.ui.resources.tour_goals_none
import com.haithamassoli.aywabayan.ui.resources.tour_welcome
import com.haithamassoli.aywabayan.ui.resources.tour_welcome_body
import com.haithamassoli.aywabayan.ui.resources.tour_welcome_listen
import com.haithamassoli.aywabayan.ui.resources.tour_welcome_memorize
import com.haithamassoli.aywabayan.ui.resources.tour_welcome_read
import com.haithamassoli.aywabayan.ui.resources.tour_welcome_study
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WelcomeStep(reduced: Boolean) {
    StepColumn(
        arrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WelcomeArt(reduced)
        Text(
            stringResource(Res.string.tour_welcome),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLargeEmphasized,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(Res.string.tour_welcome_body),
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.7.em),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The book on a slowly turning cookie, with the four things the app is for around it. Decorative: the body under
 * it says the same words, so screen readers skip it. The turn stops when the system asks for less motion.
 */
@Composable
private fun WelcomeArt(reduced: Boolean) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, ART_SIZE.dp)
        Box(Modifier.size(side), contentAlignment = Alignment.Center) {
            val turn =
                if (reduced) {
                    0f
                } else {
                    val transition = rememberInfiniteTransition()
                    val angle by transition.animateFloat(
                        0f,
                        FULL_TURN,
                        infiniteRepeatable(tween(TURN_MILLIS, easing = LinearEasing), RepeatMode.Restart),
                    )
                    angle
                }
            Box(
                Modifier
                    .size(side - 40.dp)
                    .graphicsLayer { rotationZ = turn }
                    .background(colors.primaryContainer, MaterialShapes.Cookie12Sided.toShape()),
            )
            Box(
                Modifier.size(side * BOOK_SHARE).background(colors.primary, MaterialShapes.Cookie6Sided.toShape()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(Res.drawable.ic_menu_book), null, Modifier.size(56.dp), tint = colors.onPrimary)
            }
            // In the RTL layout Start is the right edge: «اقرأ» comes first, at the top right.
            WelcomeLabel(
                Res.string.tour_welcome_read,
                Modifier.align(Alignment.TopStart).padding(top = 18.dp, start = 6.dp),
                outlined = true,
            )
            WelcomeLabel(
                Res.string.tour_welcome_study,
                Modifier.align(Alignment.TopEnd).padding(top = 46.dp),
                container = colors.secondaryContainer,
                content = colors.onSecondaryContainer,
                shape = RoundedCornerShape(12.dp),
            )
            WelcomeLabel(
                Res.string.tour_welcome_memorize,
                Modifier.align(Alignment.BottomStart).padding(bottom = 40.dp),
                container = colors.primary,
                content = colors.onPrimary,
                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 12.dp, bottomEnd = 12.dp),
            )
            WelcomeLabel(
                Res.string.tour_welcome_listen,
                Modifier.align(Alignment.BottomEnd).padding(bottom = 14.dp, end = 22.dp),
                outlined = true,
            )
        }
    }
}

@Composable
private fun WelcomeLabel(
    text: StringResource,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: Color = MaterialTheme.colorScheme.onSurface,
    shape: Shape = CircleShape,
) {
    val border = if (outlined) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape) else Modifier
    Text(
        stringResource(text),
        modifier
            .background(container, shape)
            .then(border)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = content,
    )
}

private class GoalCard(
    val goal: TourGoal,
    val title: StringResource,
    val body: StringResource,
    val icon: DrawableResource,
    val directional: Boolean = false,
)

private val goalCards =
    listOf(
        GoalCard(
            TourGoal.READING,
            Res.string.tour_goal_reading,
            Res.string.tour_goal_reading_body,
            Res.drawable.ic_menu_book,
        ),
        GoalCard(
            TourGoal.MEMORIZING,
            Res.string.tour_goal_memorizing,
            Res.string.tour_goal_memorizing_body,
            Res.drawable.ic_visibility_off,
        ),
        GoalCard(
            TourGoal.LISTENING,
            Res.string.tour_goal_listening,
            Res.string.tour_goal_listening_body,
            Res.drawable.ic_headphones,
        ),
        GoalCard(
            TourGoal.STUDY,
            Res.string.tour_goal_study,
            Res.string.tour_goal_study_body,
            Res.drawable.ic_reader_tafsir,
            directional = true,
        ),
    )

@Composable
internal fun GoalsStep(
    goals: Set<TourGoal>,
    toggle: (TourGoal) -> Unit,
) {
    StepColumn(arrangement = Arrangement.spacedBy(24.dp)) {
        LessonIntro(stringResource(Res.string.tour_goals), stringResource(Res.string.tour_goals_body))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            goalCards.chunked(2).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { card ->
                        GoalTile(card, card.goal in goals, { toggle(card.goal) }, Modifier.weight(1f))
                    }
                }
            }
        }
        val summary =
            if (goals.isEmpty()) {
                stringResource(Res.string.tour_goals_none)
            } else {
                stringResource(
                    Res.string.tour_goals_count,
                    goals.size.toArabicIndicDigits(),
                    goalCards.size.toArabicIndicDigits(),
                )
            }
        Text(
            summary,
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** A chosen card turns green, rounds out and gets a check, so it is told apart by shape and mark, not hue alone. */
@Composable
private fun GoalTile(
    card: GoalCard,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val corner by animateDpAsState(if (selected) 32.dp else 20.dp, motion.defaultSpatialSpec())
    val iconCorner by animateDpAsState(if (selected) 16.dp else 26.dp, motion.defaultSpatialSpec())
    val container by animateColorAsState(
        if (selected) colors.primaryContainer else colors.surfaceContainerLowest,
        motion.defaultEffectsSpec(),
    )
    val edge by animateColorAsState(
        if (selected) colors.primary else colors.surfaceVariant,
        motion.defaultEffectsSpec(),
    )
    val shape = RoundedCornerShape(corner)
    Box(
        modifier
            .fillMaxHeight()
            .heightIn(min = 176.dp)
            .clip(shape)
            .background(container)
            .border(2.dp, edge, shape)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() }),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GoalIcon(card, selected, iconCorner)
            Text(
                stringResource(card.title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
            Text(
                stringResource(card.body),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        AnimatedVisibility(
            selected,
            Modifier.align(Alignment.TopEnd).padding(12.dp),
            enter = scaleIn(motion.fastSpatialSpec()),
        ) {
            Box(
                Modifier.size(26.dp).background(colors.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(16.dp), tint = colors.onPrimary)
            }
        }
    }
}

@Composable
private fun GoalIcon(
    card: GoalCard,
    selected: Boolean,
    corner: Dp,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .padding(bottom = 6.dp)
            .size(52.dp)
            .background(if (selected) colors.primary else colors.primaryContainer, RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(card.icon),
            null,
            if (card.directional) Modifier.mirroredInRtl() else Modifier,
            tint = if (selected) colors.onPrimary else colors.primary,
        )
    }
}

private const val ART_SIZE = 300
private const val BOOK_SHARE = 0.44f
private const val FULL_TURN = 360f
private const val TURN_MILLIS = 30_000
