package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.core.settings.SettingsMatch
import com.haithamassoli.aywabayan.core.settings.SettingsPlace
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import com.haithamassoli.aywabayan.core.settings.SettingsTarget
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.secondaryInk
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.reminders_blocked_summary
import com.haithamassoli.aywabayan.ui.resources.settings_search_none
import com.haithamassoli.aywabayan.ui.resources.settings_search_none_hint
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The sections of Settings as large rows, each with a line on what is in it, so the reader finds the way without
 * opening them. On a wide window the [chosen] one is filled, since its rows show beside it; on a phone nothing is
 * chosen, and every row opens a page.
 */
@Composable
internal fun SettingsDirectory(
    support: SettingsSupport,
    chosen: SettingsSection?,
    onChoose: (SettingsSection) -> Unit,
) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(GROUP_GAP)) {
        // Without headings: the icons and the gaps already part the groups.
        SECTION_GROUPS
            .map {
                it.filter { section ->
                    section.offered(support)
                }
            }.filter { it.isNotEmpty() }
            .forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    group.forEachIndexed { index, section ->
                        SectionRow(
                            section,
                            selected = (section == chosen).takeIf { chosen != null && !section.opensScreen },
                            index,
                            group.size,
                        ) { onChoose(section) }
                    }
                }
            }
    }
}

/** One section: chosen in place when [selected] says whether it is, or a row with a chevron when it is `null`. */
@Composable
private fun SectionRow(
    section: SettingsSection,
    selected: Boolean?,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    val summary = section.summaryNow()
    if (selected == null) {
        DirectoryRow(section.icon, section.title, summary, index, count, onClick)
    } else {
        SegmentedListItem(
            selected = selected,
            onClick = onClick,
            shapes = ListItemDefaults.segmentedShapes(index, count),
            modifier = Modifier.heightIn(min = SECTION_ROW_HEIGHT),
            colors = sectionColors(),
            verticalAlignment = Alignment.CenterVertically,
            leadingContent = { Icon(painterResource(section.icon), null) },
            supportingContent = { Text(stringResource(summary)) },
        ) { RowTitle(section.title) }
    }
}

/** What is in the section, or that its alerts are on and the system lets none through. */
@Composable
private fun SettingsSection.summaryNow(): StringResource {
    if (this != SettingsSection.NOTIFICATIONS) return summary
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    val allowed by Reminders.allowed.collectAsStateWithLifecycle()
    return if (settings.enabled && !allowed) Res.string.reminders_blocked_summary else summary
}

/** A row of the directory that opens a page or a screen. */
@Composable
internal fun DirectoryRow(
    icon: DrawableResource,
    title: StringResource,
    summary: StringResource,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = Modifier.heightIn(min = SECTION_ROW_HEIGHT),
        colors = sectionColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { Icon(painterResource(icon), null) },
        supportingContent = { Text(stringResource(summary)) },
        trailingContent = { Chevron() },
    ) { RowTitle(title) }
}

@Composable
private fun RowTitle(title: StringResource) {
    Text(stringResource(title), style = MaterialTheme.typography.titleMediumEmphasized)
}

@Composable
private fun Chevron() {
    Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.mirroredInRtl())
}

@Composable
private fun sectionColors(): ListItemColors {
    val scheme = MaterialTheme.colorScheme
    return ListItemDefaults.segmentedColors(
        containerColor = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
        leadingContentColor = scheme.primary,
        trailingContentColor = scheme.primary,
        supportingContentColor = secondaryInk(),
        selectedContainerColor = scheme.primary,
        selectedContentColor = scheme.onPrimary,
        selectedLeadingContentColor = scheme.onPrimary,
        selectedSupportingContentColor = scheme.onPrimary,
    )
}

/**
 * What the search found, the best first: each setting under its own name with the way to it, and the choice the query
 * named. The rows open a place and change nothing.
 */
@Composable
internal fun SettingsResults(
    results: List<SettingsMatch<SettingsTarget>>,
    ios: Boolean,
    onOpen: (SettingsTarget) -> Unit,
) {
    if (results.isEmpty()) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 32.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(Res.string.settings_search_none),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Text(stringResource(Res.string.settings_search_none_hint), textAlign = TextAlign.Center)
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        results.forEachIndexed { index, match -> ResultRow(match, ios, index, results.size) { onOpen(match.target) } }
    }
}

@Composable
private fun ResultRow(
    match: SettingsMatch<SettingsTarget>,
    ios: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    val (icon, title, way) =
        when (val target = match.target) {
            is SettingsSection -> {
                Triple(target.icon, target.title, stringResource(target.summary))
            }

            is SettingsPlace -> {
                Triple(target.icon, target.title, stringResource(target.home))
            }

            is SettingId -> {
                val path = listOfNotNull(target.section.title, target.page?.title).map { stringResource(it) }
                // The chevron the way reads in Arabic: written ›, the right-to-left text mirrors it to point left.
                val way = path.joinToString(" › ") + match.option?.let { " · $it" }.orEmpty()
                Triple(target.section.icon, target.texts(ios)?.title ?: target.section.title, way)
            }
        }
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary) },
        supportingContent = { Text(way) },
        trailingContent = { Chevron() },
    ) {
        Text(stringResource(title))
    }
}

/** Between the groups of the directory, and from what is over them. */
internal val GROUP_GAP = 16.dp

/** Taller than a settings row, as Material's list-detail lists are: the directory is the page's main control. */
private val SECTION_ROW_HEIGHT = 72.dp
