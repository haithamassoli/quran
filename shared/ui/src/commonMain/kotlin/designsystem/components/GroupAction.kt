package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One button of an [ActionGroup].
 *
 * @param label what the button does, for a screen reader and for a long press: the button itself shows no text.
 * @param squarer less round at rest too, as a play button is while it plays.
 * @param state what it is set to, read after the label.
 * @param share its part of the row's width beside the others, so that the main action can be the widest.
 */
internal class GroupAction(
    val label: String,
    val colors: IconButtonColors,
    val onClick: () -> Unit,
    val height: Dp = ActionHeight,
    val share: Float = 1f,
    val enabled: Boolean = true,
    val squarer: Boolean = false,
    val state: String? = null,
    val content: @Composable () -> Unit,
)

/**
 * A row of icon buttons that answer a press together, as Material 3 Expressive has it: the pressed one grows and turns
 * squarer while its neighbours make room for it. The buttons share the whole width, so none of them ever overflows.
 */
@Composable
internal fun ActionGroup(
    actions: List<GroupAction>,
    modifier: Modifier = Modifier,
) {
    ButtonGroup(
        overflowIndicator = {},
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ActionSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEach { action ->
            customItem(
                buttonGroupContent = {
                    val presses = remember { MutableInteractionSource() }
                    // A tooltip does not pass its modifier on to the group, which needs the share of each child.
                    Box(Modifier.weight(action.share).animateWidth(presses)) {
                        LabelledOnLongPress(action.label) { ActionButton(action, presses) }
                    }
                },
                menuContent = {},
            )
        }
    }
}

@Composable
private fun ActionButton(
    action: GroupAction,
    presses: MutableInteractionSource,
) {
    FilledIconButton(
        onClick = action.onClick,
        shapes = morphingShapes(action.squarer, action.height, presses),
        modifier =
            Modifier.fillMaxWidth().height(action.height).semantics {
                contentDescription = action.label
                action.state?.let { stateDescription = it }
            },
        enabled = action.enabled,
        colors = action.colors,
        interactionSource = presses,
        content = action.content,
    )
}

/**
 * Round, squarer, and squarest under the finger. One animation goes through all three: the one inside the button starts
 * over whenever its shapes change, so a toggled button would jump.
 */
@Composable
internal fun morphingShapes(
    squarer: Boolean,
    height: Dp,
    presses: InteractionSource,
): IconButtonShapes {
    val pressed by presses.collectIsPressedAsState()
    val corner by animateDpAsState(
        height *
            when {
                pressed -> PRESSED_CORNER
                squarer -> SQUARE_CORNER
                else -> ROUND_CORNER
            },
        MaterialTheme.motionScheme.fastSpatialSpec(),
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    return IconButtonDefaults.shapes(shape, shape)
}

// Parts of the button's height, as the small and large buttons of Material have them.
private const val PRESSED_CORNER = 0.2f
private const val SQUARE_CORNER = 0.3f
private const val ROUND_CORNER = 0.5f

/** An icon alone has to be able to say its name. */
@Composable
internal fun LabelledOnLongPress(
    label: String,
    content: @Composable () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        content = content,
    )
}

internal val ActionHeight = 48.dp
private val ActionSpacing = 8.dp
