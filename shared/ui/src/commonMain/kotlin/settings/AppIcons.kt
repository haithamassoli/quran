package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.designsystem.components.ChoiceTiles
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.app_icon_brown
import com.haithamassoli.aywabayan.ui.resources.app_icon_letters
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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The icons a reader can give the app: one drawing on the colour of each theme, near the ground of its frames but dark
 * enough for the gold of the dots. Chosen apart from the theme and never with it: iOS announces every change of icon,
 * and a launcher may move the icon.
 *
 * [ground] is repeated where the systems take the icons from: `ic_launcher_*` in the Android app's `colors.xml` and the
 * `AppIcon-*` sets of the iOS app's asset catalog. The debug, beta and perf builds have another colour in the place of
 * [GREEN].
 */
@Suppress("MagicNumber") // Each row names an icon and its one colour; constants would only repeat the names.
enum class AppIcon(
    /** Names the Android manifest's alias and the iOS icon set. A phone keeps it as the icon in use; never rename. */
    val id: String,
    internal val ground: Color,
    internal val title: StringResource,
) {
    /** The app's own, and the stores'. */
    GREEN("green", Color(0xFF1B6B4F), Res.string.ornaments_green_short),
    BROWN("brown", Color(0xFF6A4A2F), Res.string.app_icon_brown),
    BLUE("blue", Color(0xFF1F6A8C), Res.string.ornaments_blue_short),
    LAPIS("lapis", Color(0xFF1D3F7C), Res.string.ornaments_lapis_short),
    PURPLE("purple", Color(0xFF5E4285), Res.string.ornaments_purple_short),
    PINK("pink", Color(0xFF9A3F5D), Res.string.ornaments_pink_short),
    RED("red", Color(0xFF7F2529), Res.string.ornaments_red_short),
    ONYX("onyx", Color(0xFF24211D), Res.string.ornaments_onyx_short),
    TURQUOISE("turquoise", Color(0xFF0B7471), Res.string.ornaments_turquoise_short),
}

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
        painterResource(Res.drawable.app_icon_letters),
        contentDescription = null,
        modifier = modifier.background(icon.ground, RoundedCornerShape(percent = 22)),
    )
}
