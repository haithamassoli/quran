import { useEffect } from "react";

/**
 * Keeps the screen on while [needed]: nobody touches it during a recitation, or during the download before the first,
 * and a page that the screen hides loses its microphone, which ends both. Where the browser has no such lock the screen
 * dims as always.
 */
export function useAwake(needed: boolean) {
  useEffect(() => {
    if (!needed) return;
    const lock = navigator.wakeLock?.request("screen").catch(() => undefined);
    return () => void lock?.then((held) => held?.release());
  }, [needed]);
}
