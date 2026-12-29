package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzView
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.WaysOutSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.moveWay
import com.haithamassoli.aywabayan.ui.designsystem.components.raiseWay
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.navigation.ClosedByAppShortcut
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_ways_line
import com.haithamassoli.aywabayan.ui.resources.hifz_ways_title
import com.haithamassoli.aywabayan.ui.resources.hifz_ways_zero
import org.jetbrains.compose.resources.stringResource

/** The plans a late one can become. With neither, only the reader can say what gives way. */
internal class LateAim(
    val raise: HifzPlan?,
    val move: HifzPlan?,
)

/** `null` while what the reader set out for is in time, and while the plan stands still by their own choice. */
internal val HifzView.late: LateAim?
    get() {
        val target = target
        val goal = goal
        return when {
            today.paused -> null

            target != null -> LateAim(target.raise, target.move).takeUnless { target.onTime }

            // Once it has begun there is no day left to have it by.
            goal != null && goal.daysLeft > 0 -> LateAim(goal.raise, move = null).takeUnless { goal.onTime }

            else -> null
        }
    }

/** «كيف تدرك هدفك؟»: more a day for the same day, or a later day for the same amount. */
@Composable
internal fun LateSheet(
    now: HifzNow,
    late: LateAim,
    adopt: (HifzPlan) -> Unit,
    close: () -> Unit,
) {
    val plan = now.record.plan
    val day = plan.target?.by ?: plan.goal?.day ?: return
    val lines = plan.newLines
    val date = dateText(day, now.today)
    ClosedByAppShortcut(close)
    WaysOutSheet(
        stringResource(Res.string.hifz_ways_title),
        stringResource(Res.string.hifz_ways_line),
        listOfNotNull(
            late.raise?.let {
                raiseWay(
                    if (lines == 0) stringResource(Res.string.hifz_ways_zero) else lines.toArabicIndicDigits(),
                    counted(it.newLines, LineForms),
                    date,
                ) { adopt(it) }
            },
            late.move?.let { moved ->
                val end = moved.target?.by ?: return@let null
                moveWay(day, end, now.today, counted(lines, LineForms)) { adopt(moved) }
            },
        ),
        close,
    )
}
