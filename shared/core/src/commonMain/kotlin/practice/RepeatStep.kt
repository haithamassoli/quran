package com.haithamassoli.aywabayan.core.practice

private const val MAX_REPETITIONS = 20

data class RepeatStep(
    val ayah: Int,
    val repetition: Int,
    val round: Int,
    val visibleFraction: Double,
)

/** Derive one item at a time, including how many times this particular ayah has already been heard. */
fun repeatStep(
    from: Int,
    to: Int,
    each: Int,
    rounds: Int,
    index: Int,
): RepeatStep? {
    require(from in 1..to && each in 1..MAX_REPETITIONS && rounds in 1..MAX_REPETITIONS)
    val length = to - from + 1
    if (index < 0 || index / each / length >= rounds) return null
    val round = index / each / length
    val repetition = index % each
    val progress = (round * each + repetition).toDouble() / (rounds * each - 1).coerceAtLeast(1)
    return RepeatStep(from + index / each % length, repetition + 1, round + 1, 1.0 - progress)
}
