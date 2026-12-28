package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.AppSwitch
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.AyahForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_expand
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.ic_voice
import com.haithamassoli.aywabayan.ui.resources.listen_choose
import com.haithamassoli.aywabayan.ui.resources.listen_drag_hint
import com.haithamassoli.aywabayan.ui.resources.listen_each
import com.haithamassoli.aywabayan.ui.resources.listen_each_spoken
import com.haithamassoli.aywabayan.ui.resources.listen_gap
import com.haithamassoli.aywabayan.ui.resources.listen_gap_spoken
import com.haithamassoli.aywabayan.ui.resources.listen_hide
import com.haithamassoli.aywabayan.ui.resources.listen_less
import com.haithamassoli.aywabayan.ui.resources.listen_more
import com.haithamassoli.aywabayan.ui.resources.listen_reader
import com.haithamassoli.aywabayan.ui.resources.listen_rounds
import com.haithamassoli.aywabayan.ui.resources.listen_rounds_spoken
import com.haithamassoli.aywabayan.ui.resources.listen_seconds
import com.haithamassoli.aywabayan.ui.resources.listen_start
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Before the listening: the passage, which the handles on the page change, the reciter and how often to hear it. In low
 * or large text the settings scroll, and «ابدأ الاستماع» stays under them.
 */
@Composable
internal fun ListenSetup(
    listen: ListenPractice,
    choose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listen.options
    Column(modifier, verticalArrangement = Arrangement.spacedBy(CardGap)) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(CardGap),
        ) {
            val reciter = @Composable { ReciterChoice(options.reciter) { listen.options = options.copy(reciter = it) } }
            if (largeText()) {
                PassageTitle(options.passage, choose, Modifier.fillMaxWidth())
                reciter()
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PassageTitle(options.passage, choose, Modifier.weight(1f))
                    reciter()
                }
            }
            Steppers(options) { listen.options = it }
            HideSwitch(options.hide) { listen.options = options.copy(hide = it) }
        }
        Button(
            onClick = listen::start,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(stringResource(Res.string.listen_start), style = MaterialTheme.typography.titleSmallEmphasized)
        }
    }
}

/** What is chosen, and the way to any other surah and ayahs ([ListenPassageSheet]). */
@Composable
private fun PassageTitle(
    passage: Passage,
    choose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Column(
        modifier
            .clip(CardShape)
            .clickable(onClickLabel = stringResource(Res.string.listen_choose), role = Role.Button, onClick = choose)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                passageName(passage),
                Modifier.weight(1f, fill = false),
                color = colors.text,
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Icon(
                painterResource(Res.drawable.ic_expand),
                null,
                Modifier.rotate(DOWN).size(18.dp),
                tint = colors.secondaryText,
            )
        }
        Text(
            stringResource(Res.string.listen_drag_hint, counted(passage.to - passage.from + 1, AyahForms)),
            color = colors.secondaryText,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ReciterChoice(
    reciter: String,
    change: (String) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(Res.string.listen_reader)
    val name = reciterName(reciter)
    Surface(
        onClick = { open = true },
        shape = CircleShape,
        color = AyWaBayanThemeTokens.colors.tertiaryBackground,
        contentColor = AyWaBayanThemeTokens.colors.text,
        modifier = Modifier.semantics { contentDescription = "$label، $name" },
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(Res.drawable.ic_voice),
                null,
                Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                name,
                (if (largeText()) Modifier.weight(1f, fill = false) else Modifier.widthIn(max = MaxReciterWidth))
                    .clearAndSetSemantics {},
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(painterResource(Res.drawable.ic_expand), null, Modifier.rotate(DOWN).size(16.dp))
        }
    }
    if (open) {
        ListenRecitersSheet(reciter, { open = false }) {
            open = false
            change(it)
        }
    }
}

/** Beside each other the parts of the setup would then have room for a word or two each: they stand one under the other. */
@Composable
private fun largeText() = LocalDensity.current.fontScale > COMPACT_FONT_SCALE

/** The three numbers beside each other, or in large text one under the other. */
@Composable
private fun Steppers(
    options: ListenOptions,
    change: (ListenOptions) -> Unit,
) {
    val each: @Composable (Modifier) -> Unit = { modifier ->
        val value = options.each.toArabicIndicDigits()
        val label = Res.string.listen_each to Res.string.listen_each_spoken
        Stepper(label, value, options.each, 1..MAX_REPEAT, modifier) { change(options.copy(each = it)) }
    }
    val rounds: @Composable (Modifier) -> Unit = { modifier ->
        val value = options.rounds.toArabicIndicDigits()
        val label = Res.string.listen_rounds to Res.string.listen_rounds_spoken
        Stepper(label, value, options.rounds, 1..MAX_REPEAT, modifier) { change(options.copy(rounds = it)) }
    }
    val gap: @Composable (Modifier) -> Unit = { modifier ->
        val value = stringResource(Res.string.listen_seconds, options.gap.toArabicIndicDigits())
        val label = Res.string.listen_gap to Res.string.listen_gap_spoken
        Stepper(label, value, options.gap, 0..MAX_GAP, modifier) { change(options.copy(gap = it)) }
    }
    if (largeText()) {
        listOf(each, rounds, gap).forEach { it(Modifier.fillMaxWidth()) }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(CardGap)) {
            listOf(each, rounds, gap).forEach { it(Modifier.weight(1f)) }
        }
    }
}

