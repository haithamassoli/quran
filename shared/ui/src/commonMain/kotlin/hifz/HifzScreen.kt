package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.hifz.HifzPath
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.AppLink
import com.haithamassoli.aywabayan.ui.navigation.HifzKnownRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzPlanRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzTimeRoute
import com.haithamassoli.aywabayan.ui.navigation.Route
import com.haithamassoli.aywabayan.ui.reader.DockIcon
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_progress
import com.haithamassoli.aywabayan.ui.resources.hifz_settings
import com.haithamassoli.aywabayan.ui.resources.hifz_tests
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.hifz_today
import com.haithamassoli.aywabayan.ui.resources.ic_settings
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Where the screens of «حفظي» lead: to each other, back, and to the mushaf. */
internal class HifzDoors(
    val back: () -> Unit,
    val open: (Route) -> Unit,
    /** Closes everything over the reader and asks it for this. */
    val read: (AppLink) -> Unit,
)

internal enum class HifzSection(
    val label: StringResource,
) {
    TODAY(Res.string.hifz_today),
    PROGRESS(Res.string.hifz_progress),
    TESTS(Res.string.hifz_tests),
}

/**
 * «حفظي»: today's portion, how the memorization stands, and its tests, opening on the [first] of them; before there is a
 * plan, its first question.
 */
@Composable
internal fun HifzScreen(
    doors: HifzDoors,
    first: HifzSection = HifzSection.TODAY,
    viewModel: HifzViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    when {
        now == null -> HifzScaffold(stringResource(Res.string.hifz_title), doors.back) {}
        !now.record.started -> StartScreen(doors.back) { doors.open(questionAfter(it)) }
        else -> Hub(now, viewModel.changes, doors, first)
    }
}

@Composable
private fun Hub(
    now: HifzNow,
    changes: HifzChanges,
    doors: HifzDoors,
    first: HifzSection,
) {
    var section by rememberSaveable { mutableStateOf(first) }
    HifzScaffold(
        stringResource(Res.string.hifz_title),
        doors.back,
        actions = {
            DockIcon(
                Res.drawable.ic_settings,
                stringResource(Res.string.hifz_settings),
                { doors.open(HifzPlanRoute) },
                AyWaBayanThemeTokens.colors.tint,
            )
        },
        header = {
            ConnectedChoices(
                HifzSection.entries.map { stringResource(it.label) },
                section.ordinal,
                { section = HifzSection.entries[it] },
            )
        },
        foot = todayFoot(now, changes, doors).takeIf { section == HifzSection.TODAY },
        width = if (section == HifzSection.TESTS && LocalWindowShape.current.wide) hifzColumns().width else HifzWidth,
    ) {
        Column(Modifier.fadesInOn(section), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (section) {
                HifzSection.TODAY -> TodaySection(now, changes, doors)
                HifzSection.PROGRESS -> ProgressSection(now, changes, doors)
                HifzSection.TESTS -> TestsSection(now, changes, doors)
            }
        }
    }
}

/** A beginner knows nothing yet, so there is nothing to ask but the time. */
internal fun questionAfter(path: HifzPath): Route =
    if (path == HifzPath.BEGIN) HifzTimeRoute(path, picks = "") else HifzKnownRoute(path)
