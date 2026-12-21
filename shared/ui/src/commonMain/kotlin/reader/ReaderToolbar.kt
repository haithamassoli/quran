package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.components.morphingShapes
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.follow_voice
import com.haithamassoli.aywabayan.ui.resources.ic_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.ic_more_horiz
import com.haithamassoli.aywabayan.ui.resources.ic_page_appearance
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.ic_unfold_less
import com.haithamassoli.aywabayan.ui.resources.ic_unfold_more
import com.haithamassoli.aywabayan.ui.resources.reader_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.reader_display
import com.haithamassoli.aywabayan.ui.resources.reader_listen
import com.haithamassoli.aywabayan.ui.resources.reader_next_surah
import com.haithamassoli.aywabayan.ui.resources.reader_page_and_juz
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.reader_page_short
import com.haithamassoli.aywabayan.ui.resources.reader_previous_surah
import com.haithamassoli.aywabayan.ui.resources.reader_surah_picker
import com.haithamassoli.aywabayan.ui.resources.reader_tools
import com.haithamassoli.aywabayan.ui.resources.reader_tools_close
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The toolbar and the play button beside it. In the RTL row the toolbar starts at the right, with the page and surah
 * at the right end where page 1 is, and the play button ends the row at the left, on the side the main action sits in
 * Material's floating toolbar.
 */
@Composable
internal fun SharedTransitionScope.ToolbarRow(
    playing: Boolean,
    header: (@Composable () -> Unit)?,
    page: Int,
    guide: PageGuide?,
    tools: List<BarTool>,
    open: BarMenu,
    onOpen: (BarMenu) -> Unit,
    listen: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(
            Modifier
                .weight(1f)
                .shadow(ToolbarElevation, ToolbarShape)
                .background(AyWaBayanThemeTokens.colors.quranBars, ToolbarShape)
                .consumeTaps(),
        ) {
            header?.let { items -> Box(Modifier.padding(horizontal = 4.dp)) { items() } }
            Row(
                Modifier.fillMaxWidth().height(ToolbarHeight).padding(start = 8.dp, end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Weighted, so that it is measured last: a long name at a large text size gives way to ⋯, not the
                // other way round.
                SurahButton(
                    page,
                    guide,
                    open == BarMenu.SURAH,
                    { onOpen(BarMenu.SURAH) },
                    Modifier.weight(1f, fill = false),
                )
                ToolsButton(tools, open == BarMenu.TOOLS) { onOpen(BarMenu.TOOLS) }
            }
        }
        AnimatedVisibility(
            visible = !playing,
            enter = expandHorizontally(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkHorizontally(motion.defaultSpatialSpec()) + fadeOut(motion.defaultEffectsSpec()),
        ) {
            Row {
                Spacer(Modifier.width(BarGap))
                PlayButton(listen, Modifier.morphingPlayButton(listenMorph(this@AnimatedVisibility)))
            }
        }
    }
}

/** «استماع»: the toolbar's main action, filled, squarer than round, as tall as the toolbar beside it. */
@Composable
private fun PlayButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(Res.string.reader_listen)
    val presses = remember { MutableInteractionSource() }
    LabelledOnLongPress(name) {
        FilledIconButton(
            onClick = onClick,
            modifier = modifier.shadow(ToolbarElevation, PlayShape).size(ToolbarHeight),
            shapes = morphingShapes(squarer = true, ToolbarHeight, presses),
            colors = IconButtonDefaults.filledIconButtonColors(scheme.primary, scheme.onPrimary),
            interactionSource = presses,
        ) {
            Icon(painterResource(Res.drawable.ic_study_play), contentDescription = name, Modifier.size(28.dp))
        }
    }
}

/** The shadow of the play button at rest, with the corners [morphingShapes] gives a square button. */
private val PlayShape get() = RoundedCornerShape(ToolbarHeight * 0.3f)

/**
 * «٣٨٥ · القصص»: the page and its first surah, as the page's header names it. It turns to the container colour
 * while the card it opens shows, and its arrows fold.
 */
