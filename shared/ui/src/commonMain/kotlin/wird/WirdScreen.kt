package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.HifzPanes
import com.haithamassoli.aywabayan.ui.hifz.HifzScaffold
import com.haithamassoli.aywabayan.ui.navigation.AppLink
import com.haithamassoli.aywabayan.ui.navigation.ClosedByAppShortcut
import com.haithamassoli.aywabayan.ui.navigation.Route
import com.haithamassoli.aywabayan.ui.navigation.WirdPlansRoute
import com.haithamassoli.aywabayan.ui.reader.DockIcon
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_tune
import com.haithamassoli.aywabayan.ui.resources.wird_edit
import com.haithamassoli.aywabayan.ui.resources.wird_pause
import com.haithamassoli.aywabayan.ui.resources.wird_progress
import com.haithamassoli.aywabayan.ui.resources.wird_title
import com.haithamassoli.aywabayan.ui.resources.wird_today
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModel

/** Where the screens of «وردي» lead: to each other, back, to the mushaf and to «حفظي». */
internal class WirdDoors(
    val back: () -> Unit,
    val open: (Route) -> Unit,
    /** Closes everything over the reader and asks it for this. */
    val read: (AppLink) -> Unit,
    val hifz: () -> Unit,
    /** To «حفظي» once a ready target of it was set out for, past the gallery it was in. */
    val aimed: () -> Unit,
    /** Back to where a wird was to be added, once it is: past the ready ones and the page it was made on. */
    val made: () -> Unit,
)

private enum class WirdSection(
    val label: StringResource,
) {
    TODAY(Res.string.wird_today),
    PROGRESS(Res.string.wird_progress),
}

/** What is over the screen, one at a time. */
@Serializable
internal sealed interface WirdSheet {
    /** «من مصحفي», on [day], beginning with what [kind] counts. */
    @Serializable
    data class Hand(
        val day: Int,
        val kind: WirdKind,
    ) : WirdSheet

    @Serializable
    data object Pause : WirdSheet

    /** The ways out of a khatma that is late. */
    @Serializable
    data object Late : WirdSheet

    /** What there is to know of one wird, and to do with it. */
    @Serializable
    data class One(
        val one: WirdOne,
    ) : WirdSheet

    /** What was read on [day]. */
    @Serializable
    data class Day(
        val day: Int,
    ) : WirdSheet
}

/**
 * «وردي»: the wirds of today and how they went, on the second of them when it opens on its [progress]; before there is
 * any, the ready ones to begin with.
 */
@Composable
internal fun WirdScreen(
    doors: WirdDoors,
    progress: Boolean = false,
    viewModel: WirdViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    val aim: (HifzPlan) -> Unit = { viewModel.aim(it, doors.aimed) }
    when {
        now == null -> {
            HifzScaffold(stringResource(Res.string.wird_title), doors.back) {}
        }

        now.fresh -> {
            WirdGalleryScreen(stringResource(Res.string.wird_title), now, { viewModel.send(it) }, aim, doors) {
                WirdStart()
            }
        }

        else -> {
            val byPrayer by viewModel.byPrayer.collectAsStateWithLifecycle()
            val first = if (progress) WirdSection.PROGRESS else WirdSection.TODAY
            Hub(now, byPrayer, viewModel::layOut, { viewModel.send(it) }, aim, doors, first)
        }
    }
}

@Composable
private fun Hub(
    now: WirdShown,
    byPrayer: Boolean,
    layOut: (byPrayer: Boolean) -> Unit,
    send: (WirdCommand) -> Unit,
    aim: (HifzPlan) -> Unit,
    doors: WirdDoors,
    first: WirdSection,
) {
    var section by rememberSaveable { mutableStateOf(first) }
    var sheet by rememberSerializable { mutableStateOf<WirdSheet?>(null) }
    // Out here, as turning the phone moves the parts and each would forget its own.
    var look by rememberSerializable { mutableStateOf(WirdLook()) }
    // `null` for today, which midnight moves on. A day chosen last week is not in the strip any more.
    var other by rememberSaveable { mutableStateOf<Int?>(null) }
    val day = other?.takeIf { chosen -> now.week.any { it.day == chosen } } ?: now.today
    val today =
        TodayDoors(doors, open = { sheet = it }, choose = { other = it.takeIf { it != now.today } }, layOut)
    var chosen by rememberSerializable { mutableStateOf<GalleryChoice?>(null) }
    val part: @Composable ColumnScope.(second: Boolean) -> Unit = { second ->
        Column(Modifier.fadesInOn(section), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (section) {
                WirdSection.TODAY -> {
                    WirdTodaySection(now, day, byPrayer, second, today)
                    if (now.wirds.isEmpty()) WirdGallery(now, doors, second) { chosen = it }
                }

                WirdSection.PROGRESS -> {
                    WirdProgressSection(now, look, { look = it }, second) { sheet = it }
                }
            }
        }
    }
    HifzPanes(
        stringResource(Res.string.wird_title),
        doors.back,
        actions = {
            val tint = AyWaBayanThemeTokens.colors.tint
            if (!now.on.paused && now.wirds.isNotEmpty()) {
                DockIcon(
                    Res.drawable.ic_pause,
                    stringResource(Res.string.wird_pause),
                    { sheet = WirdSheet.Pause },
                    tint,
                )
            }
            DockIcon(
                Res.drawable.ic_tune,
                stringResource(Res.string.wird_edit),
                { doors.open(WirdPlansRoute) },
                tint,
            )
        },
        header = {
            ConnectedChoices(
                WirdSection.entries.map { stringResource(it.label) },
                section.ordinal,
                { section = WirdSection.entries[it] },
            )
        },
        foot = wirdFoot(now, send, doors).takeIf { section == WirdSection.TODAY },
        first = { part(false) },
        second = { part(true) },
    )
    Chosen(now, chosen, send, aim, doors) { chosen = null }
    WirdSheets(sheet, now, send, doors, { sheet = it }) { sheet = null }
}

@Composable
private fun WirdSheets(
    sheet: WirdSheet?,
    now: WirdShown,
    send: (WirdCommand) -> Unit,
    doors: WirdDoors,
    open: (WirdSheet) -> Unit,
    close: () -> Unit,
) {
    // A sheet covers where a notification or a widget leads.
    ClosedByAppShortcut(close)
    when (sheet) {
        is WirdSheet.Hand -> HandSheet(now, sheet, send, close)
        is WirdSheet.Pause -> PauseSheet(now.today, { send(WirdCommand.Pause(it)) }, close)
        is WirdSheet.Late -> LateWays(now, send, close)
        is WirdSheet.One -> OneSheet(now, sheet.one, send, doors, open, close)
        is WirdSheet.Day -> DaySheet(now, sheet.day, send, open, close)
        null -> Unit
    }
}

@Composable
private fun LateWays(
    now: WirdShown,
    send: (WirdCommand) -> Unit,
    close: () -> Unit,
) {
    val late = now.late
    val currentClose by rememberUpdatedState(close)
    if (late == null) {
        // Read or planned anew on another device meanwhile. Left open, it would come back by itself the next time.
        LaunchedEffect(Unit) { currentClose() }
    } else {
        LateSheet(late, now.today, send, close)
    }
}
