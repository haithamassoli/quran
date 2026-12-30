import { type TouchEvent as ReactTouchEvent, useEffect, useRef } from "react";

/**
 * The touch handler of an area whose content a swipe changes, for what does not follow the finger. The app reads right
 * to left: a swipe to the right brings the next one in from the left ([turn] gets 1), one to the left goes back (-1).
 * A mostly vertical move scrolls and turns nothing, and neither does a swipe that begins on one of the [rows] that
 * scroll sideways themselves, also at the row's end. One that is all in sight has nothing to scroll, and a swipe over it
 * turns.
 */
export function useSwipe(turn: (step: 1 | -1) => void, rows: string) {
  const latest = useRef(turn);
  useEffect(() => {
    latest.current = turn;
  });
  return {
    onTouchStart(e: ReactTouchEvent) {
      const from = e.touches[0];
      const { target } = e;
      // React also hands over the touches of a sheet opened from the area, through its portal.
      if (!(target instanceof Element && e.currentTarget.contains(target))) return;
      const row = target.closest(rows);
      if (!from || e.touches.length > 1 || (row && row.scrollWidth > row.clientWidth)) return;
      const { clientX: x, clientY: y } = from;
      // On what was touched itself: a tafsir is drawn again once it is cut into passages, and the end of a touch on the
      // text of before reaches nothing around it.
      const touch = new AbortController();
      const { signal } = touch;
      const end = (event: Event) => {
        touch.abort();
        const to = event instanceof TouchEvent ? event.changedTouches[0] : undefined;
        if (!to || event.type === "touchcancel") return;
        const dx = to.clientX - x;
        const dy = to.clientY - y;
        if (Math.abs(dx) < 65 || Math.abs(dx) < Math.abs(dy) * 1.5) return;
        // A finger that moved the end of a selection turns nothing.
        if (getSelection()?.isCollapsed === false) return;
        latest.current(dx > 0 ? 1 : -1);
      };
      target.addEventListener("touchend", end, { signal });
      target.addEventListener("touchcancel", end, { signal });
      // A second finger, here or beside it: a pinch, not a swipe.
      window.addEventListener("touchstart", () => touch.abort(), { signal, capture: true });
    },
  };
}
