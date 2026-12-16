package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_auto_reveal
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_tools
import com.haithamassoli.aywabayan.ui.resources.practice_auto
import com.haithamassoli.aywabayan.ui.resources.practice_auto_short
import com.haithamassoli.aywabayan.ui.resources.practice_faster
import com.haithamassoli.aywabayan.ui.resources.practice_hide
import com.haithamassoli.aywabayan.ui.resources.practice_hide_page
import com.haithamassoli.aywabayan.ui.resources.practice_hide_short
import com.haithamassoli.aywabayan.ui.resources.practice_hide_word
import com.haithamassoli.aywabayan.ui.resources.practice_next_ayah
import com.haithamassoli.aywabayan.ui.resources.practice_next_page
import com.haithamassoli.aywabayan.ui.resources.practice_next_short
import com.haithamassoli.aywabayan.ui.resources.practice_next_word
import com.haithamassoli.aywabayan.ui.resources.practice_pace_caption
import com.haithamassoli.aywabayan.ui.resources.practice_pause
import com.haithamassoli.aywabayan.ui.resources.practice_pause_short
import com.haithamassoli.aywabayan.ui.resources.practice_previous_page
import com.haithamassoli.aywabayan.ui.resources.practice_previous_short
import com.haithamassoli.aywabayan.ui.resources.practice_recite_short
import com.haithamassoli.aywabayan.ui.resources.practice_seconds
import com.haithamassoli.aywabayan.ui.resources.practice_show
import com.haithamassoli.aywabayan.ui.resources.practice_show_page
import com.haithamassoli.aywabayan.ui.resources.practice_show_word
import com.haithamassoli.aywabayan.ui.resources.practice_slower
import com.haithamassoli.aywabayan.ui.resources.practice_step_unit
import com.haithamassoli.aywabayan.ui.resources.practice_tools
import com.haithamassoli.aywabayan.ui.resources.practice_unit_ayah
import com.haithamassoli.aywabayan.ui.resources.practice_unit_word
import com.haithamassoli.aywabayan.ui.resources.practice_word_card_next
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * The controls under the page in the memorization mode ([PracticeBar]): the step or pace row, the floating toolbar
 * and the «سمّع» button.
 */

/** «＋ الآية التالية» and «− أخفِ» joined, holding either covers the page; then the آية/كلمة step beside them. */
@Composable
internal fun StepRow(practice: Memorization) {
    Row(
        Modifier.fillMaxWidth().height(StepRowHeight),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).fillMaxHeight().semantics { isTraversalGroup = true },
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            val byWord = practice.options.byWord
            // The spoken name says what is shown or hidden, and contains the visible label for voice control.
            StepButton(
                practice,
                show = true,
                label = if (byWord) Res.string.practice_next_word else Res.string.practice_next_ayah,
                shape = ButtonGroupDefaults.connectedLeadingButtonShape,
                Modifier.weight(SHOW_SHARE).fillMaxHeight(),
            )
            StepButton(
                practice,
                show = false,
                label = Res.string.practice_hide_short,
                shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
        StepUnit(practice)
    }
}

/**
 * Keep both click and hold on one target, with the hold named for screen readers. The show button also carries
 * the word card of the next hidden word as a custom action: a screen reader cannot hold a word on the page.
 *
 * @param label what the button shows; it is spoken as what it shows or hides, «إظهار الآية التالية», which
 *   contains the visible label for voice control.
 * @param vertical the icon over the label, in the narrow rail beside the page of two panes ([StepRail]); otherwise
 *   beside it, in the step row.
 */
@Composable
internal fun StepButton(
    practice: Memorization,
    show: Boolean,
    label: StringResource,
    shape: Shape,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
) {
    val byWord = practice.options.byWord
    val name =
        stringResource(
            when {
                show && byWord -> Res.string.practice_show_word
                show -> Res.string.practice_show
                byWord -> Res.string.practice_hide_word
                else -> Res.string.practice_hide
            },
        )
    val longLabel = stringResource(if (show) Res.string.practice_show_page else Res.string.practice_hide_page)
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, MaterialTheme.motionScheme.fastSpatialSpec())
    val ink = if (show) scheme.onPrimary else scheme.onPrimaryContainer
    val cardLabel = stringResource(Res.string.practice_word_card_next)
    val hidden = if (show) practice.nextHiddenWord() else null
    val target =
        modifier
            .clip(shape)
            .background(if (show) scheme.primary else scheme.primaryContainer)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onLongClickLabel = longLabel,
                onLongClick = { practice.setPageVisible(show) },
                onClick = { practice.step(show) },
            ).semantics {
                contentDescription = name
                if (hidden != null) {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(cardLabel) {
                                practice.choosingColor = hidden
                                true
                            },
                        )
                }
            }
    StepButtonContent(show, stringResource(label), ink, { scale }, vertical, target)
}

