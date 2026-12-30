package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.designsystem.components.ChoiceTiles
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.app_icon_brown
import com.haithamassoli.aywabayan.ui.resources.app_icon_glass
import com.haithamassoli.aywabayan.ui.resources.app_icon_glass_gold
import com.haithamassoli.aywabayan.ui.resources.app_icon_glass_green
import com.haithamassoli.aywabayan.ui.resources.app_icon_glass_light
import com.haithamassoli.aywabayan.ui.resources.app_icon_letters
import com.haithamassoli.aywabayan.ui.resources.app_icon_letters_white
import com.haithamassoli.aywabayan.ui.resources.app_icon_named
import com.haithamassoli.aywabayan.ui.resources.app_icon_themed
import com.haithamassoli.aywabayan.ui.resources.app_icon_when_leaving
import com.haithamassoli.aywabayan.ui.resources.ornaments_blue_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_green_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_lapis_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_onyx_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_pink_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_purple_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_red_short
import com.haithamassoli.aywabayan.ui.resources.ornaments_turquoise_short
import com.haithamassoli.aywabayan.ui.resources.settings_app_icon
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The icons a reader can give the app: one drawing on the colour of each theme, near the ground of its frames but dark
 * enough for the gold of the dots, then on glass, for home screens whose icons are of glass. Chosen apart from the theme
 * and never with it: iOS announces every change of icon, and a launcher may move the icon.
 *
 * [ground] is repeated where the systems take the icons from: `ic_launcher_*` in the Android app's `colors.xml`, or in
 * its drawables for the glass, and the `AppIcon-*` sets of the iOS app's asset catalog. The debug, beta and perf builds
 * have another colour in the place of [GREEN].
 */
@Suppress("MagicNumber") // Each row names an icon and its colours; constants would only repeat the names.
enum class AppIcon(
    /** Names the Android manifest's alias and the iOS icon set. A phone keeps it as the icon in use; never rename. */
    val id: String,
    internal val ground: AppIconGround,
    internal val title: StringResource,
    internal val letters: DrawableResource = Res.drawable.app_icon_letters,
) {
    /** The app's own, and the stores'. */
    GREEN("green", AppIconGround(Color(0xFF1B6B4F)), Res.string.ornaments_green_short),
    BROWN("brown", AppIconGround(Color(0xFF6A4A2F)), Res.string.app_icon_brown),
    BLUE("blue", AppIconGround(Color(0xFF1F6A8C)), Res.string.ornaments_blue_short),
    LAPIS("lapis", AppIconGround(Color(0xFF1D3F7C)), Res.string.ornaments_lapis_short),
    PURPLE("purple", AppIconGround(Color(0xFF5E4285)), Res.string.ornaments_purple_short),
    PINK("pink", AppIconGround(Color(0xFF9A3F5D)), Res.string.ornaments_pink_short),
    RED("red", AppIconGround(Color(0xFF7F2529)), Res.string.ornaments_red_short),
    ONYX("onyx", AppIconGround(Color(0xFF24211D)), Res.string.ornaments_onyx_short),
    TURQUOISE("turquoise", AppIconGround(Color(0xFF0B7471)), Res.string.ornaments_turquoise_short),
    GLASS(
        "glass",
        AppIconGround(Color(0xFF63797E), Color(0xFF3B5559)),
        Res.string.app_icon_glass,
        Res.drawable.app_icon_letters_white,
    ),
    GLASS_LIGHT(
        "glass_light",
        AppIconGround(Color(0xFF546C71), Color(0xFF304A4E), light = Color(0x42D5EFEC)),
        Res.string.app_icon_glass_light,
        Res.drawable.app_icon_letters_white,
    ),
    GLASS_GOLD(
        "glass_gold",
        AppIconGround(Color(0xFF24474C), Color(0xFF0C2428), light = Color(0x3DD5EFEC)),
        Res.string.app_icon_glass_gold,
    ),
    GLASS_GREEN(
        "glass_green",
        AppIconGround(Color(0xFF3F7F69), Color(0xFF174A39), light = Color(0x38D3F2E3)),
        Res.string.app_icon_glass_green,
        Res.drawable.app_icon_letters_white,
    ),
}

/** One colour, or glass: from [top] to [bottom], with two slanted sheets of [light] across it if it has any. */
internal class AppIconGround(
    val top: Color,
    val bottom: Color = top,
    val light: Color? = null,
)

/**
 * Changes the app's icon. The system keeps the choice, so the app stores none: it belongs to the device, and neither the
 * backup nor the account carries it to another. Called on main.
 */
interface AppIcons {
    /** The icon in use, or the one chosen that the system is about to show. */
    val current: StateFlow<AppIcon>

    fun choose(icon: AppIcon)
}

/** `null` where the system does not let an app change its icon. */
internal expect fun appIcons(): AppIcons?

/** «أيقونة التطبيق», as the tiles of «السمة» above it. */
@Composable
internal fun AppIconGrid(icons: AppIcons) {
    val current by icons.current.collectAsStateWithLifecycle()
    SettingsCategory(stringResource(Res.string.settings_app_icon))
    Surface(
        shape = ListItemDefaults.segmentedShapes(index = 0, count = 1).shape,
        color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
    ) {
        ChoiceTiles(
            AppIcon.entries,
            selected = current,
            onSelect = icons::choose,
            title = { stringResource(Res.string.app_icon_named, stringResource(it.title)) },
            shortTitle = { stringResource(it.title) },
        ) { AppIconPicture(it, Modifier.size(56.dp)) }
    }
    if (Reminders.isIos) {
        SettingsNote(Res.string.app_icon_themed)
    } else {
        SettingsNote(Res.string.app_icon_when_leaving, Res.string.app_icon_themed)
    }
}

/** [icon] as a home screen shows it. Decorative: its name stands beside it. */
@Composable
internal fun AppIconPicture(
    icon: AppIcon,
    modifier: Modifier = Modifier,
) {
    Image(
        painterResource(icon.letters),
        contentDescription = null,
        modifier =
            modifier.clip(RoundedCornerShape(percent = 22)).drawBehind {
                drawRect(Brush.verticalGradient(listOf(icon.ground.top, icon.ground.bottom)))
                icon.ground.light?.let { light -> LightSheets.forEach { drawSheet(it, light) } }
            },
    )
}

/** A sheet of light from the bottom of the icon to its top, in hundredths of the icon's side. */
private class LightSheet(
    val start: Float,
    val width: Float,
)

/** As in the `ic_launcher_glass_*_ground` drawables of the Android app. */
private val LightSheets = listOf(LightSheet(start = -46f, width = 50f), LightSheet(start = 24f, width = 48f))

/** How far a sheet leans to the right on its way up, in the same hundredths. */
private const val SHEET_LEAN = 62f

/** Rises across the width of the sheet and ends in an edge, as light on a bevel does. */
private fun DrawScope.drawSheet(
    sheet: LightSheet,
    light: Color,
) {
    val unit = size.width / 100
    val from = Offset(sheet.start * unit, size.height)
    val lean = Offset(SHEET_LEAN * unit, -size.height)
    val width = sheet.width * unit
    // Square to the edges, so that each line along the sheet is equally bright.
    val across = Offset(-lean.y, lean.x) / lean.getDistance()
    val path =
        Path().apply {
            moveTo(from.x, from.y)
            relativeLineTo(lean.x, lean.y)
            relativeLineTo(width, 0f)
            relativeLineTo(-lean.x, -lean.y)
            close()
        }
    drawPath(
        path,
        Brush.linearGradient(listOf(light.copy(alpha = 0f), light), from, from + across * (across.x * width)),
    )
}
