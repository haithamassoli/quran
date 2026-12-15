package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The form a noun takes after a count, as Arabic writes it: one and two have words of their own, three to ten take
 * the plural («آيات»), eleven to ninety-nine the accusative singular («موضعًا») and the hundreds the genitive
 * singular («موضع»). Only the last two digits count, so 110 is «١١٠ آيات» and 111 is «١١١ آية».
 *
 * Kept in code rather than in `<plurals>`: Compose resources choose the plural rule by the device locale, and a
 * phone set to English would get the English rule (one, other) under Arabic text.
 */
internal enum class ArabicCount { NONE, ONE, TWO, FEW, MANY, OTHER }

@Suppress("MagicNumber") // The ranges are the grammar's own.
internal fun arabicCount(n: Int): ArabicCount =
    when {
        n == 0 -> ArabicCount.NONE
        n == 1 -> ArabicCount.ONE
        n == 2 -> ArabicCount.TWO
        n % 100 in 3..10 -> ArabicCount.FEW
        n % 100 in 11..99 -> ArabicCount.MANY
        else -> ArabicCount.OTHER
    }

/**
 * One string per form of a counted noun. Most nouns read the same after eleven and after a hundred («آية»), and a
 * count of none is often written like many, so [other] and [none] fall back to [many].
 */
internal class CountForms(
    private val one: StringResource,
    private val two: StringResource,
    private val few: StringResource,
    private val many: StringResource,
    private val other: StringResource = many,
    private val none: StringResource = many,
) {
    fun of(n: Int): StringResource =
        when (arabicCount(n)) {
            ArabicCount.NONE -> none
            ArabicCount.ONE -> one
            ArabicCount.TWO -> two
            ArabicCount.FEW -> few
            ArabicCount.MANY -> many
            ArabicCount.OTHER -> other
        }
}

/** The form of [forms] that suits [n], formatted with [formatArgs]. */
@Composable
internal fun countString(
    n: Int,
    forms: CountForms,
    vararg formatArgs: Any,
): String = stringResource(forms.of(n), *formatArgs)