/** ＋ or − beside the label, or over it in the rail; the sign shrinks while pressed. */
@Composable
private fun StepButtonContent(
    show: Boolean,
    label: String,
    ink: Color,
    scale: () -> Float,
    vertical: Boolean,
    modifier: Modifier = Modifier,
) {
    val icon: @Composable () -> Unit = {
        Icon(
            painterResource(if (show) Res.drawable.ic_add else Res.drawable.ic_remove),
            null,
            Modifier.size(if (vertical) 24.dp else 20.dp).graphicsLayer {
                scaleX = scale()
                scaleY = scale()
            },
            tint = ink,
        )
    }
    if (vertical) {
        Column(
            modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            icon()
            FittedLabel(label, ink)
        }
    } else {
        Row(
            modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(Modifier.width(6.dp))
            FittedLabel(label, ink)
        }
    }
}

/** One line that shrinks at large text sizes instead of wrapping out of a row of fixed height. */
@Composable
private fun FittedLabel(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.labelLargeEmphasized
    BasicText(
        text,
        modifier.clearAndSetSemantics {},
        style = style.copy(color = color, textAlign = TextAlign.Center, textDirection = TextDirection.Content),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = MIN_LABEL_SP.sp, maxFontSize = style.fontSize),
    )
}

/**
 * آية or كلمة: the same setting as «إظهار كلمة كلمة» in the settings, at hand while stepping. Each choice is spoken
 * with the group's name, «خطوة الإظهار: آية», since a bare «آية» does not say what it chooses.
 */
