/**
 * What the reader asks to open while its code may still be on its way (parts.tsx). It opens once the code is here, and
 * until then the page, and whatever is open over it, stays as it is and in use: a later wish drops the one before it, and
 * so do a sheet that opens, closes or steps back meanwhile (sheet.tsx) and the page it was about leaving the window. A
 * line along the top of the window shows that the tap was heard, and a notice that the code did not come.
 */
import { useEffect, useRef, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { notify, readInSheet } from "./notice";
import { offerUpdate } from "./outdated";
import { within } from "./prepare";
import type { split } from "./split";

/** Whether something is here, and how to ask for it. */
export type Code = Pick<ReturnType<typeof split<unknown>>, "current" | "ask">;

// What the reader asked for that is still on its way, dropped wishes too: they take their part of the connection. One
// that stalls takes none, and would hold back for good what waits for it.
const asked = new Set<Promise<unknown>>();
const STALLED_MS = 10_000;

/**
 * Settles when nothing the reader asked for is on its way. What they will only probably want waits for that: the fonts
 * of the pages around the first one (pages.tsx) kept a slow connection from the code of the first tap for two seconds.
 */
export async function askedFirst() {
  while (asked.size) await Promise.all(asked);
}

/** What waits to open. If it is about a page: that page, and those it may open over as well. */
let wish: { drop: () => void; pages: number[] } | undefined;

/** Drops what waits to open. */
export function forget() {
  wish?.drop();
  wish = undefined;
}

/** Drops what waits to open once the reader has scrolled or turned the page it is about out of the window. */
export function forgetLeft() {
  if (wish?.pages.length && !wish.pages.some(inSight)) forget();
}

/** What waits to open may do so over page [n] too, which has not come by the reader's scrolling. */
export function keepWish(n: number) {
  if (wish?.pages.length) wish.pages.push(n);
}

// Less of a page than this, about a line, is only its edge.
const LINE_PX = 40;

/** Whether page [n] is in the window, in the view that the reader scrolls or turns. */
function inSight(n: number) {
  const views = ":is([data-continuous], .pager, .text-column)";
  const page = document.querySelector(`${views} [data-page="${n}"]`)?.getBoundingClientRect();
  if (!page || page.right <= 0 || page.left >= innerWidth) return false;
  return Math.min(page.bottom, innerHeight) - Math.max(page.top, 0) >= LINE_PX;
}

export function useOpening() {
  const t = useFirstTranslations("Reader");
  // What is waited for, each by its number, the latest last.
  const [waits, setWaits] = useState<number[]>([]);
  const lastWait = useRef(0);
  const live = useRef(true);
  useEffect(() => {
    live.current = true;
    return () => {
      live.current = false;
    };
  }, []);
  /**
   * Shows that [loading] is waited for. Then runs [then] with it, or says that it did not come. Answers how to drop it,
   * after which it does neither.
   */
  function waitFor<T>(loading: Promise<T>, then: (value: T) => void) {
    const turn: Promise<unknown> = within(loading, STALLED_MS)
      .catch(() => {})
      .finally(() => asked.delete(turn));
    asked.add(turn);
    const wait = ++lastWait.current;
    let wanted = true;
    setWaits((all) => [...all, wait]);
    const settle = () => {
      if (!wanted || !live.current) return false;
      wanted = false;
      setWaits((all) => all.filter((other) => other !== wait));
      return true;
    };
    loading.then(
      (value) => {
        if (settle()) then(value);
      },
      async (error) => {
        if (settle() && !(await offerUpdate(error, t))) notify(t("openFailed"));
      },
    );
    return () => void settle();
  }
  /** As [waitFor], for what opens something, about [page] if about one: it is dropped with the wishes ([forget]). */
  function wishFor<T>(loading: Promise<T>, then: (value: T) => void, page?: number) {
    forget();
    wish = { drop: waitFor(loading, then), pages: page === undefined ? [] : [page] };
  }
  return {
    /** The number of the latest that is waited for, 0 when nothing is. */
    waiting: waits.at(-1) ?? 0,
    waitFor,
    wishFor,
    /**
     * Runs [then], which is about [page] if about one, once the code of [part] is here. When it is here already, at once
     * and in the tap itself: an iPhone shows its keyboard for a field that takes the focus there, and not a moment later.
     */
    whenHere(part: Code | undefined, then: () => void, page?: number) {
      if (part && !part.current()) return wishFor(part.ask(), then, page);
      forget();
      then();
    },
  };
}

// In the top layer, over the sheet that something was asked for from too; under it in Safari 16, which has no popovers.
const toTop = (line: HTMLElement | null) => line?.showPopover?.();

/**
 * What shows that something is waited for, and has it read out: by the sheet it was asked for from, if by one. Another
 * number in [waiting] tells that something else was asked for, from a sheet opened since the first perhaps.
 */
export function Coming({ waiting }: { waiting: number }) {
  const t = useFirstTranslations("Reader");
  const words = t("coming");
  const said = useRef(0);
  useEffect(() => {
    // Back at an earlier one, which has been said: a notice that the later one did not come may be there by now.
    if (waiting <= said.current) return;
    said.current = waiting;
    const region = readInSheet(words);
    return () => {
      // A notice may have taken their place.
      if (region?.textContent === words) region.textContent = "";
    };
  }, [waiting, words]);
  return (
    <>
      {/* Mounted before it has words: a screen reader may stay silent about a region that comes with them. */}
      <p role="status" className="sr-only">
        {waiting > 0 && words}
      </p>
      {waiting > 0 && <div ref={toTop} popover="manual" aria-hidden="true" className="coming" />}
    </>
  );
}
