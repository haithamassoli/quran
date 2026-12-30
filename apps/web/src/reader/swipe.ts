import { type TouchEvent, useRef } from "react";

/**
 * The touch handlers of an area whose content a swipe changes, for what does not follow the finger. The app reads right
 * to left: a swipe to the right brings the next one in from the left ([turn] gets 1), one to the left goes back (-1).
 * A mostly vertical move scrolls and turns nothing, and neither does a swipe that begins on one of the [rows] that
 * scroll sideways themselves, also at the row's end. One that is all in sight has nothing to scroll, and a swipe over it
 * turns.
 */
export function useSwipe(turn: (step: 1 | -1) => void, rows: string) {
  const start = useRef<{ x: number; y: number }>(undefined);
  return {
    onTouchStart(e: TouchEvent) {
      const touch = e.touches[0];
      const { target } = e;
      // React also hands over the touches of a sheet opened from the area, through its portal.
      const own = target instanceof Element && e.currentTarget.contains(target);
      const row = own ? target.closest(rows) : null;
      const scrolls = row !== null && row.scrollWidth > row.clientWidth;
      start.current =
        touch && e.touches.length === 1 && own && !scrolls
          ? { x: touch.clientX, y: touch.clientY }
          : undefined;
    },
    onTouchEnd(e: TouchEvent) {
      const touch = e.changedTouches[0];
      const from = start.current;
      start.current = undefined;
      if (!touch || !from) return;
      const dx = touch.clientX - from.x;
      const dy = touch.clientY - from.y;
      if (Math.abs(dx) < 65 || Math.abs(dx) < Math.abs(dy) * 1.5) return;
      // A finger that moved the end of a selection turns nothing.
      if (getSelection()?.isCollapsed === false) return;
      turn(dx > 0 ? 1 : -1);
    },
  };
}
