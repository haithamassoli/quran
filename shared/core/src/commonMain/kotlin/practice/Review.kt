package com.haithamassoli.aywabayan.core.practice

/** Voice suggestions need explicit confirmation. Hints and repeated attempts count since last mastery. */
fun weaknessDue(
    peeks: Int,
    retries: Int,
    confirmed: Boolean,
): Boolean = confirmed || peeks >= 2 || retries >= 2
