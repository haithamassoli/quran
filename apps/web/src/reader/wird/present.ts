import { subscribeTo } from "../stored";

/**
 * Whether the reader has a record of «وردي», without the Kotlin core: the reader loads the counting and the chip in
 * its bar only for one who has (reader.tsx), and the rest of the reader never pays for them.
 */
export const wirdKey = "aywabayan.wird";

export function hasWird() {
  try {
    return localStorage.getItem(wirdKey) !== null;
  } catch {
    return false;
  }
}

/** Calls back when this tab or another one changes the record. */
export const subscribeWird = subscribeTo(wirdKey);
