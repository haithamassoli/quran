package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetColumns
import com.haithamassoli.aywabayan.ui.designsystem.components.largeText
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.components.sheetBodyPadding
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.isPhoneDark
import com.haithamassoli.aywabayan.ui.reminders.ReminderDigits
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.digits_indic
import com.haithamassoli.aywabayan.ui.resources.digits_western
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_palette
import com.haithamassoli.aywabayan.ui.resources.ic_wallpaper
import com.haithamassoli.aywabayan.ui.resources.settings_theme
import com.haithamassoli.aywabayan.ui.resources.text_size_value
import com.haithamassoli.aywabayan.ui.resources.theme_dark
import com.haithamassoli.aywabayan.ui.resources.theme_light
import com.haithamassoli.aywabayan.ui.resources.widgets_appearance_auto
import com.haithamassoli.aywabayan.ui.resources.widgets_applied_all
import com.haithamassoli.aywabayan.ui.resources.widgets_apply_all
import com.haithamassoli.aywabayan.ui.resources.widgets_color
import com.haithamassoli.aywabayan.ui.resources.widgets_color_app
import com.haithamassoli.aywabayan.ui.resources.widgets_color_app_short
import com.haithamassoli.aywabayan.ui.resources.widgets_color_wallpaper
import com.haithamassoli.aywabayan.ui.resources.widgets_color_wallpaper_short
import com.haithamassoli.aywabayan.ui.resources.widgets_digits
import com.haithamassoli.aywabayan.ui.resources.widgets_transparency
import com.haithamassoli.aywabayan.ui.study.SheetHeader
import com.haithamassoli.aywabayan.ui.study.StudySheet
import com.haithamassoli.aywabayan.ui.widgets.WidgetAppearance
import com.haithamassoli.aywabayan.ui.widgets.WidgetLook
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import com.haithamassoli.aywabayan.ui.widgets.hasColors
import com.haithamassoli.aywabayan.ui.widgets.hasDigits
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * How one widget looks: its picture over the few choices it has. There is nothing to confirm: a choice is seen in the
 * picture and on the home screen at once.
 *
 * @param adder `null` where the widget is on the home screen already.
 */
