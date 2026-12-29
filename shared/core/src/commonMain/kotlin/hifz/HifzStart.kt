package com.haithamassoli.aywabayan.core.hifz

/**
 * The plan a reader on [path] starts from, which they change on the next screen. What it is not about stays as it was
 * in this one: the pace measured, the goal, and whether the counts are hidden.
 */
fun HifzPlan.startingOn(path: HifzPath): HifzPlan =
    copy(
        path = path,
        minutes = if (path == HifzPath.BEGIN) SHORT_DAY else USUAL_DAY,
        newLines =
            when (path) {
                HifzPath.BEGIN -> FIRST_LESSON
                HifzPath.CONTINUE -> HALF_PAGE
                HifzPath.RESTORE, HifzPath.MAINTAIN -> 0
            },
        cycle = MONTH.takeIf { path == HifzPath.MAINTAIN },
        paused = false,
        newFrom = null,
        adviceFrom = null,
    )

/** Half as much to memorize, or `null` when half of it would be no lesson. */
val HifzPlan.halved: HifzPlan?
    get() = copy(newLines = (newLines / 2).coerceAtLeast(FIRST_LESSON)).takeIf { newLines > FIRST_LESSON }

private const val SHORT_DAY = 10
private const val USUAL_DAY = 20
private const val MONTH = 30
private const val FIRST_LESSON = 3
internal const val HALF_PAGE = 8
