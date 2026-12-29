import type { HifzBook } from "@/lib/quran";
import type { Plan, Scope, Target } from "./model";

export interface Bounds {
  of: "surah" | "juz" | "pages";
  from: number;
  to: number;
}

/** A surah can share its first and last pages with others. Keep the range in the unit it was chosen in. */
export function scopeOf({ of, from, to }: Bounds): Scope {
  const scope: Scope = { surahs: [], juzs: [], pages: [], units: [], ayahs: [] };
  if (of === "pages") scope.pages = [{ first: from, last: to }];
  else
    scope[of === "juz" ? "juzs" : "surahs"] = Array.from(
      { length: to - from + 1 },
      (_, i) => from + i,
    );
  return scope;
}

export function boundsOf({ juzs, surahs, pages }: Scope): Bounds {
  const [range] = pages;
  if (range) return { of: "pages", from: range.first, to: range.last };
  const numbers = juzs.length ? juzs : surahs;
  return {
    of: juzs.length ? "juz" : "surah",
    from: Math.min(...numbers),
    to: Math.max(...numbers),
  };
}

/** The amount needed by a date depends on the draft weekdays, even before a first plan has been saved. */
export function planFor(
  book: HifzBook,
  today: number,
  target: Target,
  lines: number,
  weekdays: number[],
  paused: boolean,
): Plan | null {
  const plan: Plan = {
    ...JSON.parse(book.aimedPlan(JSON.stringify(target), lines)),
    weekdays,
    paused,
  };
  return target.by === null
    ? plan
    : JSON.parse(book.planInTime(JSON.stringify(plan), today) ?? "null");
}
