/**
 * How far an ayah number's target reaches on its line of the drawn mushaf (mushaf.tsx). The number is drawn 5% of
 * the page wide, too small to hit with a finger, so in ordinary reading and tajweed a target of its own reaches into
 * the free space beside it, about 48px on a phone, without taking anything from the words: it stops at the nearest
 * word on each side, and halfway to another number on the same line, so that the nearer number wins. Above and below
 * it keeps to its own line. Precedence on the page: the drawn number, then the words, then this target, then the
 * bars' toggle. The page data measures from the physical left edge, in fractions of the line's width.
 */
export interface Stretch {
  left: number;
  right: number;
}

/** Half the drawn number's width (`.verse` in reader.css). */
export const markerHalf = 0.025;
/** Half the width the target aims for. */
export const markerReach = 0.065;

/** The target of the number centred at [x] among the [words] and the other numbers ([markers], their centres). */
export function markerTarget(
  x: number,
  words: readonly Stretch[],
  markers: readonly number[],
  reach = markerReach,
): Stretch {
  let left = x - reach;
  let right = x + reach;
  for (const word of words) {
    if ((word.left + word.right) / 2 <= x) left = Math.max(left, word.right);
    else right = Math.min(right, word.left);
  }
  for (const other of markers) {
    if (other < x) left = Math.max(left, (x + other) / 2);
    else if (other > x) right = Math.min(right, (x + other) / 2);
  }
  // The drawn number is always part of its target, whatever is close to it.
  return {
    left: Math.max(0, Math.min(left, x - markerHalf)),
    right: Math.min(1, Math.max(right, x + markerHalf)),
  };
}
