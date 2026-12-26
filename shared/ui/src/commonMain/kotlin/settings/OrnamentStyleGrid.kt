package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberFramePreviews
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ornaments_blue
import com.haithamassoli.aywabayan.ui.resources.ornaments_blue_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_classic
import com.haithamassoli.aywabayan.ui.resources.ornaments_classic_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_green
import com.haithamassoli.aywabayan.ui.resources.ornaments_green_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_lapis
import com.haithamassoli.aywabayan.ui.resources.ornaments_lapis_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_onyx
import com.haithamassoli.aywabayan.ui.resources.ornaments_onyx_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_pink
import com.haithamassoli.aywabayan.ui.resources.ornaments_pink_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_purple
import com.haithamassoli.aywabayan.ui.resources.ornaments_purple_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_red
import com.haithamassoli.aywabayan.ui.resources.ornaments_red_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_turquoise
import com.haithamassoli.aywabayan.ui.resources.ornaments_turquoise_short
import com.haithamassoli.aywabayan.ui.resources.settings_cream_background
import com.haithamassoli.aywabayan.ui.resources.settings_cream_background_summary
import com.haithamassoli.aywabayan.ui.resources.settings_ornaments
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * «السمة»: the colours of the mushaf's frames, and of the whole app in all but the green and the brown one. Each choice
 * is shown by the frame itself as the page draws it in the light or dark theme in use, with its name under it; the app
 * around them shows the rest as soon as it is chosen. They stand side by side, as on the web, so that all of them are
 * seen and compared at once. The «العرض» sheet shows them in one line ([OrnamentStyleStrip]).
 *
 * Under a style that colours the page comes «خلفية كريمية للمظهر الفاتح», for a reader who wants its accent on the cream
 * page, menus and settings of the others. It stands below the styles, not with the white page, so that no style moves away from the
 * finger that tries them one after another.
 */
