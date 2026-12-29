package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.components.morphingShapes
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.ic_unfold_less
import com.haithamassoli.aywabayan.ui.resources.ic_unfold_more
import com.haithamassoli.aywabayan.ui.resources.reader_listen
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.reader_surah_picker
import com.haithamassoli.aywabayan.ui.resources.reader_tools
import com.haithamassoli.aywabayan.ui.wird.WirdChip
import com.haithamassoli.aywabayan.ui.wird.WirdDoor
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
    open: BarMenu,
    onOpen: (BarMenu) -> Unit,
    wird: WirdDoor,
    listen: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(
            Modifier
                .weight(1f)
                .floatingBar(),
        ) {
            header?.let { items -> Box(Modifier.padding(horizontal = 4.dp)) { items() } }
            Row(
                Modifier.fillMaxWidth().height(ToolbarHeight).padding(horizontal = ToolbarPadding),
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WirdChip(wird)
                    // The ring takes the room of the name.
                    val named = wird.stand.value == null && roomForToolsName()
                    ToolsButton(open == BarMenu.TOOLS, named) { onOpen(BarMenu.TOOLS) }
                }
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
                opens(open, onClick)
            }.padding(start = SurahStart, end = SurahEnd),
        horizontalArrangement = Arrangement.spacedBy(SurahGap),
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

/** A screen reader says whether what the button opens is [open], and the action closes it again. */
internal fun SemanticsPropertyReceiver.opens(
    open: Boolean,
    onClick: () -> Unit,
) {
    val act = {
        onClick()
        true
    }
    if (open) collapse(action = act) else expand(action = act)
}

/** ⌃⌄, folding to ⌄⌃ while the card shows. */
@Composable
private fun FoldArrows(
    folded: Boolean,
    tint: Color,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(folded, transitionSpec = { motion.iconSwap(scale = 0.6f) }) { shown ->
        Icon(
            painterResource(if (shown) Res.drawable.ic_unfold_less else Res.drawable.ic_unfold_more),
            contentDescription = null,
            Modifier.size(FoldArrowsSize),
            tint = tint,
        )
    }
}

/** An icon grows from [scale] of its size as the one before it shrinks to it. */
internal fun MotionScheme.iconSwap(scale: Float): ContentTransform =
    (fadeIn(fastEffectsSpec()) + scaleIn(fastSpatialSpec(), initialScale = scale))
        .togetherWith(fadeOut(fastEffectsSpec()) + scaleOut(fastSpatialSpec(), targetScale = scale))

internal val SurahButtonHeight = 48.dp
private val ToolbarPadding = 8.dp
private val SurahStart = 14.dp
private val SurahGap = 8.dp
private val SurahEnd = 10.dp
private val FoldArrowsSize = 20.dp

/** Room for «الممتحنة» at the largest text size before the name fades out, leaving the ⋯ its place. */
private val SurahNameWidth = 120.dp

/**
 * Whether the toolbar holds «الأدوات» in words beside the longest name of a surah, at the reader's text size. Asked of
 * the longest and not of the one on the page, so that the name does not come and go as the pages turn.
 */
@Composable
private fun roomForToolsName(): Boolean {
    val measurer = rememberTextMeasurer()
    val type = MaterialTheme.typography
    val density = LocalDensity.current
    val label = stringResource(Res.string.reader_tools)
    val bar = minOf(LocalWindowShape.current.size.width - FloatingBarMargin * 2, MaxBarWidth)
    val words =
        remember(measurer, type, density, label) {
            fun width(
                text: String,
                style: TextStyle,
            ) = with(density) {
                measurer
                    .measure(text, style, maxLines = 1)
                    .size.width
                    .toDp()
            }
            val surah = LongSurahs.maxOf { width(it, type.bodyLarge) }.coerceAtMost(SurahNameWidth)
            width(LAST_PAGE.toArabicIndicDigits(), type.titleMediumEmphasized) + surah +
                width(SURAH_SEPARATOR.trim(), type.bodyMedium) + width(label, type.labelLarge)
        }
    val surahButton = SurahStart + SurahGap * 3 + FoldArrowsSize + SurahEnd
    return words + surahButton + ToolsNameRoom <= bar - ToolbarHeight - BarGap - ToolbarPadding * 2
}

private const val LAST_PAGE = 604

/** The widest names in the app's font. */
private val LongSurahs = listOf("المطففين", "المنافقون")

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
 * Listening stands out as the main action of a rail, filled in the primary colours and squarer than the icons beside
 * it, until a recitation or a scroll is [running] with a play button of its own: then it takes the lighter container
 * colours. A play arrow, as on the toolbar ([PlayButton]).
 */
@Composable
internal fun ListenButton(
    running: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(Res.string.reader_listen)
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
            Icon(painterResource(Res.drawable.ic_study_play), contentDescription = name, Modifier.size(24.dp))
        }
    }
}

private val ListenSize = 48.dp
