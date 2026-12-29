package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.NumberDialog
import com.haithamassoli.aywabayan.ui.reader.DockIcon
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.wird_less
import com.haithamassoli.aywabayan.ui.resources.wird_more
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A number under two large buttons. By one up to ten and by five after it where [coarse], as minutes are chosen by the
 * quarter of an hour; a tap on the number writes any other, under [title]. With [amount], the number is said with its
 * noun, as «جزء واحد» and «حزبان» have none to draw apart from it.
 */
@Composable
internal fun WirdStepper(
    value: Int,
    unit: String,
    range: IntRange,
    coarse: Boolean,
    amount: String? = null,
    title: String = unit,
    change: (Int) -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    RoundCard {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton(Res.drawable.ic_remove, Res.string.wird_less, value > range.first, filled = false) {
                change(value.stepped(-1, coarse).coerceIn(range))
            }
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(role = Role.Button) { asking = true }
                    .padding(8.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val type = MaterialTheme.typography
                val style = if (amount == null) type.displayMediumEmphasized else type.headlineLargeEmphasized
                Text(
                    amount ?: value.toArabicIndicDigits(),
                    style = style,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    // Between the buttons a phone has no room for «١٢ حزبًا» in the largest text of the system.
                    autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = style.fontSize),
                )
                Text(
                    unit,
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
            StepButton(Res.drawable.ic_add, Res.string.wird_more, value < range.last, filled = true) {
                change(value.stepped(1, coarse).coerceIn(range))
            }
        }
    }
    if (asking) NumberDialog(title, value, range.last, { asking = false }) { change(it.coerceIn(range)) }
}

/** A weekday's own amount, in one row. */
@Composable
internal fun WirdSmallStepper(
    label: String,
    value: Int,
    said: String,
    range: IntRange,
    coarse: Boolean,
    change: (Int) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        val tint = AyWaBayanThemeTokens.colors.tint
        val less = stringResource(Res.string.wird_less)
        val more = stringResource(Res.string.wird_more)
        DockIcon(
            Res.drawable.ic_remove,
            "$less، $label",
            { change(value.stepped(-1, coarse).coerceIn(range)) },
            tint,
            enabled = value > range.first,
        )
        Text(
            said,
            Modifier.widthIn(min = 64.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleMediumEmphasized,
            textAlign = TextAlign.Center,
        )
        DockIcon(
            Res.drawable.ic_add,
            "$more، $label",
            { change(value.stepped(1, coarse).coerceIn(range)) },
            tint,
            enabled = value < range.last,
        )
    }
}

@Composable
private fun StepButton(
    icon: DrawableResource,
    label: StringResource,
    enabled: Boolean,
    filled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        shapes =
            IconButtonDefaults.shapes(
                shape = RoundedCornerShape(20.dp),
                pressedShape = RoundedCornerShape(12.dp),
            ),
        modifier = Modifier.size(64.dp),
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = if (filled) scheme.primary else scheme.primaryContainer,
                contentColor = if (filled) scheme.onPrimary else scheme.onPrimaryContainer,
            ),
    ) { Icon(painterResource(icon), stringResource(label)) }
}

/** The next amount up or down: 8, 9, 10, 15, 20, and back the same way. */
internal fun Int.stepped(
    way: Int,
    coarse: Boolean,
): Int {
    val fine = if (way > 0) FINE - 1 else FINE
    if (!coarse || this <= fine) return this + way
    return if (way > 0) this / COARSE_STEP * COARSE_STEP + COARSE_STEP else (this - 1) / COARSE_STEP * COARSE_STEP
}

private const val FINE = 10
private const val COARSE_STEP = 5
