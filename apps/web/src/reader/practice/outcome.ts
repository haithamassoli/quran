/**
 * What a review says of the take before anything else, as native `reader/TakeOutcome.kt` does. `slips`: no note on a
 * word, but the reader went on in the twin of a place, so not all went well. `noneLeft`: they said of every note that
 * it is none, which is not `clean`, for something was noted. `pending`: no note stands, and whether similar places were
 * mixed is not known yet.
 */
export type Outcome = "notes" | "slips" | "noneLeft" | "unheard" | "pending" | "clean";

/**
 * @param notes the notes that still stand.
 * @param noted something was noted, whatever the reader dismissed since.
 * @param slips `undefined` until they are known.
 */
export function outcomeOf(
  notes: number,
  noted: boolean,
  slips: number | undefined,
  heard: boolean,
): Outcome {
  if (notes) return "notes";
  if (!noted && !heard) return "unheard";
  if (slips === undefined) return "pending";
  if (slips) return "slips";
  return noted ? "noneLeft" : "clean";
}
