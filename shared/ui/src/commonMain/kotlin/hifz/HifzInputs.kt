package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.DialogTextField
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.practiceNumber
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_number_error
import com.haithamassoli.aywabayan.ui.resources.hifz_save
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The reader's own answer, two by two in the colours of the map, so that a tap here and a page there are read as one
 * thing.
 */
@Composable
internal fun StrengthChoices(
    choices: List<HifzStrength>,
    label: (HifzStrength) -> StringResource,
    selected: HifzStrength?,
    choose: (HifzStrength) -> Unit,
    modifier: Modifier = Modifier,
    radio: Boolean = true,
) {
    Column(
        if (radio) modifier.selectableGroup() else modifier,
        verticalArrangement = Arrangement.spacedBy(GridGap),
    ) {
        choices.chunked(2).forEach { pair ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(GridGap)) {
                pair.forEach { strength ->
                    val look = strength.look()
                    val chosen = strength == selected
                    val shape = RoundedCornerShape(if (chosen) 26.dp else 16.dp)
                    Surface(
                        onClick = { choose(strength) },
                        shape = shape,
                        color = look.fill,
                        contentColor = AyWaBayanThemeTokens.colors.text,
                        border = if (chosen) BorderStroke(2.dp, look.ink) else null,
                        modifier =
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp).semantics {
                                role = if (radio) Role.RadioButton else Role.Button
                                if (radio) this.selected = chosen
                            },
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            look.mark?.let { Icon(painterResource(it), null, Modifier.size(18.dp), tint = look.ink) }
                            Text(
                                stringResource(label(strength)),
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The four answers after a recitation, the best first. */
internal val Grades = listOf(HifzStrength.STRONG, HifzStrength.FAIR, HifzStrength.WEAK, HifzStrength.LOST)

/** What the reader can say of what they know. */
internal val Claims = Grades + HifzStrength.UNTESTED

/** A row with a number, which opens a small dialog to write another: quicker than stepping to page 440. */
@Composable
internal fun NumberRow(
    title: String,
    value: Int,
    maximum: Int,
    shapes: ListItemShapes,
    label: @Composable (Int) -> String = { it.toArabicIndicDigits() },
    change: (Int) -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    SegmentedListItem(
        onClick = { asking = true },
        shapes = shapes,
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = { Text(label(value), style = MaterialTheme.typography.titleMedium) },
    ) { Text(title) }
    if (asking) NumberDialog(title, value, maximum, { asking = false }, change)
}

/** Asks for a number up to [maximum], in place of [value]. */
@Composable
internal fun NumberDialog(
    title: String,
    value: Int,
    maximum: Int,
    close: () -> Unit,
    change: (Int) -> Unit,
) {
    val field = rememberTextFieldState(value.toArabicIndicDigits())
    val number = practiceNumber(field.text, maximum)
    AppDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DialogTextField(
                    field,
                    title,
                    TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (number == null) {
                    Text(
                        stringResource(Res.string.hifz_number_error, maximum.toArabicIndicDigits()),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = number != null,
                onClick = {
                    close()
                    number?.let(change)
                },
            ) { Text(stringResource(Res.string.hifz_save)) }
        },
        dismissButton = {
            TextButton(onClick = close) { Text(stringResource(Res.string.saved_cancel)) }
        },
    )
}

/** A question before something that cannot be taken back. */
@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    dismiss: String,
    close: () -> Unit,
    accept: () -> Unit,
) {
    AppDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = accept) { Text(confirm) } },
        dismissButton = { TextButton(onClick = close) { Text(dismiss) } },
    )
}
