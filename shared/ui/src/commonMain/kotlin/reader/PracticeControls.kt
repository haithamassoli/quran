package com.haithamassoli.aywabayan.ui.reader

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.edged
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_tools
import com.haithamassoli.aywabayan.ui.resources.practice_hide
import com.haithamassoli.aywabayan.ui.resources.practice_hide_page
import com.haithamassoli.aywabayan.ui.resources.practice_hide_word
import com.haithamassoli.aywabayan.ui.resources.practice_next_ayah
import com.haithamassoli.aywabayan.ui.resources.practice_next_page
import com.haithamassoli.aywabayan.ui.resources.practice_next_word
import com.haithamassoli.aywabayan.ui.resources.practice_previous_page
import com.haithamassoli.aywabayan.ui.resources.practice_recite_short
import com.haithamassoli.aywabayan.ui.resources.practice_show
import com.haithamassoli.aywabayan.ui.resources.practice_show_page
import com.haithamassoli.aywabayan.ui.resources.practice_show_word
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
 * The controls of the memorization mode that its layouts share ([PracticeChrome]): ＋ and −, «سمّع», the page arrows
 * and «الأدوات». In [PracticeBar] they are the step row over a bar; on a phone [PracticeOverPage] divides them between
 * a slim bar and what floats over the page.
 */

/**
 * «＋ الآية التالية» and a round «−» at the start of the row, small: the page is the tool, and the reader also shows
 * an ayah by tapping its number. Holding either covers the page or shows it all, as the eye of the top row does.
 */
@Composable
internal fun StepRow(practice: Memorization) {
    Row(
        Modifier.fillMaxWidth().height(StepRowHeight).semantics { isTraversalGroup = true },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val scheme = MaterialTheme.colorScheme
        val byWord = practice.options.byWord
        // The spoken name says what is shown or hidden, and contains the visible label for voice control.
        StepButton(
            practice,
            show = true,
            label = if (byWord) Res.string.practice_next_word else Res.string.practice_next_ayah,
            shape = CircleShape,
            Modifier.widthIn(max = MaxStepWidth).minimumInteractiveComponentSize().height(StepButtonHeight),
            container = scheme.primaryContainer,
            ink = scheme.onPrimaryContainer,
        )
        StepButton(
            practice,
            show = false,
            label = null,
            shape = CircleShape,
            Modifier.minimumInteractiveComponentSize().size(StepButtonHeight),
            container = scheme.surfaceContainerHigh,
            ink = scheme.onSurfaceVariant,
        )
    }
}

/**
 * Keep both click and hold on one target, with the hold named for screen readers. The show button also carries
 * the word card of the next hidden word as a custom action: a screen reader cannot hold a word on the page.
 *
 * @param label what the button shows beside its sign, or `null` for the sign alone; it is spoken as what it shows
 *   or hides, «إظهار الآية التالية», which contains the visible label for voice control.
 * @param vertical the icon over the label, in the narrow rail beside the page of two panes ([StepRail]); otherwise
 *   beside it, in the step row.
 */
@Composable
internal fun StepButton(
    practice: Memorization,
    show: Boolean,
    label: StringResource?,
    shape: Shape,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    container: Color = if (show) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
    ink: Color = if (show) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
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
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, MaterialTheme.motionScheme.fastSpatialSpec())
    val cardLabel = stringResource(Res.string.practice_word_card_next)
    val hidden = if (show) practice.nextHiddenWord() else null
    val target =
        modifier
            .clip(shape)
            .background(container)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onLongClickLabel = longLabel,
                onLongClick = { practice.stepWholePage(show) },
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
    StepButtonContent(show, label?.let { stringResource(it) }, ink, { scale }, vertical, target)
}