/**
 * A number between − and ＋. Each button takes its half of the card and the number stands over both, so that a third of
 * a phone holds two targets as wide as a finger.
 *
 * @param label what it counts, and that in full for a screen reader.
 */
@Composable
private fun Stepper(
    label: Pair<StringResource, StringResource>,
    value: String,
    number: Int,
    range: IntRange,
    modifier: Modifier = Modifier,
    change: (Int) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val spoken = stringResource(label.second)
    Surface(modifier, shape = CardShape, color = colors.tertiaryBackground, contentColor = colors.text) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(label.first),
                Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp).clearAndSetSemantics {},
                color = colors.secondaryText,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                Row(Modifier.fillMaxWidth()) {
                    val half = Modifier.weight(1f).fillMaxHeight()
                    StepHalf(
                        Res.drawable.ic_remove,
                        stringResource(Res.string.listen_less, spoken),
                        value,
                        number > range.first,
                        StepStart,
                        Alignment.CenterStart,
                        half,
                    ) { change(number - 1) }
                    StepHalf(
                        Res.drawable.ic_add,
                        stringResource(Res.string.listen_more, spoken),
                        value,
                        number < range.last,
                        StepEnd,
                        Alignment.CenterEnd,
                        half,
                    ) { change(number + 1) }
                }
                Text(
                    value,
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun StepHalf(
    icon: DrawableResource,
    name: String,
    value: String,
    enabled: Boolean,
    shape: Shape,
    side: Alignment,
    modifier: Modifier = Modifier,
    click: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Box(
        modifier
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = click)
            .semantics {
                contentDescription = name
                stateDescription = value
            }.padding(horizontal = 12.dp),
        contentAlignment = side,
    ) {
        val tint = if (enabled) MaterialTheme.colorScheme.primary else colors.tertiaryText
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = tint)
    }
}

@Composable
private fun HideSwitch(
    checked: Boolean,
    change: (Boolean) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Surface(shape = CardShape, color = colors.tertiaryBackground, contentColor = colors.text) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(checked, role = Role.Switch, onValueChange = change)
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.listen_hide),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
            AppSwitch(checked)
        }
    }
}

private val CardShape = RoundedCornerShape(20.dp)

/** The outer corners of the card's two halves; the row lies at its foot. */
private val StepStart = RoundedCornerShape(topStart = 8.dp, topEnd = 0.dp, bottomEnd = 0.dp, bottomStart = 20.dp)
private val StepEnd = RoundedCornerShape(topStart = 0.dp, topEnd = 8.dp, bottomEnd = 20.dp, bottomStart = 0.dp)
private val CardGap = 8.dp

/** A longer name ends in «…»: the passage beside it is what the reader came to set. */
private val MaxReciterWidth = 128.dp

/** The arrow of the drawable points up. */
private const val DOWN = 180f
private const val MAX_REPEAT = 10
private const val MAX_GAP = 10