@Composable
internal fun StepUnit(practice: Memorization) {
    val byWord = practice.options.byWord
    Row(
        Modifier
            .selectableGroup()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        listOf(false to Res.string.practice_unit_ayah, true to Res.string.practice_unit_word).forEach { (word, label) ->
            val checked = byWord == word
            val text = stringResource(label)
            val name = stringResource(Res.string.practice_step_unit, text)
            ToggleButton(
                checked = checked,
                onCheckedChange = { practice.stepByWord(word) },
                modifier =
                    Modifier.height(48.dp).widthIn(min = 52.dp).semantics {
                        role = Role.RadioButton
                        selected = checked
                        contentDescription = name
                    },
                shapes =
                    if (word) {
                        ButtonGroupDefaults.connectedTrailingButtonShapes()
                    } else {
                        ButtonGroupDefaults.connectedLeadingButtonShapes()
                    },
                colors =
                    ToggleButtonDefaults.colors(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
                Text(
                    text,
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The interval of the automatic reveal: «أبطأ» on the right, «أسرع» on the left, the seconds between. */
@Composable
internal fun PaceRow(practice: Memorization) {
    val scheme = MaterialTheme.colorScheme
    val buttonColors =
        ButtonDefaults.buttonColors(
            containerColor = scheme.surfaceContainerLowest,
            contentColor = scheme.onPrimaryContainer,
        )
    Row(
        Modifier
            .fillMaxWidth()
            .height(StepRowHeight)
            .background(scheme.primaryContainer, CircleShape)
            .padding(horizontal = 6.dp)
            .semantics { isTraversalGroup = true },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = { practice.pace(slower = true) },
            shapes = ButtonDefaults.shapes(),
            colors = buttonColors,
            modifier = Modifier.heightIn(min = 44.dp),
        ) {
            Text(stringResource(Res.string.practice_slower), style = MaterialTheme.typography.labelLargeEmphasized)
        }
        Column(
            Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FittedLabel(
                stringResource(Res.string.practice_seconds, secondsLabel(practice.options.tenths)),
                scheme.onPrimaryContainer,
            )
            Text(
                stringResource(Res.string.practice_pace_caption),
                color = scheme.onPrimaryContainer,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = { practice.pace(slower = false) },
            shapes = ButtonDefaults.shapes(),
            colors = buttonColors,
            modifier = Modifier.heightIn(min = 44.dp),
        ) {
            Text(stringResource(Res.string.practice_faster), style = MaterialTheme.typography.labelLargeEmphasized)
        }
    }
}

/**
 * The floating toolbar: «الأدوات», the page arrows and the automatic reveal. Each item shows its name under its icon;
 * on a narrow window or at a large text size the names give way to icons that say them on a long press and to a
 * screen reader, so nothing is cut off.
 *
 * @param labelledArrows the page arrows show «السابقة» and «التالية» under them too, as in the panel of two panes,
 *   which has the room; under the page of a phone they stay icons.
 */
@Composable
internal fun PracticeToolbar(
    practice: Memorization,
    openTools: () -> Unit,
    navigate: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labelledArrows: Boolean = false,
) {
    val colors = AyWaBayanThemeTokens.colors
    BoxWithConstraints(modifier) {
        val compact = maxWidth < CompactToolbarWidth || LocalDensity.current.fontScale > COMPACT_FONT_SCALE
        HorizontalFloatingToolbar(
            expanded = true,
            modifier = Modifier.fillMaxWidth(),
            colors =
                FloatingToolbarDefaults.standardFloatingToolbarColors(
                    toolbarContainerColor = colors.quranBars,
                    toolbarContentColor = colors.text,
                ),
            contentPadding = PaddingValues(horizontal = 6.dp),
        ) {
            ToolbarItem(Res.drawable.ic_tools, Res.string.practice_tools, Res.string.practice_tools, compact) {
                openTools()
            }
            val labelled = labelledArrows && !compact
            TurnPage(next = false, enabled = practice.page > 1, labelled) { navigate(practice.page - 1) }
            TurnPage(next = true, enabled = practice.page < Mushaf.PAGE_COUNT, labelled) {
                navigate(practice.page + 1)
            }
            val playing = practice.playing
            ToolbarItem(
                if (playing) Res.drawable.ic_pause else Res.drawable.ic_auto_reveal,
                if (playing) Res.string.practice_pause_short else Res.string.practice_auto_short,
                if (playing) Res.string.practice_pause else Res.string.practice_auto,
                compact,
                active = playing,
            ) { practice.playing = !playing }
        }
    }
}

/** An icon over its name, filled and squarer while [active], so the state does not rest on colour alone. */
@Composable
private fun RowScope.ToolbarItem(
    icon: DrawableResource,
    label: StringResource,
    description: StringResource,
    compact: Boolean,
    active: Boolean = false,
    enabled: Boolean = true,
    turn: Float? = null,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(description)
    val corner by animateDpAsState(
        if (active) ToolbarItemHeight * SQUARE_CORNER else ToolbarItemHeight / 2,
        MaterialTheme.motionScheme.fastSpatialSpec(),
    )
    val container = if (active) scheme.primary else Color.Transparent
    val content =
        when {
            active -> scheme.onPrimary
            enabled -> AyWaBayanThemeTokens.colors.text
            else -> AyWaBayanThemeTokens.colors.tertiaryText
        }
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        LabelledOnLongPress(name) {
            Surface(
                onClick = onClick,
                enabled = enabled,
                shape = RoundedCornerShape(corner),
                color = container,
                contentColor = content,
                modifier =
                    Modifier
                        .height(if (compact) 48.dp else ToolbarItemHeight)
                        .widthIn(min = if (compact) 48.dp else ToolbarItemMinWidth)
                        .semantics { contentDescription = name },
            ) {
                Column(
                    Modifier.padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    // An arrow points ahead in the reading direction: mirrored in RTL, then turned.
                    val arrow = turn?.let { Modifier.mirroredInRtl().rotate(it) } ?: Modifier
                    Icon(painterResource(icon), null, arrow.size(22.dp))
                    if (!compact) {
                        Text(
                            stringResource(label),
                            Modifier.clearAndSetSemantics {},
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.TurnPage(
    next: Boolean,
    enabled: Boolean,
    labelled: Boolean,
    click: () -> Unit,
) {
    val description = if (next) Res.string.practice_next_page else Res.string.practice_previous_page
    val turn = if (next) 0f else HALF_TURN
    if (labelled) {
        val label = if (next) Res.string.practice_next_short else Res.string.practice_previous_short
        ToolbarItem(
            Res.drawable.ic_study_chevron,
            label,
            description,
            compact = false,
            enabled = enabled,
            turn = turn,
            onClick = click,
        )
        return
    }
    val name = stringResource(description)
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        LabelledOnLongPress(name) {
            IconButton(
                onClick = click,
                enabled = enabled,
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    painterResource(Res.drawable.ic_study_chevron),
                    name,
                    Modifier.mirroredInRtl().rotate(turn),
                    tint = if (enabled) AyWaBayanThemeTokens.colors.text else AyWaBayanThemeTokens.colors.tertiaryText,
                )
            }
        }
    }
}

/** «سمّع», apart from the toolbar: the microphone starts a take that follows the voice across the mushaf. */
@Composable
internal fun ReciteButton(
    enabled: Boolean,
    recite: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    FloatingActionButton(
        // A floating action button has no disabled state; the words of the page are only missing while it loads.
        onClick = { if (enabled) recite() },
        modifier = Modifier.size(ReciteButtonSize).semantics { if (!enabled) disabled() },
        shape = FloatingActionButtonDefaults.mediumShape,
        // Material's disabled colours, so the button does not invite a tap that does nothing.
        containerColor = if (enabled) scheme.primary else scheme.onSurface.copy(alpha = DISABLED_CONTAINER_ALPHA),
        contentColor = if (enabled) scheme.onPrimary else scheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA),
        elevation =
            if (enabled) {
                FloatingActionButtonDefaults.elevation()
            } else {
                FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)
            },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(Res.drawable.ic_recite), null, Modifier.size(26.dp))
            Text(
                stringResource(Res.string.practice_recite_short),
                style = MaterialTheme.typography.labelMediumEmphasized,
                maxLines = 1,
            )
        }
    }
}

private val ToolbarItemHeight: Dp = 56.dp
private val ToolbarItemMinWidth = 60.dp

/** Below this the four labelled items of the toolbar would no longer fit beside the «سمّع» button. */
private val CompactToolbarWidth = 280.dp
private const val COMPACT_FONT_SCALE = 1.3f
private const val SHOW_SHARE = 1.4f
private const val MIN_LABEL_SP = 11
private const val SQUARE_CORNER = 0.3f
private const val PRESSED_SCALE = 0.78f
private const val HALF_TURN = 180f
private const val DISABLED_CONTAINER_ALPHA = 0.12f
private const val DISABLED_CONTENT_ALPHA = 0.38f
