import type { Mode } from "../modes";
import type { Item, Recitation, Run } from "./model";

export interface Step extends Item {
  page: number;
  surah: number;
}

/** Today's portion while it is recited on the pages of the mushaf (session.tsx). */
export interface Portion {
  /** What was left when it began, in the order of the hub; it does not change while it is recited. */
  steps: Step[];
  index: number;
  /** What was done of the day before, for «٤ من ٨». */
  before: number;
  /** What was recorded for each step, so that a second thought corrects it. */
  given: Record<number, Recitation>;
  finished: boolean;
  /** The reader's mode to go back to. */
  mode: Mode;
  /** That mode came with a link: going back to it does not make it the reader's own. */
  lent?: boolean;
}

/** The items left in [runs], from those of [first] on and then the ones before it. */
export function stepsOf(runs: Run[], pageOf: (unit: number) => number, first?: Run): Step[] {
  const from = first ? runs.indexOf(first) : 0;
  return [...runs.slice(from), ...runs.slice(0, from)].flatMap((run) =>
    run.items
      .filter((item) => !item.done)
      .map((item) => ({ ...item, page: pageOf(item.unit), surah: run.surah })),
  );
}

/** [portion] with [recitation] recorded for the step it is at, on to the next one that has none. */
export function advanced(portion: Portion, recitation: Recitation): Portion {
  const given = { ...portion.given, [portion.index]: recitation };
  const next = portion.steps.findIndex((_, i) => !given[i]);
  return next < 0
    ? { ...portion, given, finished: true }
    : { ...portion, given, index: next, finished: false };
}
