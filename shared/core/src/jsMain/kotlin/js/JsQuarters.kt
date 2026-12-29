@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.wird.Quarters

/** How many quarters of a hizb pages [first] to [last] have. */
@JsExport
fun quartersWithin(
    first: Int,
    last: Int,
): Int = Quarters.within(first..last)
