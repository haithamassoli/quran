package com.haithamassoli.aywabayan.ui.annotations

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.edged
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.highlight
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.annotation_benefit
import com.haithamassoli.aywabayan.ui.resources.annotation_close
import com.haithamassoli.aywabayan.ui.resources.annotation_note
import com.haithamassoli.aywabayan.ui.resources.annotation_note_action
import com.haithamassoli.aywabayan.ui.resources.annotation_question
import com.haithamassoli.aywabayan.ui.resources.annotation_quote
import com.haithamassoli.aywabayan.ui.resources.annotation_quote_action
import com.haithamassoli.aywabayan.ui.resources.annotation_reflection
import com.haithamassoli.aywabayan.ui.resources.annotation_review
import com.haithamassoli.aywabayan.ui.resources.annotation_swatch
import com.haithamassoli.aywabayan.ui.resources.annotation_swatch_current
import com.haithamassoli.aywabayan.ui.resources.annotation_toolbar
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_note
import com.haithamassoli.aywabayan.ui.resources.ic_note_outline
import com.haithamassoli.aywabayan.ui.resources.ic_quote
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.saved_edit_note
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The name of a highlight colour, on its swatch and in the collection's filter. */
internal val AnnotationColor.label: StringResource
    get() =
        when (this) {
            AnnotationColor.Benefit -> Res.string.annotation_benefit
            AnnotationColor.Reflection -> Res.string.annotation_reflection
            AnnotationColor.Question -> Res.string.annotation_question
            AnnotationColor.Review -> Res.string.annotation_review
        }

/**
 * The floating toolbar of the selected passage, in Material 3 Expressive's [HorizontalFloatingToolbar]: from the
 * right, the four colours, then «ملاحظة», «اقتباس» and «إغلاق». The current colour is a filled rounded square with a
 * check, which takes the colour away when tapped again. It slides up while a passage is selected and leaves when none
 * is. As on the memorization toolbar, a narrow window or a large text size turns the names into tooltips. So does a
 * phone on its side, where the toolbar is also no wider than its buttons need: the names would make it a quarter of
 * the height, over the text it acts on. The screens that hold it stop their text above it there
 * ([annotationToolbarRoom]).
 */
@Composable
internal fun AnnotationToolbar(
    annotator: TafsirAnnotator,
    modifier: Modifier = Modifier,
) {
    val selection = annotator.selection
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val rise = with(density) { 24.dp.roundToPx() }
    AnimatedVisibility(
        visible = selection != null,
        modifier = modifier,
        enter =
            slideInVertically(motion.defaultSpatialSpec<IntOffset>()) { rise } +
                fadeIn(motion.defaultEffectsSpec()) +
                scaleIn(motion.defaultSpatialSpec(), initialScale = INITIAL_SCALE),
        exit = slideOutVertically(motion.fastSpatialSpec<IntOffset>()) { rise } + fadeOut(motion.fastEffectsSpec()),
    ) {
        val colors = AyWaBayanThemeTokens.colors
        val current = selection?.color
        val title = stringResource(Res.string.annotation_toolbar)
        val sideways = LocalWindowShape.current.sideways
        BoxWithConstraints(
            Modifier.fillMaxWidth().semantics { paneTitle = title },
            contentAlignment = Alignment.Center,
        ) {
            val compact =
                sideways || maxWidth < CompactWidth || maxWidth / ITEMS < LabelledItemWidth ||
                    density.fontScale > COMPACT_FONT_SCALE
            HorizontalFloatingToolbar(
                expanded = true,
                modifier =
                    Modifier
                        .then(if (sideways) Modifier.widthIn(max = SidewaysWidth) else Modifier)
                        .fillMaxWidth()
                        .edged(FloatingToolbarDefaults.ContainerShape)
                        .semantics { isTraversalGroup = true },
                colors =
                    FloatingToolbarDefaults.standardFloatingToolbarColors(
                        toolbarContainerColor = colors.quranBars,
                        toolbarContentColor = colors.text,
                    ),
                contentPadding = PaddingValues(horizontal = 4.dp),
                expandedShadowElevation = 6.dp,
            ) {
                AnnotationColor.entries.forEach { color ->
                    Swatch(color, active = color == current, compact = compact) { annotator.choose(color) }
                }
                SelectionActions(annotator, compact)
            }
        }
    }
}