@Composable
private fun SurahButton(
    page: Int,
    guide: PageGuide?,
    open: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val container by animateColorAsState(
        if (open) scheme.primaryContainer else colors.tertiaryBackground,
        motion.defaultEffectsSpec(),
    )
    val content by animateColorAsState(
        if (open) scheme.onPrimaryContainer else colors.text,
        motion.defaultEffectsSpec(),
    )
    val surah = guide?.surahsOn(page)?.firstOrNull()?.nameArabic
    val digits = page.toArabicIndicDigits()
    val pageName = stringResource(Res.string.reader_page_number, digits)
    val action = stringResource(Res.string.reader_surah_picker)
    Row(
        modifier
            .height(SurahButtonHeight)
            .clip(CircleShape)
            .background(container)
            .clickable(onClickLabel = action, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(pageName, surah).joinToString("، ")
                // A screen reader says whether the card is open, and the action closes it again.
                if (open) {
                    collapse {
                        onClick()
                        true
                    }
                } else {
                    expand {
                        onClick()
                        true
                    }
                }
            }.padding(start = 14.dp, end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(digits, color = content, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1)
        if (surah != null) {
            Text(
                SURAH_SEPARATOR.trim(),
                color = content.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                surah,
                Modifier.weight(1f, fill = false).widthIn(max = SurahNameWidth),
                color = content,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FoldArrows(open, content)
    }
}

/** ⌃⌄, folding to ⌄⌃ while the card shows. */
@Composable
private fun FoldArrows(
    folded: Boolean,
    tint: Color,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = folded,
        transitionSpec = {
            (fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.6f))
                .togetherWith(
                    fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.6f),
                )
        },
    ) { shown ->
        Icon(
            painterResource(if (shown) Res.drawable.ic_unfold_less else Res.drawable.ic_unfold_more),
            contentDescription = null,
            Modifier.size(20.dp),
            tint = tint,
        )
    }
}

internal val SurahButtonHeight = 48.dp

/** Room for «الممتحنة» at the largest text size before the name fades out, leaving the ⋯ its place. */
private val SurahNameWidth = 120.dp

/** ⋯, which opens the tools, and ✕ while they show; a lone tool shows itself instead. */
@Composable
private fun ToolsButton(
    tools: List<BarTool>,
    open: Boolean,
    onClick: () -> Unit,
) {
    tools.singleOrNull()?.let { tool ->
        ToolbarButton(tool.icon, tool.label, tool.onClick)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val colors = AyWaBayanThemeTokens.colors
    val motion = MaterialTheme.motionScheme
    val name = stringResource(if (open) Res.string.reader_tools_close else Res.string.reader_tools)
    LabelledOnLongPress(name) {
        IconButton(
            onClick = onClick,
            // A screen reader says whether the menu is open, and the action closes it again.
            modifier =
                Modifier.semantics {
                    if (open) {
                        collapse {
                            onClick()
                            true
                        }
                    } else {
                        expand {
                            onClick()
                            true
                        }
                    }
                },
            shapes = IconButtonDefaults.shapes(),
            colors =
                if (open) {
                    IconButtonDefaults.iconButtonColors(scheme.primaryContainer, scheme.onPrimaryContainer)
                } else {
                    IconButtonDefaults.iconButtonColors(contentColor = colors.text)
                },
        ) {
            AnimatedContent(
                targetState = open,
                transitionSpec = {
                    (fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.5f))
                        .togetherWith(
                            fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.5f),
                        )
                },
            ) { closing ->
                Icon(
                    painterResource(if (closing) Res.drawable.ic_study_close else Res.drawable.ic_more_horiz),
                    contentDescription = name,
                    Modifier.size(24.dp),
                )
            }
        }
    }
}

/**
 * The tools with their names, stacked above the left end of the bar as Material's FAB menu stacks its items. They
 * pop in from the bottom, the nearest first, and choosing one closes the menu.
 */
