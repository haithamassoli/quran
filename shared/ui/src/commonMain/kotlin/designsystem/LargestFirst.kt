package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * An auto-size for a line that nearly always fits at its [largest] size: that size when it does, and otherwise what
 * `TextAutoSize.StepBased(smallest, largest, 0.25.sp)` picks.
 *
 * StepBased bisects, with about six layouts per measure, and each one shapes the text again because the font size
 * changes. The surah line of the slider's preview changes every time the thumb crosses into another surah, and on the
 * Galaxy S23 its six layouts made most of the late frames of a scrub. Nearly every line fits at 18 sp, so one layout is
 * enough for it.
 *
 * For a line that fits, StepBased itself does not always land on the largest size: float rounding in its bisection
 * leaves it a step lower (17.75 sp for 18) or a hair lower at some densities and font scales, the Galaxy S23 at font
 * scale 0.9 among them. Matching that would cost a second layout there, so a line that fits gets the size that was asked
 * for at every density. A line that overflows at it gets StepBased.
 *
 * It holds nothing but its sizes, because the text node compares auto-sizes by equality and lays out again when they
 * differ. Every call lays out, and for a line that fits returns the size of that layout, which the text node then reuses:
 * a size remembered from another call could go with a layout made for other constraints. StepBased may end on a size too
 * large, and the node then lays out once more.
 *
 * [overflows] is the library's own check (foundation 1.14.0-alpha02 on Android, Compose Multiplatform 1.13.0 on iOS),
 * so "fits" means what it means to StepBased. Compare it with `AutoSizeStepBased` again when Compose is upgraded.
 */
internal data class LargestFirst(
    private val smallest: TextUnit,
    private val largest: TextUnit,
) : TextAutoSize {
    private val stepBased = TextAutoSize.StepBased(smallest, largest, 0.25.sp)

    override fun TextAutoSizeLayoutScope.getFontSize(
        constraints: Constraints,
        text: AnnotatedString,
    ): TextUnit {
        val scope = this
        if (!performLayout(constraints, text, largest).overflows()) return largest
        // An explicit dispatch receiver: a bare call here would resolve to this object and recurse.
        return with(stepBased) { scope.getFontSize(constraints, text) }
    }
}

/** `AutoSizeStepBased.didOverflow`, for a line that ends in an ellipsis and for one cut at its box. */
private fun TextLayoutResult.overflows(): Boolean =
    if (layoutInput.overflow == TextOverflow.Ellipsis) {
        lineCount > 0 && isLineEllipsized(lineCount - 1)
    } else {
        didOverflowWidth || didOverflowHeight
    }
