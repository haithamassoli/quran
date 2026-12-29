package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.edged
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_more_horiz
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.reader_tools
import com.haithamassoli.aywabayan.ui.resources.reader_tools_close
import com.haithamassoli.aywabayan.ui.resources.reader_tools_close_short
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * ⋯, which opens the tools, and ✕ while they show.
 *
 * @param named «الأدوات» stands beside the icon, : three dots alone do
 *   not say what is behind them.
 */
@Composable
internal fun ToolsButton(
    open: Boolean,
    named: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val container = if (open) scheme.primaryContainer else Color.Transparent
    val content = if (open) scheme.onPrimaryContainer else AyWaBayanThemeTokens.colors.text
    val description = stringResource(if (open) Res.string.reader_tools_close else Res.string.reader_tools)
    val state = Modifier.semantics { opens(open, onClick) }
    if (named) {
        TextButton(
            onClick = onClick,
            modifier = state.height(SurahButtonHeight).semantics { contentDescription = description },
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.textButtonColors(container, content),
            contentPadding = PaddingValues(start = ToolsNameStart, end = ToolsNameEnd),
        ) {
            ToolsIcon(open)
            Spacer(Modifier.width(ToolsNameGap))
            Text(
                stringResource(if (open) Res.string.reader_tools_close_short else Res.string.reader_tools),
                Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    } else {
        LabelledOnLongPress(description) {
            IconButton(
                onClick = onClick,
                modifier = state,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.iconButtonColors(container, content),
            ) { ToolsIcon(open, description) }
        }
    }
}

@Composable
private fun ToolsIcon(
    open: Boolean,
    description: String? = null,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(open, transitionSpec = { motion.iconSwap(scale = 0.5f) }) { closing ->
        Icon(
            painterResource(if (closing) Res.drawable.ic_study_close else Res.drawable.ic_more_horiz),
            contentDescription = description,
            Modifier.size(ToolsIconSize),
        )
    }
}

private val ToolsIconSize = 24.dp
private val ToolsNameStart = 12.dp
private val ToolsNameGap = 8.dp
private val ToolsNameEnd = 16.dp

/** What the button with its name is wide, without the name itself. */
internal val ToolsNameRoom = ToolsNameStart + ToolsIconSize + ToolsNameGap + ToolsNameEnd

/**
 * The tools with their names, stacked above the left end of the bar as Material's FAB menu stacks its items, or beside
 * the rail that holds ⋯. They pop in from the bottom, the nearest first, and choosing one closes the menu. Where
 * [modifier] or the window leaves them too little height they scroll, from the nearest up.
 *
 * @param fromRight ⋯ is at their right, in the rails of a cover screen; otherwise at their left.
 */
@Composable
internal fun ToolsMenu(
    visible: Boolean,
    tools: List<BarTool>,
    close: () -> Unit,
    modifier: Modifier = Modifier,
    fromRight: Boolean = false,
) {
    val motion = MaterialTheme.motionScheme
    val origin = if (fromRight) MenuOriginRight else MenuOriginLeft
    // All of them in the height of a phone on its side.
    val low = LocalWindowShape.current.sideways
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(),
        exit = fadeOut(motion.fastEffectsSpec()),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState(), reverseScrolling = true).padding(bottom = BarGap),
            verticalArrangement = Arrangement.spacedBy(if (low) 4.dp else 8.dp),
            horizontalAlignment = if (fromRight) AbsoluteAlignment.Right else AbsoluteAlignment.Left,
        ) {
            tools.forEachIndexed { index, tool ->
                val fromBottom = tools.size - 1 - index
                MenuItem(
                    tool,
                    low,
                    onClick = {
                        close()
                        tool.onClick()
                    },
                    modifier =
                        Modifier.animateEnterExit(
                            enter =
                                fadeIn(tween(MENU_FADE_MILLIS, delayMillis = fromBottom * MENU_STAGGER_MILLIS)) +
                                    scaleIn(motion.fastSpatialSpec(), initialScale = 0.7f, origin),
                            exit =
                                fadeOut(motion.fastEffectsSpec()) +
                                    scaleOut(motion.fastSpatialSpec(), targetScale = 0.85f, origin),
                        ),
                )
            }
        }
    }
}

private const val MENU_FADE_MILLIS = 160
private const val MENU_STAGGER_MILLIS = 45

/** The menu grows from its bottom corner on the side of ⋯. */
private val MenuOriginLeft = TransformOrigin(0.1f, 1f)
private val MenuOriginRight = TransformOrigin(0.9f, 1f)

@Composable
private fun MenuItem(
    tool: BarTool,
    low: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val scheme = MaterialTheme.colorScheme
    val screen = tool.summary != null
    val content = if (screen) scheme.onPrimaryContainer else colors.text
    Row(
        modifier
            .heightIn(min = if (low) LowMenuItemHeight else MenuItemHeight)
            .shadow(ToolbarElevation, MenuItemShape)
            .clip(MenuItemShape)
            .background(if (screen) scheme.primaryContainer else colors.quranBars)
            .edged(MenuItemShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 20.dp, top = if (low) 4.dp else 8.dp, bottom = if (low) 4.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(tool.icon), contentDescription = null, Modifier.size(22.dp), tint = content)
        Column {
            Text(stringResource(tool.label), color = content, style = MaterialTheme.typography.labelLarge)
            tool.summary?.let {
                Text(stringResource(it), color = content, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private val MenuItemHeight = 52.dp
private val LowMenuItemHeight = 48.dp

/** Round at the ends with one line, and no rounder with two. */
private val MenuItemShape = RoundedCornerShape(26.dp)
