/**
 * Whether the reader has a record of «حفظي», without the Kotlin core, as wird/present.ts for «وردي». The record has a
 * key of its own, apart from the options of memorization: it is the one thing here a reader cannot make again.
 */
export const hifzKey = "aywabayan.hifz";

export function hasHifz() {
  try {
    return localStorage.getItem(hifzKey) !== null;
  } catch {
    return false;
  }
}
