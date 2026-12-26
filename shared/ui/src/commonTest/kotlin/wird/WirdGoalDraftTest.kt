package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class WirdGoalDraftTest {
    @Test
    fun onlyTheTafsirKeepsItsMinutesThroughAnOpenWird() {
        val week = listOf(10, 10, 10, 10, 10, 40, 0)
        val draft = GoalDraft(WirdUnit.MINUTES, week, each = true)

        fun back(kind: WirdKind) = draft.of(WirdUnit.OPEN, kind).of(WirdUnit.MINUTES, kind)
        assertEquals(draft, back(WirdKind.TAFSIR))
        // An open reading may have been counted in pages before, which are not minutes.
        assertEquals(1, back(WirdKind.READING).amounts.toSet().size)
    }
}
