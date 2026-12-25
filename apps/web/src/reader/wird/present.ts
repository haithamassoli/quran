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

/** Calls [notify] when this tab or another one changes the record. */
export function subscribeWird(notify: () => void) {
  function sync(event: StorageEvent) {
    if (event.key === null || event.key === wirdKey) notify();
  }
  window.addEventListener("storage", sync);
  window.addEventListener(wirdKey, notify);
  return () => {
    window.removeEventListener("storage", sync);
    window.removeEventListener(wirdKey, notify);
  };
}
