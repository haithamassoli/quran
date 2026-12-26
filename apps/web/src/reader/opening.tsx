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
    loading.then(
      (value) => {
        if (!live.current) return;
        setWaiting((count) => count - 1);
        if (wanted()) then(value);
      },
      () => {
        if (!live.current) return;
        setWaiting((count) => count - 1);
        if (wanted()) notify(t("openFailed"));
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

/** The line at the top of the window, in the top layer: over the sheet that something was asked for from too. */
export function Coming() {
  const t = useFirstTranslations("Reader");
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => ref.current?.showPopover(), []);
  return (
    <div ref={ref} popover="manual" role="status" className="coming">
      <span className="sr-only">{t("coming")}</span>
    </div>
  );
}
