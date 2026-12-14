package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Accept Arabic-Indic and Western digits from either platform keyboard. */
internal fun practicePageNumber(input: CharSequence): Int? = practiceNumber(input, Mushaf.PAGE_COUNT)

internal fun practiceNumber(
    input: CharSequence,
    maximum: Int,
): Int? {
    val digits = input.trim()
    if (digits.length !in 1..MAX_DIGITS || digits.any { !it.isDigit() }) return null
    val number = digits.fold(0) { n, digit -> n * DECIMAL_BASE + digit.digitToInt() }
    return number.takeIf { it in 1..maximum }
}

@Composable
internal fun NumberChoice(
    label: StringResource,
    selected: Int,
    values: IntRange,
    change: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        Choice(selected, values, { it.toArabicIndicDigits() }, change)
    }
}

private const val MAX_DIGITS = 3
private const val DECIMAL_BASE = 10