@Composable
internal fun OrnamentStyleGrid(viewModel: SettingsViewModel = koinViewModel()) {
    val selected by viewModel.ornamentStyle.collectAsStateWithLifecycle()
    val cream by viewModel.creamBackground.collectAsStateWithLifecycle()
    val previews = rememberFramePreviews(AyWaBayanThemeTokens.colors.isDark)
    SettingsCategory(stringResource(Res.string.settings_ornaments))
    Surface(
        shape = ListItemDefaults.segmentedShapes(index = 0, count = if (selected.coloursPage) 2 else 1).shape,
        color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(12.dp)) {
            // Fewer beside each other for a reader who enlarged the text, so that each name keeps its line.
            val columns = (maxWidth / (TileWidth * LocalDensity.current.fontScale)).toInt().coerceIn(2, MOST_COLUMNS)
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OrnamentStyle.entries.chunked(columns).forEach { line ->
                    // A name on two lines makes its neighbours as high.
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        line.forEach { style ->
                            StyleTile(
                                style,
                                previews[style],
                                chosen = style == selected,
                                onClick = { viewModel.setOrnamentStyle(style) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                        // The last line keeps the columns of the ones above it.
                        repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    Unfolding(selected.coloursPage) {
        Setting(SettingId.CREAM_BACKGROUND) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_cream_background),
                summary = stringResource(Res.string.settings_cream_background_summary),
                checked = cream,
                onCheckedChange = viewModel::setCreamBackground,
                // The same while it folds away, when the styles have closed their group without it.
                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
            )
        }
    }
}

/** A frame over the short name of its style. The chosen one has a check too, as colour alone does not reach everyone. */
@Composable
private fun StyleTile(
    style: OrnamentStyle,
    frame: ImageBitmap?,
    chosen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val name = stringResource(style.title)
    Box(modifier) {
        Surface(
            selected = chosen,
            onClick = onClick,
            modifier = Modifier.fillMaxSize().semantics { role = Role.RadioButton },
            shape = MaterialTheme.shapes.medium,
            color = if (chosen) colors.tintHighlight else Color.Transparent,
            border = styleBorder(chosen),
        ) {
            Column(
                Modifier.padding(8.dp).clearAndSetSemantics { contentDescription = name },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(PreviewWidth / PreviewHeight)) {
                    if (frame != null) {
                        Image(frame, null, Modifier.matchParentSize(), filterQuality = FilterQuality.Medium)
                    }
                }
                Text(
                    stringResource(style.shortTitle),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (chosen) {
            Icon(
                painterResource(Res.drawable.ic_check),
                contentDescription = null,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-6).dp)
                        .size(20.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(3.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
private fun styleBorder(chosen: Boolean): BorderStroke {
    val colors = AyWaBayanThemeTokens.colors
    return BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) colors.tint else colors.separator)
}

/**
 * [OrnamentStyleGrid] in one line that scrolls, for the «العرض» sheet, which leaves the page behind it in view. The cream
 * page of the styles that colour it is a choice made once, so it stays in the settings.
 */
@Composable
internal fun OrnamentStyleStrip(viewModel: SettingsViewModel = koinViewModel()) {
    val selected by viewModel.ornamentStyle.collectAsStateWithLifecycle()
    SettingsCategory(stringResource(Res.string.settings_ornaments))
    OrnamentStyleRow(selected, viewModel::setOrnamentStyle)
}

/** The styles in one line that scrolls, without a title: the tour's setup has its own. It opens on the style in use. */
@Composable
internal fun OrnamentStyleRow(
    selected: OrnamentStyle,
    onSelect: (OrnamentStyle) -> Unit,
) {
    val previews = rememberFramePreviews(AyWaBayanThemeTokens.colors.isDark)
    val colors = AyWaBayanThemeTokens.colors
    val strip = rememberLazyListState()
    // Not as the strip's first position: the stored style is read after the sheet has been drawn once. A style tapped
    // where the edge cuts it comes into view the same way.
    LaunchedEffect(selected) {
        val seen = strip.layoutInfo.visibleItemsInfo.firstOrNull { it.index == selected.ordinal }
        val whole = seen != null && seen.offset >= 0 && seen.offset + seen.size <= strip.layoutInfo.viewportEndOffset
        if (!whole) strip.animateScrollToItem(selected.ordinal)
    }
    Surface(shape = MaterialTheme.shapes.large, color = colors.secondaryGroupedBackground) {
        LazyRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            state = strip,
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(OrnamentStyle.entries, key = { it.name }) { style ->
                val chosen = style == selected
                Surface(
                    selected = chosen,
                    onClick = { onSelect(style) },
                    modifier = Modifier.semantics { role = Role.RadioButton },
                    shape = MaterialTheme.shapes.medium,
                    color = if (chosen) colors.tintHighlight else Color.Transparent,
                    border = styleBorder(chosen),
                ) {
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) { FramePreview(style, previews[style]) }
                }
            }
        }
    }
}

/** The right end of the surah's frame, up to where its title begins; the style's name until there is a picture. */
@Composable
private fun FramePreview(
    style: OrnamentStyle,
    frame: ImageBitmap?,
) {
    val name = stringResource(style.title)
    Box(Modifier.size(PreviewWidth, PreviewHeight), contentAlignment = Alignment.CenterStart) {
        if (frame == null) {
            Text(name)
        } else {
            Image(frame, name, Modifier.matchParentSize(), filterQuality = FilterQuality.Medium)
        }
    }
}

/** What the theme is called where its frame cannot be seen: to screen readers and to the search of the settings. */
internal val OrnamentStyle.title: StringResource
    get() =
        when (this) {
            OrnamentStyle.GREEN -> Res.string.ornaments_green
            OrnamentStyle.CLASSIC -> Res.string.ornaments_classic
            OrnamentStyle.BLUE -> Res.string.ornaments_blue
            OrnamentStyle.LAPIS -> Res.string.ornaments_lapis
            OrnamentStyle.PURPLE -> Res.string.ornaments_purple
            OrnamentStyle.PINK -> Res.string.ornaments_pink
            OrnamentStyle.RED -> Res.string.ornaments_red
            OrnamentStyle.ONYX -> Res.string.ornaments_onyx
            OrnamentStyle.TURQUOISE -> Res.string.ornaments_turquoise
        }

/** The name without «السمة», for under the picture. */
internal val OrnamentStyle.shortTitle: StringResource
    get() =
        when (this) {
            OrnamentStyle.GREEN -> Res.string.ornaments_green_short
            OrnamentStyle.CLASSIC -> Res.string.ornaments_classic_short
            OrnamentStyle.BLUE -> Res.string.ornaments_blue_short
            OrnamentStyle.LAPIS -> Res.string.ornaments_lapis_short
            OrnamentStyle.PURPLE -> Res.string.ornaments_purple_short
            OrnamentStyle.PINK -> Res.string.ornaments_pink_short
            OrnamentStyle.RED -> Res.string.ornaments_red_short
            OrnamentStyle.ONYX -> Res.string.ornaments_onyx_short
            OrnamentStyle.TURQUOISE -> Res.string.ornaments_turquoise_short
        }

// The least a tile takes at the usual text size: three beside each other from a width of 360 dp, four on a tablet.
private val TileWidth = 96.dp
private const val MOST_COLUMNS = 4

// As wide for its height as the third of the frame that the picture is (framePreviews).
private val PreviewHeight = 40.dp
private val PreviewWidth = 120.dp
