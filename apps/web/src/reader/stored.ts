/**
 * Calls its listener back when what the browser stores under [key] changes: another tab says so by the storage event,
 * this one by an event of the window with the key's name.
 */
export const subscribeTo = (key: string) => (notify: () => void) => {
  function stored(event: StorageEvent) {
    // No key at all: the whole store was emptied.
    if (event.key === null || event.key === key) notify();
  }
  window.addEventListener("storage", stored);
  window.addEventListener(key, notify);
  return () => {
    window.removeEventListener("storage", stored);
    window.removeEventListener(key, notify);
  };
};
