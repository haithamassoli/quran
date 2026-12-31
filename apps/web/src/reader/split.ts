/**
 * The split points that the reader's first screen may need: the turning pages (pager.tsx) and what the controls show at
 * once in a window with a mouse (chrome-parts.ts). They are asked for before they are drawn ([ask]), and one that has
 * come by then draws in the same frame as the page. A `dynamic` component would leave that frame without it, and React
 * may then hold it back for 300 ms more. A failed load is tried again, less and less often: the page can be read
 * meanwhile (reader.tsx draws it without either), which an error page would take away.
 */
import { useEffect, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { offerUpdate } from "./outdated";

const RETRY_MS = 3000;
const RETRY_AT_MOST_MS = 60_000;

export function split<T>(load: () => Promise<T>) {
  let loaded: T | undefined;
  return {
    current: () => loaded,
    ask: () =>
      load().then((code) => {
        loaded = code;
      }),
  };
}

/** What [part] holds once it is here; asked for while it is [wanted]. */
export function useSplit<T>(part: ReturnType<typeof split<T>>, wanted = true) {
  const t = useFirstTranslations("Reader");
  const [code, set] = useState(part.current);
  useEffect(() => {
    if (code || !wanted) return;
    let current = true;
    let timer: number | undefined;
    let wait = RETRY_MS;
    const ask = () => {
      part.ask().then(
        () => current && set(part.current),
        (error) => {
          if (!current) return;
          void offerUpdate(error, t);
          timer = window.setTimeout(ask, wait);
          wait = Math.min(wait * 2, RETRY_AT_MOST_MS);
        },
      );
    };
    ask();
    return () => {
      current = false;
      clearTimeout(timer);
    };
  }, [part, code, wanted, t]);
  return code;
}
