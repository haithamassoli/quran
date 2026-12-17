package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * The auto-size of the slider preview's surah line ([PagePreviewCard]): 18 sp when the line fits at 18 sp, and
 * otherwise what `TextAutoSize.StepBased(13.sp, 18.sp, 0.25.sp)` picks.
 *
 * StepBased bisects with six layouts per measure, and each one shapes the text again because the font size
 * changes. The line changes every time the slider's thumb crosses into another surah, and on the Galaxy S23 those
 * six layouts made most of the late frames of a scrub (docs/perf/PERFORMANCE_AUDIT.md, F1). Nearly every line fits
 * at 18 sp, so one layout is enough for it.
 *
 * For a line that fits, StepBased itself does not always land on 18 sp: float rounding in its bisection leaves it
 * a step lower (17.75 sp) or a hair lower at some densities and font scales, the Galaxy S23 at font scale 0.9 among
 * them. Matching that would cost a second layout there, so a line that fits gets the 18 sp the card asks for at
 * every density (docs/perf/PERFORMANCE_PLAN.md, "PR review"). A line that overflows at 18 sp gets StepBased.
 *
 * A stateless object, because the text node compares auto-sizes by equality and lays out again when they differ.
 * Every call lays out and returns the size of its last layout, which the text node then reuses: a size remembered
 * from another call could go with a layout made for other constraints.
 *
 * [didOverflow] is the library's own check (foundation 1.14.0-alpha02 on Android, Compose Multiplatform 1.13.0 on
 * iOS), so "fits" means what it means to StepBased. Compare it with `AutoSizeStepBased` again when Compose is
 * upgraded.
 */
internal data object SurahLineAutoSize : TextAutoSize {
    private val Largest = 18.sp
    private val StepBased = TextAutoSize.StepBased(13.sp, Largest, 0.25.sp)

    override fun TextAutoSizeLayoutScope.getFontSize(
        constraints: Constraints,
        text: AnnotatedString,
    ): TextUnit {
        val scope = this
        if (!didOverflow(performLayout(constraints, text, Largest))) return Largest
        // An explicit dispatch receiver: a bare call here would resolve to this object and recurse.
        return with(StepBased) { scope.getFontSize(constraints, text) }
    }
}

/** `AutoSizeStepBased.didOverflow`, for every [TextOverflow]. */
private fun didOverflow(result: TextLayoutResult): Boolean =
    when (result.layoutInput.overflow) {
        TextOverflow.Clip, TextOverflow.Visible -> {
            didOverflowBounds(result)
        }

        TextOverflow.StartEllipsis, TextOverflow.MiddleEllipsis, TextOverflow.Ellipsis -> {
            didOverflowByEllipsize(result)
        }

        else -> {
            throw IllegalArgumentException("TextOverflow type ${result.layoutInput.overflow} is not supported.")
        }
    }

private fun didOverflowBounds(result: TextLayoutResult): Boolean = result.didOverflowWidth || result.didOverflowHeight

private fun didOverflowByEllipsize(result: TextLayoutResult): Boolean =
    when (result.lineCount) {
        0 -> {
            false
        }

        1 -> {
            result.isLineEllipsized(0)
        }

        else -> {
            when (result.layoutInput.overflow) {
                TextOverflow.StartEllipsis, TextOverflow.MiddleEllipsis -> didOverflowBounds(result)
                TextOverflow.Ellipsis -> result.isLineEllipsized(result.lineCount - 1)
                else -> false
            }
        }
    }
