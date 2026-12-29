import { type RefObject, useEffect, useEffectEvent, useRef } from "react";
import type { TextLink } from "../listening/follow";
import { watchFingers } from "./fingers";

// Less of an ayah than this, about a line, is only its edge.
const LINE_PX = 40;

const areaOf = (panes: boolean) => (panes ? ".text-pane" : ".reader-text");

/** The part of [scroller] that no bar covers: its padding is the room they take. */
function clear(scroller: HTMLElement) {
  const box = scroller.getBoundingClientRect();
  const { paddingTop, paddingBottom } = getComputedStyle(scroller);
  return {
    top: box.top + (Number.parseFloat(paddingTop) || 0),
    bottom: box.bottom - (Number.parseFloat(paddingBottom) || 0),
  };
}

const rowOf = (key: number) =>
  document.querySelector<HTMLElement>(`.text-mushaf .text-ayah[data-row="${key}"]`);

/** Whether the text mushaf has ayah [key] in the window, clear of the bars: a line of it at least. */
function sees(key: number) {
  const row = rowOf(key);
  const scroller = row?.closest<HTMLElement>(".text-pane, .reader-text");
  if (!row || !scroller) return false;
  const area = clear(scroller);
  const { top, bottom, height } = row.getBoundingClientRect();
  return Math.min(bottom, area.bottom) - Math.max(top, area.top) >= Math.min(LINE_PX, height);
}

/** What the text mushaf has of an ayah, for the one who decides (listening/lead.ts). */
export const textSight = { sees, holds: (key: number) => rowOf(key) !== null };

export interface Recited extends TextLink {
  /** The ayah being recited in «استماع», `surah * 1000 + ayah`. */
  ayah?: number;
}

// The text is at rest once nothing has moved it for this long.
const REST_MS = 150;
const scrollKeys = /^( |Arrow(Up|Down)|Page(Up|Down)|Home|End)$/;

/**
 * Takes the text mushaf to the ayah the recitation names (native `study/tafsir/FollowedWord.kt`), unless it is whole in
 * the window already, and tells when the reader's hand has the text, when it has come to rest and when a change of
 * [rows] has brought others. Whether the text goes anywhere is decided in listening/lead.ts.
 *
 * [aim] is told the page of the ayah before the text goes to it (text-column.tsx).
 */
export function useRecitedInView(
  root: RefObject<HTMLElement | null>,
  { ayah, tell, reveal }: Recited,
  panes: boolean,
  rows: unknown,
  aim?: (page: number) => void,
) {
  // Just drawn, the text opens at the ayah; from then on it glides there.
  const drawn = useRef(false);
  const opened = useRef(false);
  // The text is on its way to the ayah, by itself.
  const gliding = useRef(false);
  const say = useEffectEvent(tell);
  /** True when it stopped a glide instead of beginning one. */
  const go = useEffectEvent((key: number): boolean => {
    const row = rowOf(key);
    const scroller = row?.closest<HTMLElement>(areaOf(panes));
    if (!row || !scroller) return false;
    const area = clear(scroller);
    const { top, bottom, height } = row.getBoundingClientRect();
    const window = area.bottom - area.top;
    // In the middle, or its beginning under the line above when it is too long.
    const to = Math.min(
      scroller.scrollTop + top - area.top - Math.max((window - height) / 2, window / 8),
      scroller.scrollHeight - scroller.clientHeight,
    );
    const whole = top >= area.top && bottom <= area.bottom;
    const stays = whole || Math.abs(Math.max(0, to) - scroller.scrollTop) < 1;
    // Nothing will scroll, and so come to rest.
    if (stays && !gliding.current) {
      say({ type: "rested" });
      return false;
    }
    aim?.(Number(row.closest<HTMLElement>("[data-page]")?.dataset.page));
    if (stays) {
      // Still on its way to the ayah before, the text would leave this one behind.
      scroller.scrollTo({ top: scroller.scrollTop, behavior: "instant" });
      return true;
    }
    gliding.current = true;
    scroller.scrollTo({
      top: to,
      behavior:
        opened.current && !matchMedia("(prefers-reduced-motion: reduce)").matches
          ? "smooth"
          : "instant",
    });
    return false;
  });

  const recites = ayah !== undefined;
  useEffect(() => {
    const scroller = root.current?.closest<HTMLElement>(areaOf(panes));
    if (!scroller || !recites) return;
    const watch = new AbortController();
    const passive = { passive: true, signal: watch.signal };
    let timer = 0;
    let touching = false;
    const restSoon = () => {
      clearTimeout(timer);
      if (touching) return;
      timer = window.setTimeout(() => {
        gliding.current = false;
        say({ type: "rested" });
      }, REST_MS);
    };
    /** The reader has the text from here on, also where nothing scrolls: it is let go of soon after. */
    const taken = (chose = false) => {
      gliding.current = false;
      say({ type: "took", chose });
      restSoon();
    };
    scroller.addEventListener("scroll", () => (gliding.current ? restSoon() : taken()), passive);
    // "glide" is sent by the reader's keys (reader.tsx).
    for (const type of ["wheel", "pointerdown", "glide"])
      scroller.addEventListener(type, () => taken(), passive);
    // Sent for an ayah chosen on the page beside the text, before the text goes to it (text-page.tsx).
    scroller.addEventListener("chosen", () => taken(true), passive);
    scroller.addEventListener("keydown", (e) => scrollKeys.test(e.key) && taken(), passive);
    watchFingers(scroller, watch.signal, (now) => {
      touching = now;
      if (now) taken();
      else restSoon();
    });
    reveal.current = (key) => {
      // The end of the glide before is not the end of this one.
      clearTimeout(timer);
      // A glide that was stopped may send no more scrolls to end with.
      if (go(key)) restSoon();
    };
    return () => {
      clearTimeout(timer);
      watch.abort();
      gliding.current = false;
      reveal.current = undefined;
      say({ type: "gone" });
    };
  }, [root, panes, recites, reveal]);

  // Once the column has put the line being read back in its place, which a scroll begun before would lose.
  // biome-ignore lint/correctness/useExhaustiveDependencies: the rows may be here now.
  useEffect(() => {
    if (drawn.current) return queueMicrotask(() => say({ type: "rows", anew: false }));
    drawn.current = true;
    say({ type: "rows", anew: true });
    requestAnimationFrame(() => {
      opened.current = true;
    });
  }, [rows]);
}