/** ＋ or − beside the label, over it in the rail, or alone; the sign shrinks while pressed. */
@Composable
private fun StepButtonContent(
    show: Boolean,
    label: String?,
    ink: Color,
    scale: () -> Float,
    vertical: Boolean,
    modifier: Modifier = Modifier,
) {
    val icon: @Composable () -> Unit = {
        Icon(
            painterResource(if (show) Res.drawable.ic_add else Res.drawable.ic_remove),
            null,
            Modifier.size(if (vertical) 24.dp else 18.dp).graphicsLayer {
                scaleX = scale()
                scaleY = scale()
            },
            tint = ink,
        )
    }
    if (label == null) {
        Box(modifier, contentAlignment = Alignment.Center) { icon() }
    } else if (vertical) {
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
            modifier.padding(start = 12.dp, end = 16.dp),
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
internal fun FittedLabel(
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

/**
 * The one bar under the step row: «سمّع» first, the widest and the only filled button, since a take is what the mode
 * leads to; then the page arrows and, past a divider, «الأدوات». On a narrow window or at a large text size «سمّع»
 * gives up its name for its icon, which a long press and a screen reader name, so the arrows never wrap.
 */
@Composable
internal fun PracticeDock(
    practice: Memorization,
    recite: () -> Unit,
    openTools: () -> Unit,
    navigate: (Int) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    BoxWithConstraints {
        val compact = maxWidth < CompactDockWidth || LocalDensity.current.fontScale > COMPACT_FONT_SCALE
        Row(
            Modifier
                .fillMaxWidth()
                .height(DockHeight)
                .background(colors.quranBars, CircleShape)
                .edged(CircleShape)
                .padding(horizontal = DockPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReciteButton(practice.words.isNotEmpty(), compact, recite)
            Spacer(Modifier.weight(1f))
            TurnPage(next = false, enabled = practice.page > 1) { navigate(practice.page - 1) }
            TurnPage(next = true, enabled = practice.page < Mushaf.PAGE_COUNT) { navigate(practice.page + 1) }
            VerticalDivider(Modifier.padding(horizontal = 4.dp).height(24.dp), color = colors.separator)
            DockIcon(Res.drawable.ic_tools, stringResource(Res.string.practice_tools), onClick = openTools)
        }
    }
}

@Composable
internal fun TurnPage(
    next: Boolean,
    enabled: Boolean,
    click: () -> Unit,
) {
    val name = stringResource(if (next) Res.string.practice_next_page else Res.string.practice_previous_page)
    // An arrow points ahead in the reading direction: mirrored in RTL, then turned.
    DockIcon(
        Res.drawable.ic_study_chevron,
        name,
        onClick = click,
        enabled = enabled,
        turn = if (next) 0f else HALF_TURN,
    )
}

/**
 * An icon alone in the bar or in the top row: its name on a long press and to a screen reader. A [turn] marks an
 * arrow: it is mirrored in RTL, then turned by that many degrees.
 */
@Composable
internal fun DockIcon(
    icon: DrawableResource,
    name: String,
    onClick: () -> Unit,
    tint: Color = AyWaBayanThemeTokens.colors.text,
    enabled: Boolean = true,
    turn: Float? = null,
) {
    LabelledOnLongPress(name) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                painterResource(icon),
                name,
                if (turn == null) Modifier else Modifier.mirroredInRtl().rotate(turn),
                tint = if (enabled) tint else AyWaBayanThemeTokens.colors.tertiaryText,
            )
        }
    }
}

/** A [DockIcon] that is on or off, tinted while on. */
@Composable
internal fun DockToggle(
    icon: DrawableResource,
    name: String,
    checked: Boolean,
    onClick: () -> Unit,
    tint: Color = AyWaBayanThemeTokens.colors.text,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    LabelledOnLongPress(name) {
        FilledTonalIconToggleButton(
            checked = checked,
            onCheckedChange = { onClick() },
            enabled = enabled,
            shapes = IconButtonDefaults.toggleableShapes(),
            colors =
                IconButtonDefaults.filledTonalIconToggleButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = tint,
                    checkedContainerColor = scheme.primaryContainer,
                    checkedContentColor = scheme.onPrimaryContainer,
                ),
            // The name sits on the toggle, not on its icon: on iOS a named icon is a second element after the switch.
            modifier = Modifier.size(48.dp).semantics { contentDescription = name },
        ) {
            Icon(painterResource(icon), null)
        }
    }
}

/** «سمّع»: the microphone starts a take that follows the voice across the mushaf. */
@Composable
internal fun ReciteButton(
    enabled: Boolean,
    compact: Boolean,
    recite: () -> Unit,
) {
    val name = stringResource(Res.string.practice_recite_short)
    val content: @Composable () -> Unit = {
        Button(
            // The words of the page are only missing while it loads.
            onClick = recite,
            enabled = enabled,
            shapes = ButtonDefaults.shapes(),
            contentPadding =
                if (compact) {
                    PaddingValues(
                        horizontal = 14.dp,
                    )
                } else {
                    PaddingValues(start = 18.dp, end = 22.dp)
                },
            modifier = Modifier.height(48.dp).semantics { contentDescription = name },
        ) {
            Icon(painterResource(Res.drawable.ic_recite), null, Modifier.size(20.dp))
            if (!compact) {
                Spacer(Modifier.width(8.dp))
                Text(
                    name,
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                )
            }
        }
    }
    if (compact) LabelledOnLongPress(name, content) else content()
}

/** The bar's height: a 48dp button with a little room around it. */
private val DockHeight = 60.dp
private val DockPadding = 6.dp
private val StepButtonHeight = 40.dp

/** The step button keeps to its label on a wide window instead of stretching across the row. */
private val MaxStepWidth = 280.dp

/** Below this «سمّع», the arrows and «الأدوات» would no longer fit with the name of «سمّع». */
private val CompactDockWidth = 300.dp
internal const val COMPACT_FONT_SCALE = 1.5f
private const val MIN_LABEL_SP = 11
private const val PRESSED_SCALE = 0.78f
private const val HALF_TURN = 180f
