package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuCheck
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberFramePreviews
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ornaments_blue
import com.haithamassoli.aywabayan.ui.resources.ornaments_classic
import com.haithamassoli.aywabayan.ui.resources.ornaments_green
import com.haithamassoli.aywabayan.ui.resources.ornaments_lapis
import com.haithamassoli.aywabayan.ui.resources.ornaments_pink
import com.haithamassoli.aywabayan.ui.resources.ornaments_purple
import com.haithamassoli.aywabayan.ui.resources.ornaments_red
import com.haithamassoli.aywabayan.ui.resources.settings_cream_background
import com.haithamassoli.aywabayan.ui.resources.settings_cream_background_summary
import com.haithamassoli.aywabayan.ui.resources.settings_ornaments
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * «السمة»: the colours of the mushaf's frames, and of the whole app in all but the green and the brown one. Each choice
 * is shown by the frame itself as the page draws it in the light or dark theme in use; the app around the rows shows
 * the rest as soon as it is chosen. The «العرض» sheet shows them in one line ([OrnamentStyleStrip]).
 *
 * Under a style that colours the page comes «خلفية كريمية للمظهر الفاتح», for a reader who wants its accent on the cream
 * page, menus and settings of the others. It stands below the styles, not with the white page, so that no style moves away from the
 * finger that tries them one after another.
 */
@Composable
internal fun OrnamentStyleRows(viewModel: SettingsViewModel = koinViewModel()) {
    val selected by viewModel.ornamentStyle.collectAsStateWithLifecycle()
    val cream by viewModel.creamBackground.collectAsStateWithLifecycle()
    val previews = rememberFramePreviews(AyWaBayanThemeTokens.colors.isDark)
    val styles = OrnamentStyle.entries
    val count = if (selected.coloursPage) styles.size + 1 else styles.size
    SettingsCategory(stringResource(Res.string.settings_ornaments))
    styles.forEachIndexed { index, style ->
        SegmentedListItem(
            selected = style == selected,
            onClick = { viewModel.setOrnamentStyle(style) },
            shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
            colors = settingsItemColors(),
            verticalAlignment = Alignment.CenterVertically,
            trailingContent = { MenuCheck(style == selected) },
        ) {
            FramePreview(style, previews[style])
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
                shapes = ListItemDefaults.segmentedShapes(index = styles.size, count = styles.size + 1),
            )
        }
    }
}

/**
 * [OrnamentStyleRows] in one line that scrolls, for the «العرض» sheet: seven rows were half of its height. It opens on
 * the style in use. The cream page of the styles that colour it is a choice made once, so it stays in the settings.
 */
@Composable
internal fun OrnamentStyleStrip(viewModel: SettingsViewModel = koinViewModel()) {
    val selected by viewModel.ornamentStyle.collectAsStateWithLifecycle()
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
    SettingsCategory(stringResource(Res.string.settings_ornaments))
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
                    onClick = { viewModel.setOrnamentStyle(style) },
                    modifier = Modifier.semantics { role = Role.RadioButton },
                    shape = MaterialTheme.shapes.medium,
                    color = if (chosen) colors.tintHighlight else Color.Transparent,
                    border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) colors.tint else colors.separator),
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
        }

// As wide for its height as the third of the frame that the picture is (framePreviews).
private val PreviewHeight = 40.dp
private val PreviewWidth = 120.dp
