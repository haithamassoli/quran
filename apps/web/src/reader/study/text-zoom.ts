/**
 * The arithmetic of the text size a pinch sets (native `designsystem/TextZoom.kt`), apart from the DOM so it can be
 * tested. Laying a long tafsir out again on every frame of a pinch would stutter, so the text is laid out in
 * [textSteps] only and drawn a little larger or smaller between two of them (the preview, at most half a step past
 * either end). A step is taken only once the fingers are clearly nearer to it ([steppedFrom]), so fingers resting
 * between two sizes do not lay the text out again and again.
 */

/** The sizes text is laid out in, from 80 % to 250 %, as on Android and iOS and in «العرض». */
export const textSteps = [0.8, 0.9, 1, 1.1, 1.25, 1.4, 1.6, 1.8, 2, 2.25, 2.5];

const smallest = textSteps[0] ?? 0.8;
const largest = textSteps[textSteps.length - 1] ?? 2.5;

// Half a step past the ends: the text gives a little, then springs back.
const halfStep = 1.05;
// About a tenth of a step in ratio.
const hysteresis = 0.012;

const distance = (a: number, b: number) => Math.abs(Math.log(a / b));

/** The step nearest [scale], the way sizes are seen: by their ratio. */
export function nearestStep(scale: number) {
  return textSteps.reduce((best, step) =>
    distance(scale, step) < distance(scale, best) ? step : best,
  );
}

/**
 * The step for [target] while the text is laid out in [current]: the nearest one, but only once [target] is clearly
 * nearer to it than to [current].
 */
export function steppedFrom(current: number, target: number) {
  const nearest = nearestStep(target);
  if (nearest === current) return current;
  return distance(target, nearest) + hysteresis < distance(target, current) ? nearest : current;
}

/** Where the fingers may take the size: a little past the smallest and the largest step. */
export function holdTarget(target: number) {
  return Math.min(largest * halfStep, Math.max(smallest / halfStep, target));
}

/** One step larger ([by] 1) or smaller (-1) than [scale]; `undefined` past the ends. */
export function stepFrom(scale: number, by: 1 | -1) {
  return textSteps[textSteps.indexOf(nearestStep(scale)) + by];
}

/**
 * How much one Ctrl + wheel event zooms. A trackpad's pinch arrives as many small deltas, which zoom as the fingers
 * do; a mouse wheel's notch is a hundred pixels or three lines, held to about one step so that a notch is a step.
 */
export function wheelZoom(deltaY: number, deltaMode: number) {
  const pixels = deltaMode === 1 ? deltaY * 33 : deltaMode === 2 ? deltaY * 800 : deltaY;
  return Math.exp(-Math.max(-11, Math.min(11, pixels)) / 100);
}
