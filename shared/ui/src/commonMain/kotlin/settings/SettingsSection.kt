package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape

/**
 * The sections of Settings, in the order of the single list a phone shows. On a window with a [WindowShape.spine]
 * they become the list of the right pane; the left pane shows the rows of the one chosen.
 *
 * A section that [opensScreen] keeps doing so on every window (the reminders and the tour are whole screens of
 * their own); choosing it never changes what the left pane shows, so the left pane is never empty.
 */
internal enum class SettingsSection(
    val opensScreen: Boolean = false,
) {
    REMINDERS(opensScreen = true),
    INTERFACE,
    TEXT,
    MEMORIZATION,
    TOUR(opensScreen = true),
    ABOUT,
    ;

    companion object {
        /** What the left pane shows before the reader chooses: the first section with rows of its own. */
        val DEFAULT = INTERFACE

        /** The categories of the single list, which the list pane keeps apart as groups of rows. */
        val GROUPS: List<List<SettingsSection>> =
            listOf(listOf(REMINDERS), listOf(INTERFACE, TEXT, MEMORIZATION), listOf(TOUR, ABOUT))

        /**
         * The section saved by name (it survives rotation and folding that way), or [DEFAULT] for a name that is
         * no longer a section or one that opens a screen.
         */
        fun restore(name: String?): SettingsSection =
            entries.firstOrNull { it.name == name && !it.opensScreen } ?: DEFAULT
    }
}

/**
 * The two panes of Settings, from the window's left edge: the detail from 0 to [detailEnd], the list from
 * [listStart] to the right edge. They meet on the fold, or on the hinge band when the device reports one, so
 * neither pane runs under it; [SPINE_GUTTER] then keeps their rows clear of the crease.
 */
@Immutable
internal data class SettingsPanes(
    val detailEnd: Dp,
    val listStart: Dp,
)

/** Two panes on a window with a spine, `null` where Settings stays one list. */
internal fun settingsPanes(shape: WindowShape): SettingsPanes? {
    val spine = shape.spine ?: return null
    // The spine is the fold itself when the window has a vertical one there; its band may be a hinge's width.
    val hinge = shape.fold?.takeIf { it.vertical && it.center == spine }?.bounds
    return SettingsPanes(detailEnd = hinge?.left ?: spine, listStart = hinge?.right ?: spine)
}

/** From the spine to the rows on each side of it: a fold is creased, and the eye needs a gap between two lists. */
internal val SPINE_GUTTER = 24.dp

/**
 * The widest the single list grows, on a phone held sideways or a tablet held upright: rows wider than this put
 * their switch too far from their title to read as one line.
 */
internal val SINGLE_LIST_MAX_WIDTH = 640.dp