@Composable
internal fun ToolsMenu(
    visible: Boolean,
    tools: List<BarTool>,
    close: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(),
        exit = fadeOut(motion.fastEffectsSpec()),
    ) {
        Column(
            Modifier.padding(bottom = BarGap),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End,
        ) {
            tools.forEachIndexed { index, tool ->
                val fromBottom = tools.size - 1 - index
                MenuItem(
                    tool,
                    onClick = {
                        close()
                        tool.onClick()
                    },
                    modifier =
                        Modifier.animateEnterExit(
                            enter =
                                fadeIn(tween(MENU_FADE_MILLIS, delayMillis = fromBottom * MENU_STAGGER_MILLIS)) +
                                    scaleIn(motion.fastSpatialSpec(), initialScale = 0.7f, MenuOrigin),
                            exit =
                                fadeOut(motion.fastEffectsSpec()) +
                                    scaleOut(motion.fastSpatialSpec(), targetScale = 0.85f, MenuOrigin),
                        ),
                )
            }
        }
    }
}

private const val MENU_FADE_MILLIS = 160
private const val MENU_STAGGER_MILLIS = 45

/** The menu grows from its bottom left corner, where ⋯ is. */
private val MenuOrigin = TransformOrigin(0.1f, 1f)

@Composable
private fun MenuItem(
    tool: BarTool,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        modifier
            .heightIn(min = MenuItemHeight)
            .shadow(ToolbarElevation, CircleShape)
            .clip(CircleShape)
            .background(colors.quranBars)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(tool.icon), contentDescription = null, Modifier.size(22.dp), tint = colors.text)
        Text(stringResource(tool.label), color = colors.text, style = MaterialTheme.typography.labelLarge)
    }
}

private val MenuItemHeight = 52.dp

/**
 * An icon alone, in the text colour: the toolbar leaves the colour to its main action. The rails also give the
 * buttons of the top bar the [tint] they have there.
 */
@Composable
internal fun ToolbarButton(
    icon: DrawableResource,
    label: StringResource,
    onClick: () -> Unit,
    tint: Boolean = false,
) {
    val name = stringResource(label)
    val colors = AyWaBayanThemeTokens.colors
    LabelledOnLongPress(name) {
        IconButton(
            onClick = onClick,
            shapes = IconButtonDefaults.shapes(),
            colors = IconButtonDefaults.iconButtonColors(contentColor = if (tint) colors.tint else colors.text),
        ) {
            Icon(painterResource(icon), contentDescription = name, modifier = Modifier.size(24.dp))
        }
    }
}

/**
 * Listening stands out as the main action of a rail, filled and squarer than the icons beside it, until a recitation
 * or a scroll brings a play button of its own. A play arrow, as on the toolbar ([PlayButton]).
 */
@Composable
internal fun ListenButton(
    running: Boolean,
    onClick: () -> Unit,
) {
    MainActionButton(Res.drawable.ic_study_play, Res.string.reader_listen, running, onClick)
}

/**
 * The action a bar or a rail is used for most: filled in the primary colours and squarer than the icons beside it,
 * and in the lighter container colours while [running] something of its own.
 */
@Composable
internal fun MainActionButton(
    icon: DrawableResource,
    label: StringResource,
    running: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(label)
    val presses = remember { MutableInteractionSource() }
    val colors =
        if (running) {
            IconButtonDefaults.filledIconButtonColors(scheme.primaryContainer, scheme.onPrimaryContainer)
        } else {
            IconButtonDefaults.filledIconButtonColors(scheme.primary, scheme.onPrimary)
        }
    LabelledOnLongPress(name) {
        FilledIconButton(
            onClick = onClick,
            modifier = Modifier.size(ListenSize),
            shapes = morphingShapes(squarer = true, ListenSize, presses),
            colors = colors,
            interactionSource = presses,
        ) {
            Icon(
                painterResource(icon),
                contentDescription = name,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private val ListenSize = 48.dp
