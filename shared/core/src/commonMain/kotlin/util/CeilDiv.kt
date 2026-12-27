package com.haithamassoli.aywabayan.core.util

/** How many parts of [b] hold [a]: 7 pages at 3 a day take 3 days. */
internal fun ceilDiv(
    a: Int,
    b: Int,
): Int = (a + b - 1) / b
