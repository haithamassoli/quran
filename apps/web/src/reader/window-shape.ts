import { useSyncExternalStore } from "react";

export const railsQuery = "(min-width: 600px), (orientation: landscape) and (max-height: 499.98px)";
const lowQuery = "(max-height: 499.98px)";
export const spreadQuery =
  "(orientation: landscape) and (min-width: 900px) and (min-height: 600px)";
/** A phone on its side, or any window as short: a sheet lays its content out in two halves (reader.css, wird.css). */
export const sidewaysQuery = "(max-height: 479.98px) and (min-width: 560.02px)";

/**
 * The memorization has its controls beside the page rather than under it: a phone on its side, whose height they would
 * take from the page, and any other landscape window with the width for both (reader.css and hifz.css `[data-side]`).
 */
export const besideQuery =
  "(orientation: landscape) and (max-height: 499.98px), (orientation: landscape) and (min-width: 40rem)";

export function useMedia(query: string) {
  return useSyncExternalStore(
    (change) => {
      const list = matchMedia(query);
      list.addEventListener("change", change);
      return () => list.removeEventListener("change", change);
    },
    () => matchMedia(query).matches,
    () => false,
  );
}

/**
 * The shape of the window, for the layouts that follow it (native `designsystem/WindowShape.kt`).
 *
 * - `rails`: at least 600 px wide, or landscape and lower than 500 px (a phone on its side): the bars stand at the
 *   left and right edges as rails.
 * - `low`: lower than 500 px, a phone on its side: the rails keep their tools behind «الأدوات».
 * - `spread`: landscape and at least 900 × 600: reading and tajweed show two facing pages.
 */
export function useWindowShape(): { rails: boolean; low: boolean; spread: boolean } {
  return {
    rails: useMedia(railsQuery),
    low: useMedia(lowQuery),
    spread: useMedia(spreadQuery),
  };
}
