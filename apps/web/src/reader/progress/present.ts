import { hasHifz, hifzKey } from "../hifz/present";
import { practiceKey } from "../practice/present";
import { subscribeTo } from "../stored";
import { hasWird, wirdKey } from "../wird/present";

/**
 * Whether the card may have something to show, without the Kotlin core and Zod that it brings: a record, or the pages
 * recited before «حفظي» had one, which it begins with (hifz/store.ts). The card itself then knows for sure.
 */
export function mayHaveProgress() {
  if (hasWird() || hasHifz()) return true;
  try {
    const { pages } = JSON.parse(localStorage.getItem(practiceKey) ?? "{}");
    return Object.keys(pages ?? {}).length > 0;
  } catch {
    // Storage is blocked, or no text of ours.
    return false;
  }
}

/** Calls back when what [mayHaveProgress] asks for may have changed, in this tab or another one. */
export function subscribeProgress(notify: () => void) {
  const stops = [wirdKey, hifzKey, practiceKey].map((key) => subscribeTo(key)(notify));
  return () => {
    for (const stop of stops) stop();
  };
}
