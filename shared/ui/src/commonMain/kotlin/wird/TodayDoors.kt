package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.getValue

/** Where «اليوم» leads, and what it changes. */
internal class TodayDoors(
    val doors: WirdDoors,
    val open: (WirdSheet) -> Unit,
    /** Shows another day of the week in it. */
    val choose: (Int) -> Unit,
    /** Lays today out over the prayers, or as a list again. */
    val layOut: (byPrayer: Boolean) -> Unit,
)