@Composable
internal fun WidgetSheet(
    widget: HomeWidget,
    days: PrayerDays,
    adder: WidgetAdder?,
    onDismiss: () -> Unit,
) {
    val saved by WidgetLooks.state.collectAsStateWithLifecycle()
    val look = saved.of(widget)
    StudySheet(onDismiss) {
        SheetHeader(
            title = {
                Text(
                    stringResource(widget.title),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
            },
            actions = {
                adder?.let {
                    // The launcher's dialog, or the steps, take the place of the sheet.
                    val leaving =
                        WidgetAdder(it.direct) { added ->
                            onDismiss()
                            it.add(added)
                        }
                    Box(Modifier.padding(end = 12.dp)) { AddButton(widget, leaving) }
                }
            },
        )
        SheetColumns(
            gap = 16.dp,
            first = { HomeScreen(widget, days) },
            columnPadding = sheetBodyPadding(),
        ) {
            Column(
                Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) { LookRows(widget, look, saved.app) }
            ApplyToAll(widget, look, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** The picture on a wallpaper: only there does a see-through panel show what it is. */
@Composable
private fun HomeScreen(
    widget: HomeWidget,
    days: PrayerDays,
) {
    Box(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(if (isPhoneDark()) NightWallpaper else DayWallpaper)
            .padding(horizontal = 12.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        HomeWidgetPicture(widget, days, if (widget.isSmall) Modifier.width(SmallWidth) else Modifier.fillMaxWidth())
    }
}

private enum class LookRow { COLOR, APPEARANCE, DIGITS, TRANSPARENCY }

@Composable
private fun LookRows(
    widget: HomeWidget,
    look: WidgetLook,
    appTheme: String,
) {
    val host = WidgetLooks.host
    val colors = widget.hasColors && host?.colors == true
    val rows =
        LookRow.entries.filter {
            when (it) {
                LookRow.COLOR, LookRow.APPEARANCE -> colors
                LookRow.DIGITS -> widget.hasDigits
                LookRow.TRANSPARENCY -> colors && host?.transparency == true
            }
        }
    rows.forEachIndexed { index, row ->
        val shapes = ListItemDefaults.segmentedShapes(index, rows.size)
        when (row) {
            LookRow.COLOR -> {
                ColorRow(look, appTheme, host?.wallpaper == true, shapes) { color ->
                    WidgetLooks.change(widget) { it.copy(color = color) }
                }
            }

            LookRow.APPEARANCE -> {
                ChoiceRow(
                    stringResource(Res.string.settings_theme),
                    WidgetAppearance.entries.map { stringResource(it.label) },
                    look.shade.ordinal,
                    shapes,
                ) { chosen -> WidgetLooks.change(widget) { it.copy(appearance = WidgetAppearance.entries[chosen].id) } }
            }

            LookRow.DIGITS -> {
                ChoiceRow(
                    stringResource(Res.string.widgets_digits),
                    listOf(stringResource(Res.string.digits_indic), stringResource(Res.string.digits_western)),
                    if (look.western ?: ReminderDigits.western) 1 else 0,
                    shapes,
                ) { chosen -> WidgetLooks.change(widget) { it.copy(western = chosen == 1) } }
            }

            LookRow.TRANSPARENCY -> {
                TransparencyRow(look.transparency, shapes) { percent ->
                    WidgetLooks.change(widget) { it.copy(transparency = percent) }
                }
            }
        }
    }
}

private val WidgetAppearance.label: StringResource
    get() =
        when (this) {
            WidgetAppearance.AUTO -> Res.string.widgets_appearance_auto
            WidgetAppearance.LIGHT -> Res.string.theme_light
            WidgetAppearance.DARK -> Res.string.theme_dark
        }

/** The name beside its choices, or over them where large text or half a sheet leaves it no room. */
@Composable
private fun ChoiceRow(
    title: String,
    labels: List<String>,
    selected: Int,
    shapes: ListItemShapes,
    onSelect: (Int) -> Unit,
) {
    BoxWithConstraints {
        if (largeText || maxWidth < SideBySide) {
            SettingsChoicesRow(title, labels, selected, onSelect, shapes)
        } else {
            SegmentedListItem(
                shapes = shapes,
                colors = settingsItemColors(),
                verticalAlignment = Alignment.CenterVertically,
                trailingContent = { ConnectedChoices(labels, selected, onSelect, Modifier.width(ChoicesWidth)) },
            ) { Text(title) }
        }
    }
}

/**
 * The theme of the app, the wallpaper where the phone lends its colours, and the nine themes, in one line that scrolls.
 * Each shows the two colours that tell it from the others, as light or dark as the widget is.
 */
@Composable
private fun ColorRow(
    look: WidgetLook,
    appTheme: String,
    wallpaper: Boolean,
    shapes: ListItemShapes,
    choose: (String) -> Unit,
) {
    val dark = look.shade.isDark(isPhoneDark())
    val chosen = remember { BringIntoViewRequester() }
    LaunchedEffect(look.color) {
        // The swatch has no place on the screen before the first frame is laid out.
        withFrameNanos {}
        chosen.bringIntoView()
    }
    Surface(shape = shapes.shape, color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground) {
        Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
            Text(
                stringResource(Res.string.widgets_color),
                Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp)
                    .selectableGroup(),
            ) {
                swatches(OrnamentStyle.fromId(appTheme), wallpaper).forEach { swatch ->
                    val selected = swatch.id == look.color
                    Swatch(
                        swatch,
                        swatch.palette(dark),
                        selected,
                        onClick = { choose(swatch.id) },
                        if (selected) Modifier.bringIntoViewRequester(chosen) else Modifier,
                    )
                }
            }
        }
    }
}

private class SwatchKind(
    val id: String,
    val name: StringResource,
    val shortName: StringResource,
    /** For what is a rule and not a colour; a theme shows its accent instead. */
    val icon: DrawableResource? = null,
    val palette: (dark: Boolean) -> WidgetPalette,
)

private fun swatches(
    appTheme: OrnamentStyle,
    wallpaper: Boolean,
): List<SwatchKind> =
    buildList {
        add(
            SwatchKind(
                WidgetLook.APP,
                Res.string.widgets_color_app,
                Res.string.widgets_color_app_short,
                Res.drawable.ic_palette,
            ) { widgetColors(appTheme).on(it) },
        )
        if (wallpaper) {
            add(
                SwatchKind(
                    WidgetLook.WALLPAPER,
                    Res.string.widgets_color_wallpaper,
                    Res.string.widgets_color_wallpaper_short,
                    Res.drawable.ic_wallpaper,
                ) { wallpaperPalette(it) ?: widgetColors(appTheme).on(it) },
            )
        }
        OrnamentStyle.entries.forEach { style ->
            add(SwatchKind(style.id, style.title, style.shortTitle) { widgetColors(style).on(it) })
        }
    }

/** A circle that grows into the widgets' cookie, with a check, when it is chosen: colour alone does not reach everyone. */
@Composable
private fun Swatch(
    kind: SwatchKind,
    palette: WidgetPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(kind.name)
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val target = if (selected) 1f else 0f
    val moving by animateFloatAsState(target, spec)
    val grown = if (rememberReducedMotion()) target else moving
    Column(
        modifier
            .width(if (largeText) WideSwatch else SwatchWidth)
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp)
            .clearAndSetSemantics { contentDescription = name },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(SwatchSide), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(SwatchSide - 4.dp + 4.dp * grown)
                    .background(if (selected) palette.accent else palette.primary, cookie(LOBE * grown)),
            )
            val icon = if (selected) Res.drawable.ic_check else kind.icon
            if (icon == null) {
                Box(Modifier.size(16.dp).background(palette.accent, cookie(0f)))
            } else {
                Icon(
                    painterResource(icon),
                    null,
                    Modifier.size(24.dp),
                    tint = if (selected) palette.onAccent else palette.accent,
                )
            }
        }
        val type = MaterialTheme.typography
        Text(
            stringResource(kind.shortName),
            style = if (selected) type.labelMediumEmphasized else type.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun TransparencyRow(
    percent: Int,
    shapes: ListItemShapes,
    onChange: (Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val title = stringResource(Res.string.widgets_transparency)
    val value = stringResource(Res.string.text_size_value, percent.toArabicIndicDigits())
    // Not the row's own places for them: a slider under the title stops where the value beside the title begins.
    SegmentedListItem(shapes = shapes, colors = settingsItemColors()) {
        Column {
            Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, Modifier.weight(1f))
                Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Slider(
                value = percent.toFloat(),
                onValueChange = {
                    // The slider reports every move of the finger, the widget is drawn once a step.
                    val step = (it / TRANSPARENCY_STEP).roundToInt() * TRANSPARENCY_STEP
                    if (step != percent) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onChange(step)
                    }
                },
                modifier =
                    Modifier.semantics {
                        contentDescription = title
                        stateDescription = value
                    },
                valueRange = 0f..WidgetLook.MOST_TRANSPARENT.toFloat(),
                steps = WidgetLook.MOST_TRANSPARENT / TRANSPARENCY_STEP - 1,
            )
        }
    }
}

/** Says that it is done in its own place, until the next change. */
@Composable
private fun ApplyToAll(
    widget: HomeWidget,
    look: WidgetLook,
    modifier: Modifier = Modifier,
) {
    var applied by remember { mutableStateOf<WidgetLook?>(null) }
    // The digits may be written out for the first time by applying them.
    val done = applied == look
    TextButton(
        onClick = {
            WidgetLooks.applyToAll(widget)
            applied = WidgetLooks.of(widget)
        },
        shapes = ButtonDefaults.shapes(),
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
    ) {
        if (done) Icon(painterResource(Res.drawable.ic_check), null, Modifier.padding(end = 8.dp).size(18.dp))
        Text(
            stringResource(if (done) Res.string.widgets_applied_all else Res.string.widgets_apply_all),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

private val DayWallpaper = Brush.linearGradient(listOf(Color(0xFFC4D3F2), Color(0xFFDFE3F0), Color(0xFFEFCFDC)))
private val NightWallpaper = Brush.linearGradient(listOf(Color(0xFF40507A), Color(0xFF23293D), Color(0xFF6B4A63)))

private const val TRANSPARENCY_STEP = 10

/** Two cells of a home screen beside the sheet's edges. */
private val SmallWidth = 180.dp
private val SwatchWidth = 72.dp

/** «البنفسجية» in one line of large text. */
private val WideSwatch = 112.dp
private val SwatchSide = 48.dp

/** Room for three short words beside the name of the row on a narrow phone. */
private val ChoicesWidth = 216.dp
private val SideBySide = 320.dp
