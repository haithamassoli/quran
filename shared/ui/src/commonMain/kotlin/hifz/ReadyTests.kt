package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzSuggestion
import com.haithamassoli.aywabayan.core.hifz.HifzSuggestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.hifzSuggestions
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.CardShape
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.HifzTestRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_day_today
import com.haithamassoli.aywabayan.ui.resources.hifz_ready
import com.haithamassoli.aywabayan.ui.resources.hifz_ready_calm
import com.haithamassoli.aywabayan.ui.resources.hifz_ready_calm_line
import com.haithamassoli.aywabayan.ui.resources.hifz_ready_goal
import com.haithamassoli.aywabayan.ui.resources.hifz_ready_idle
import com.haithamassoli.aywabayan.ui.resources.hifz_ready_juz
import com.haithamassoli.aywabayan.ui.resources.hifz_ready_pairs
import com.haithamassoli.aywabayan.ui.resources.hifz_ready_since
import com.haithamassoli.aywabayan.ui.resources.hifz_ready_slips
import com.haithamassoli.aywabayan.ui.resources.hifz_ready_untested
import com.haithamassoli.aywabayan.ui.resources.hifz_ready_weak
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_in
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_history
import com.haithamassoli.aywabayan.ui.resources.ic_similar
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.ic_sun_dawn
import com.haithamassoli.aywabayan.ui.resources.ic_test
import com.haithamassoli.aywabayan.ui.resources.ic_warning
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** «مقترح لك»: tests made ready from what the record says of this reader, one tap away. Nothing when it says nothing. */
@Composable
internal fun ReadyTests(
    now: HifzNow,
    doors: HifzDoors,
) {
    val ready = remember(now) { hifzSuggestions(now.record, now.today, now.kept) }
    if (ready.isEmpty()) return
    SectionTitle(Res.string.hifz_ready)
    val edge = if (LocalWindowShape.current.wide) 0.dp else ScreenEdge
    Row(
        Modifier
            .toEdges(
                edge,
            ).horizontalScroll(rememberScrollState())
            .padding(horizontal = edge)
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (test in ready) ReadyCard(test, now.record.plan.quiet, doors, Modifier.fillMaxHeight())
    }
}

@Composable
private fun ReadyCard(
    test: HifzSuggestion,
    quiet: Boolean,
    doors: HifzDoors,
    modifier: Modifier = Modifier,
) {
    val look = test.kind.tint.look()
    val title = stringResource(test.kind.title)
    Surface(
        onClick = { doors.open(HifzTestRoute(test.spec(title))) },
        shape = CardShape,
        color = look.fill,
        contentColor = AyWaBayanThemeTokens.colors.text,
        modifier = modifier.width(CardWidth).heightIn(min = CardHeight).semantics { role = Role.Button },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Icon(painterResource(test.kind.icon), null, Modifier.size(26.dp), tint = look.ink)
                Icon(painterResource(Res.drawable.ic_study_play), null, Modifier.size(24.dp), tint = look.ink)
            }
            Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
            test.line(quiet)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (test.places.isNotEmpty()) {
                Text(placesText(test.places), color = look.ink, style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
    }
}

/** That of a juz is the test of the juz, wherever it is begun, so that its scores are set beside each other. */
private fun HifzSuggestion.spec(title: String): HifzTestSpec =
    if (kind == HifzSuggestionKind.JUZ) {
        HifzTestSpec(HifzTestKind.JUZ, request)
    } else {
        HifzTestSpec(HifzTestKind.PRACTICE, request, name = title)
    }

private val HifzSuggestionKind.title: StringResource
    get() =
        when (this) {
            HifzSuggestionKind.GOAL -> Res.string.hifz_ready_goal
            HifzSuggestionKind.SLIPS -> Res.string.hifz_ready_slips
            HifzSuggestionKind.PAIRS -> Res.string.hifz_ready_pairs
            HifzSuggestionKind.JUZ -> Res.string.hifz_ready_juz
            HifzSuggestionKind.WEAK -> Res.string.hifz_ready_weak
            HifzSuggestionKind.IDLE -> Res.string.hifz_ready_idle
            HifzSuggestionKind.UNTESTED -> Res.string.hifz_ready_untested
            HifzSuggestionKind.CALM -> Res.string.hifz_ready_calm
        }

private val HifzSuggestionKind.icon: DrawableResource
    get() =
        when (this) {
            HifzSuggestionKind.GOAL -> Res.drawable.ic_star
            HifzSuggestionKind.SLIPS, HifzSuggestionKind.WEAK -> Res.drawable.ic_warning
            HifzSuggestionKind.PAIRS -> Res.drawable.ic_similar
            HifzSuggestionKind.JUZ -> Res.drawable.ic_check
            HifzSuggestionKind.IDLE -> Res.drawable.ic_history
            HifzSuggestionKind.UNTESTED -> Res.drawable.ic_test
            HifzSuggestionKind.CALM -> Res.drawable.ic_sun_dawn
        }

/** The colours of the map, so that a card is read as what it is about. */
private val HifzSuggestionKind.tint: HifzStrength?
    get() =
        when (this) {
            HifzSuggestionKind.SLIPS, HifzSuggestionKind.WEAK -> HifzStrength.WEAK
            HifzSuggestionKind.GOAL, HifzSuggestionKind.IDLE, HifzSuggestionKind.UNTESTED -> HifzStrength.FAIR
            HifzSuggestionKind.JUZ, HifzSuggestionKind.CALM -> HifzStrength.STRONG
            HifzSuggestionKind.PAIRS -> null
        }

/** How much or how long. A plan that hides its counts keeps what is no count of the reader's faults. */
@Composable
private fun HifzSuggestion.line(quiet: Boolean): String? =
    when (kind) {
        HifzSuggestionKind.GOAL -> {
            if (count == 0) {
                stringResource(Res.string.hifz_day_today)
            } else {
                stringResource(Res.string.hifz_similar_in, counted(count, DayForms))
            }
        }

        HifzSuggestionKind.JUZ -> {
            juzName(count)
        }

        HifzSuggestionKind.CALM -> {
            stringResource(Res.string.hifz_ready_calm_line)
        }

        else -> {
            if (quiet) null else amount()
        }
    }

@Composable
private fun HifzSuggestion.amount(): String =
    when (kind) {
        HifzSuggestionKind.SLIPS -> counted(count, AyahForms)
        HifzSuggestionKind.PAIRS -> counted(count, PlaceForms)
        HifzSuggestionKind.IDLE -> stringResource(Res.string.hifz_ready_since, counted(count, DayForms))
        else -> counted(count, PageForms)
    }

/** Wider than its place by [edge] on both sides: a row that scrolls sideways goes on to the edge of the screen. */
private fun Modifier.toEdges(edge: Dp): Modifier =
    layout { measurable, constraints ->
        val more = edge.roundToPx() * 2
        val placeable = measurable.measure(constraints.offset(horizontal = more))
        layout(placeable.width - more, placeable.height) { placeable.place(-more / 2, 0) }
    }

private val ScreenEdge = 16.dp
private val CardWidth = 176.dp
private val CardHeight = 164.dp
