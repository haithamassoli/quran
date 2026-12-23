package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.settings_title
import org.jetbrains.compose.resources.stringResource

/**
 * Settings on a window with a spine: list and detail, as the system settings of a tablet. The right pane, where a
 * right-to-left reader starts, holds the title, the back button, the search and the sections, or what the search
 * found. The left pane holds the rows of the chosen section under its name, at the height of the title, so the two
 * panes read as one page. A section that opens a screen of its own still opens it.
 *
 * Both panes stop at the fold, or at the hinge when there is one ([settingsPanes]), and keep [SPINE_GUTTER] from
 * it. Each keeps clear of the system bars and of a camera cutout on its own outer edge only: the spine has none.
 * The panes are placed by their sides of the screen, not by start and end, because the spine is measured from
 * the left edge.
 */
@Composable
internal fun SettingsListDetail(
    panes: SettingsPanes,
    chosen: SettingsSection,
    onBack: () -> Unit,
    listScroll: ScrollState,
    search: @Composable () -> Unit,
    list: @Composable () -> Unit,
    rows: @Composable (SettingsSection) -> Unit,
) {
    Box(Modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.groupedBackground)) {
        SectionDetail(
            chosen,
            rows,
            Modifier
                .align(AbsoluteAlignment.TopLeft)
                .width(panes.detailEnd)
                .fillMaxHeight(),
        )
        ListPane(
            onBack,
            listScroll,
            search,
            list,
            Modifier.fillMaxSize().absolutePadding(left = panes.listStart),
        )
    }
}

@Composable
private fun ListPane(
    onBack: () -> Unit,
    scroll: ScrollState,
    search: @Composable () -> Unit,
    list: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    // Clear of the spine and of the window's right edge, for the search as for the rows under it.
    val sides =
        Modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Right))
            .absolutePadding(left = SPINE_GUTTER, right = 16.dp)
    Column(modifier) {
        TopAppBar(
            title = {
                Text(
                    stringResource(Res.string.settings_title),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
            },
            navigationIcon = { BackButton(onClick = onBack, tint = colors.tint) },
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Right),
            colors =
                TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.groupedBackground,
                    titleContentColor = colors.textLegacy,
                ),
        )
        Box(sides.padding(bottom = 12.dp)) { search() }
        Box(
            Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .then(sides)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(bottom = 24.dp),
        ) { list() }
    }
}

/** The rows of [chosen] under its name; a new choice fades in, from the top of its rows. */
@Composable
private fun SectionDetail(
    chosen: SettingsSection,
    rows: @Composable (SettingsSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A fade, which is also what the app does when the reader asked for less motion.
    Crossfade(
        targetState = chosen,
        modifier = modifier,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "settings section",
    ) { section ->
        Column(Modifier.fillMaxSize()) {
            // As high as the title bar of the list, so the section's name sits level with «الإعدادات».
            Box(
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Left))
                    .absolutePadding(left = 16.dp, right = SPINE_GUTTER)
                    .fillMaxWidth()
                    .height(TopAppBarDefaults.TopAppBarExpandedHeight),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    stringResource(section.title),
                    color = AyWaBayanThemeTokens.colors.textLegacy,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    // Same inset as the text inside the rows below it.
                    modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Left + WindowInsetsSides.Bottom),
                    ).absolutePadding(left = 16.dp, right = SPINE_GUTTER, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                rows(section)
            }
        }
    }
}
