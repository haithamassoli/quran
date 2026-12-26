/**
 * What the reader asks to open while its code may still be on its way (parts.tsx). It opens once the code is here, and
 * until then the page, and whatever is open over it, stays as it is and in use: another tap, a turned page or a sheet
 * that closes is a later wish, and the one before it is dropped. A line along the top of the window shows meanwhile that
 * the tap was heard, and a notice that the code did not come.
 */
import { useEffect, useRef, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { notify } from "./notice";
import type { split } from "./split";

/** Whether something is here, and how to ask for it. */
export type Code = Pick<ReturnType<typeof split<unknown>>, "current" | "ask">;

// What the reader asked for that is still on its way, dropped wishes too: they take their part of the connection.
const asked = new Set<Promise<unknown>>();

/**
 * Settles when nothing the reader asked for is on its way. What they will only probably want waits for that: the fonts
 * of the pages around the first one (pages.tsx) kept a slow connection from the code of the first tap for two seconds.
 */
export async function askedFirst() {
  while (asked.size) await Promise.allSettled(asked);
}

export function useOpening() {
  const t = useFirstTranslations("Reader");
  const [waiting, setWaiting] = useState(0);
  const latest = useRef(0);
  const live = useRef(true);
  useEffect(() => {
    live.current = true;
    return () => {
      live.current = false;
    };
  }, []);
  /** Shows that [loading] is waited for. Then runs [then] with it, or says that it did not come, if it is still [wanted]. */
  function waitFor<T>(loading: Promise<T>, wanted: () => boolean, then: (value: T) => void) {
    setWaiting((count) => count + 1);
    asked.add(loading);
    const settled = () => {
      asked.delete(loading);
      if (live.current) setWaiting((count) => count - 1);
      return live.current && wanted();
    };
    loading.then(
      (value) => {
        if (settled()) then(value);
      },
      () => {
        if (settled()) notify(t("openFailed"));
      },
    );
  }
  return {
    waiting: waiting > 0,
    waitFor,
    /**
     * Runs [then] once the code of [part] is here. When it is here already, at once and in the tap itself: an iPhone
     * shows its keyboard for a field that takes the focus there, and not a moment later.
     */
    whenHere(part: Code | undefined, then: () => void) {
      const wish = ++latest.current;
      if (!part || part.current()) then();
      else waitFor(part.ask(), () => wish === latest.current, then);
    },
    /** Drops what waits to open. */
    forget: () => {
      latest.current++;
    },
  };
}

/**
 * The line at the top of the window, in the top layer: over the sheet that something was asked for from too. Safari 16 has
 * no popovers, and shows it under that sheet.
 */
export function Coming() {
  const t = useFirstTranslations("Reader");
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => ref.current?.showPopover?.(), []);
  return (
    <div ref={ref} popover="manual" role="status" className="coming">
      <span className="sr-only">{t("coming")}</span>
    </div>
  );
}
