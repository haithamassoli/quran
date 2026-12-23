package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.data.pack.Ornament
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuCheck
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.OrnamentTheme
import com.haithamassoli.aywabayan.ui.pack.rememberOrnament
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ornaments_blue
import com.haithamassoli.aywabayan.ui.resources.ornaments_classic
import com.haithamassoli.aywabayan.ui.resources.ornaments_green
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
 * «السمة»: the colours of the mushaf's frames, and of the whole app in the blue, purple, pink and red ones. Each choice
 * is shown by the frame itself as the page draws it in the light or dark theme in use; the app around the rows shows
 * the rest as soon as it is chosen. Settings and the «العرض» sheet show the same rows.
 *
 * Under a style that colours the app comes «خلفية كريمية للمظهر الفاتح», for a reader who wants its colour everywhere
 * but behind the ayahs. It stands below the styles, not with the white page, so that no style moves away from the
 * finger that tries them one after another.
 */
@Composable
internal fun OrnamentStyleRows(viewModel: SettingsViewModel = koinViewModel()) {
    val selected by viewModel.ornamentStyle.collectAsStateWithLifecycle()
    val cream by viewModel.creamBackground.collectAsStateWithLifecycle()
    val styles = OrnamentStyle.entries
    val count = if (selected.coloursApp) styles.size + 1 else styles.size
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
            FramePreview(style)
        }
    }
    Unfolding(selected.coloursApp) {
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

/** The right end of the surah's frame, up to where its title begins; the style's name until there is a picture. */
@Composable
private fun FramePreview(style: OrnamentStyle) {
    val name = stringResource(style.title)
    val night = AyWaBayanThemeTokens.colors.isDark
    val frame = rememberOrnament(Ornament.CHAPTER_HEADER, OrnamentTheme(night, style))
    Box(Modifier.size(PreviewWidth, PreviewHeight), contentAlignment = Alignment.CenterStart) {
        if (frame == null) {
            Text(name)
        } else {
            Canvas(Modifier.size(PreviewWidth, PreviewHeight).semantics { contentDescription = name }) {
                val shown = (frame.height * size.width / size.height).toInt()
                drawImage(
                    frame,
                    srcOffset = IntOffset(frame.width - shown, 0),
                    srcSize = IntSize(shown, frame.height),
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                    filterQuality = FilterQuality.Medium,
                )
            }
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
            OrnamentStyle.PURPLE -> Res.string.ornaments_purple
            OrnamentStyle.PINK -> Res.string.ornaments_pink
            OrnamentStyle.RED -> Res.string.ornaments_red
        }

// A third of the frame, which is 3420×384: the flower, the vines and the point where the title's field opens.
private val PreviewHeight = 40.dp
private val PreviewWidth = 120.dp