/**
 * A colour: at rest a circle of its highlight with a ring of its marker; while [active], a squarer tile of the marker
 * with a white check, the same "filled and squarer" active state as the memorization toolbar's.
 */
@Composable
private fun RowScope.Swatch(
    color: AnnotationColor,
    active: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val swatch = AyWaBayanThemeTokens.colors.highlight(color)
    val name = stringResource(color.label)
    val description =
        stringResource(if (active) Res.string.annotation_swatch_current else Res.string.annotation_swatch, name)
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val size by animateDpAsState(if (active) 28.dp else 24.dp, spec)
    val corner by animateDpAsState(if (active) 9.dp else 14.dp, spec)
    Item(name, description, compact, onClick) {
        val shape = RoundedCornerShape(corner)
        Box(
            Modifier
                .size(size)
                .background(if (active) swatch.icon else swatch.selection, shape)
                .then(if (active) Modifier else Modifier.border(2.dp, swatch.icon, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            if (active) Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(18.dp), tint = Color.White)
        }
    }
}

@Composable
private fun RowScope.Action(
    icon: DrawableResource,
    label: StringResource,
    description: StringResource,
    compact: Boolean,
    onClick: () -> Unit,
) {
    Item(stringResource(label), stringResource(description), compact, onClick) {
        Icon(painterResource(icon), null, Modifier.size(22.dp))
    }
}

/** An item sharing the toolbar's width: its [icon] over its [name], or the icon alone with the name as a tooltip. */
@Composable
private fun RowScope.Item(
    name: String,
    description: String,
    compact: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        LabelledOnLongPress(description) {
            Surface(
                onClick = onClick,
                shape = CircleShape,
                color = Color.Transparent,
                contentColor = AyWaBayanThemeTokens.colors.text,
                modifier =
                    Modifier
                        .height(if (compact) 48.dp else ItemHeight)
                        .widthIn(min = 48.dp)
                        .semantics { contentDescription = description },
            ) {
                Column(
                    Modifier.padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { icon() }
                    if (!compact) {
                        Text(
                            name,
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

/** After the colours: a separator, then «ملاحظة», «اقتباس» and «إغلاق». */
@Composable
private fun RowScope.SelectionActions(
    annotator: TafsirAnnotator,
    compact: Boolean,
) {
    Box(
        Modifier
            .padding(horizontal = 2.dp)
            .width(1.dp)
            .height(32.dp)
            .background(AyWaBayanThemeTokens.colors.separator),
    )
    val noted = annotator.selection?.note != null
    Action(
        // Filled, and named after the change it opens, once the passage has a note: as for an ayah and a tafsir.
        icon = if (noted) Res.drawable.ic_note else Res.drawable.ic_note_outline,
        label = Res.string.annotation_note,
        description = if (noted) Res.string.saved_edit_note else Res.string.annotation_note_action,
        compact = compact,
    ) {
        annotator.openNote()
    }
    Action(Res.drawable.ic_quote, Res.string.annotation_quote, Res.string.annotation_quote_action, compact) {
        annotator.sheet = annotator.selection?.let(AnnotationSheet::Quote)
    }
    Action(Res.drawable.ic_study_close, Res.string.annotation_close, Res.string.annotation_close, compact) {
        annotator.dismiss()
    }
}

private val ItemHeight = 56.dp
private val CompactWidth = 280.dp

/** Seven 48 dp buttons, the separator and the toolbar's padding, with a little air: a phone on its side. */
private val SidewaysWidth = 400.dp

/**
 * The height the toolbar covers at the foot of a phone on its side, from [bottom], its own distance from the window's
 * bottom edge, to a little above it: the list of the text stops there while a passage is selected, so the passage
 * scrolls above the toolbar instead of under it. Zero elsewhere, where the toolbar floats over the text as before,
 * and while nothing is selected.
 */
@Composable
internal fun annotationToolbarRoom(
    annotator: TafsirAnnotator,
    bottom: Dp,
): Dp =
    if (LocalWindowShape.current.sideways && annotator.selection != null) {
        bottom + FloatingToolbarDefaults.ContainerSize + 8.dp
    } else {
        0.dp
    }

/** Under this width an item's name no longer fits beside its neighbours'. */
private val LabelledItemWidth = 46.dp
private const val ITEMS = 7
private const val COMPACT_FONT_SCALE = 1.3f
private const val INITIAL_SCALE = 0.92f
