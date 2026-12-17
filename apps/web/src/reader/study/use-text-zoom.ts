import { type RefObject, useEffect, useLayoutEffect, useRef } from "react";
import { holdTarget, stepFrom, steppedFrom, wheelZoom } from "./text-zoom";

/**
 * Sizes the text of a text page with two fingers, a trackpad pinch or Ctrl/⌘ and the wheel, as the native
 * `pinchToZoomText` does: the text is laid out again at each step ([steppedFrom]) and drawn larger or smaller between
 * two steps (a CSS transform around the fingers on [content]), and the line under the fingers or the cursor stays
 * where it is: before each step the hook notes the row under them (`[data-zoom-anchor]`) and how far down it they
 * are, and once the new size is laid out it scrolls that point back under them. + and − step it while the text has
 * the focus; Ctrl/⌘ with + and − are left to the browser's own zoom.
 *
 * Touch events rather than pointer events: a browser that starts to pan cancels the pointers, while a touch move
 * can still be refused, so two fingers never scroll the text, zoom the page or, once lifted, reach the reader's
 * swipe that turns the page (the hook stops their `touchend` before React's root listener sees it).
 *
 * @param content the element that holds the rows and is drawn larger between steps; its parent clips it.
 * @param scale the size the text is laid out in.
 * @param onScale a step was reached; the reader stores it and lays the text out in it. Without it nothing zooms.
 * @param onResized once a gesture or a key changed the size, so the tip that teaches it can go.
 * @param layout changes when the content moves to another scroller (one pane or two), to listen there.
 */
export function useTextZoom({
  content,
  scale,
  onScale,
  onResized,
  layout,
}: {
  content: RefObject<HTMLElement | null>;
  scale: number;
  onScale?: (next: number) => void;
  onResized?: () => void;
  layout?: unknown;
}) {
  // Everything a gesture changes lives in refs: a frame of a pinch must not render anything.
  const latest = useRef({ onScale, onResized });
  // The size the gesture has asked the reader for, and the size the text is drawn in now: they differ from a step
  // until the reader lays the text out in it.
  const laidOut = useRef(scale);
  const drawn = useRef(scale);
  const gesture = useRef<{ target: number; x: number; y: number } | null>(null);
  const anchor = useRef<{ row: Element; fraction: number; y: number } | null>(null);
  useLayoutEffect(() => {
    latest.current = { onScale, onResized };
  });

  // A new size is laid out: the noted point goes back under the fingers, then the preview around them again. A size
  // set elsewhere (the display sheet) is taken as it is, unless a gesture has the text.
  // biome-ignore lint/correctness/useExhaustiveDependencies: runs once per new size, which is what it restores.
  useLayoutEffect(() => {
    drawn.current = scale;
    if (!gesture.current) laidOut.current = scale;
    const element = content.current;
    const noted = anchor.current;
    anchor.current = null;
    if (!element) return;
    if (noted?.row.isConnected) {
      const scroller = scrollerOf(element);
      element.style.transform = "";
      const box = noted.row.getBoundingClientRect();
      const drift = box.top + noted.fraction * box.height - noted.y;
      if (scroller && Math.abs(drift) >= 1) scroller.scrollTop += drift;
    }
    preview();
  }, [scale]);

  /** Draws the text at the size the gesture asks for, around its point, between the steps. */
  function preview() {
    const element = content.current;
    const now = gesture.current;
    if (!element || !now) return;
    const ratio = now.target / drawn.current;
    const frame = element.parentElement?.getBoundingClientRect();
    if (!frame) return;
    element.style.transition = "none";
    element.style.transformOrigin = `${now.x - frame.left}px ${now.y - frame.top}px`;
    element.style.transform = Math.abs(ratio - 1) < 0.001 ? "" : `scale(${ratio})`;
  }

  /** Lays the text out in [next], keeping the row under [y] in place. */
  function step(next: number, y: number) {
    const element = content.current;
    const { onScale: save } = latest.current;
    if (!element || !save || next === laidOut.current) return;
    element.style.transform = "";
    const row = rowAt(element, y);
    if (row) {
      const box = row.getBoundingClientRect();
      anchor.current = { row, fraction: (y - box.top) / Math.max(1, box.height), y };
    }
    laidOut.current = next;
    save(next);
  }

  function begin(x: number, y: number) {
    // A step the reader never laid out (it kept the size) must not move the text later.
    anchor.current = null;
    gesture.current = { target: laidOut.current, x, y };
  }
  function zoom(by: number, x: number, y: number) {
    const now = gesture.current;
    if (!now) return;
    now.x = x;
    now.y = y;
    now.target = holdTarget(now.target * by);
    const next = steppedFrom(laidOut.current, now.target);
    if (next !== laidOut.current) step(next, y);
    preview();
  }
  /** The fingers lifted: the drawing springs back to the step the text reached. */
  function end() {
    const element = content.current;
    if (!gesture.current) return;
    gesture.current = null;
    latest.current.onResized?.();
    if (!element) return;
    const still = matchMedia("(prefers-reduced-motion: reduce)").matches;
    element.style.transition = still ? "none" : "transform 0.3s var(--spatial)";
    element.style.transform = "";
  }

  // biome-ignore lint/correctness/useExhaustiveDependencies: the handlers read refs; `layout` moves the listeners.
  useEffect(() => {
    const element = content.current;
    const scroller = element && scrollerOf(element);
    if (!element || !scroller) return;
    const area = scroller;
    let pinch: { span: number; started: boolean } | null = null;
    // A gesture had two fingers down: none of its touches may reach the reader's swipe.
    let twoFingers = false;
    let wheelTimer = 0;

    const centre = (touches: TouchList) => {
      const a = touches[0];
      const b = touches[1];
      if (!a || !b) return null;
      return {
        x: (a.clientX + b.clientX) / 2,
        y: (a.clientY + b.clientY) / 2,
        span: Math.hypot(a.clientX - b.clientX, a.clientY - b.clientY),
      };
    };
    function touchStart(event: TouchEvent) {
      if (event.touches.length < 2 || !latest.current.onScale) return;
      twoFingers = true;
      const at = centre(event.touches);
      if (at && !pinch) pinch = { span: at.span, started: false };
    }
    function touchMove(event: TouchEvent) {
      if (event.touches.length < 2 || !pinch) return;
      if (event.cancelable) event.preventDefault();
      const at = centre(event.touches);
      if (!at || at.span <= 0) return;
      if (!pinch.started) {
        // Two fingers resting on the text are not a pinch until their span changes.
        if (Math.abs(at.span - pinch.span) < 8) return;
        pinch.started = true;
        begin(at.x, at.y);
      }
      zoom(at.span / pinch.span, at.x, at.y);
      pinch.span = at.span;
    }
    function touchEnd(event: TouchEvent) {
      if (!twoFingers) return;
      event.stopPropagation();
      if (event.touches.length < 2 && pinch) {
        if (pinch.started) end();
        pinch = null;
      }
      if (!event.touches.length) twoFingers = false;
    }
    function wheel(event: WheelEvent) {
      if (!(event.ctrlKey || event.metaKey) || !latest.current.onScale) return;
      // A trackpad pinch and Ctrl + wheel would otherwise zoom the whole page.
      event.preventDefault();
      if (!gesture.current) begin(event.clientX, event.clientY);
      zoom(wheelZoom(event.deltaY, event.deltaMode), event.clientX, event.clientY);
      clearTimeout(wheelTimer);
      wheelTimer = window.setTimeout(end, 220);
    }
    // Safari on a Mac reports a trackpad pinch as gesture events with a running scale, not as wheel events.
    let gestureScale = 1;
    function gestureStart(event: Event) {
      event.preventDefault();
      if (twoFingers || !latest.current.onScale) return;
      const { clientX, clientY } = event as GestureLike;
      gestureScale = 1;
      begin(clientX, clientY);
    }
    function gestureChange(event: Event) {
      event.preventDefault();
      if (twoFingers) return;
      const { scale: running, clientX, clientY } = event as GestureLike;
      if (!running) return;
      zoom(running / gestureScale, clientX, clientY);
      gestureScale = running;
    }
    function gestureEnd(event: Event) {
      event.preventDefault();
      if (!twoFingers) end();
    }

    // + and − while the text has the focus. Ctrl/⌘ with them stays the browser's zoom, which a reader may rely on.
    function key(event: KeyboardEvent) {
      if (event.ctrlKey || event.metaKey || event.altKey) return;
      if (event.target instanceof HTMLInputElement || event.target instanceof HTMLTextAreaElement)
        return;
      const by = event.key === "+" || event.key === "=" ? 1 : event.key === "-" ? -1 : 0;
      if (by && stepBy(by)) event.preventDefault();
    }

    const active = { passive: false } as const;
    area.addEventListener("keydown", key);
    area.addEventListener("touchstart", touchStart, active);
    area.addEventListener("touchmove", touchMove, active);
    area.addEventListener("touchend", touchEnd);
    area.addEventListener("touchcancel", touchEnd);
    area.addEventListener("wheel", wheel, active);
    area.addEventListener("gesturestart", gestureStart, active);
    area.addEventListener("gesturechange", gestureChange, active);
    area.addEventListener("gestureend", gestureEnd, active);
    return () => {
      clearTimeout(wheelTimer);
      area.removeEventListener("keydown", key);
      area.removeEventListener("touchstart", touchStart);
      area.removeEventListener("touchmove", touchMove);
      area.removeEventListener("touchend", touchEnd);
      area.removeEventListener("touchcancel", touchEnd);
      area.removeEventListener("wheel", wheel);
      area.removeEventListener("gesturestart", gestureStart);
      area.removeEventListener("gesturechange", gestureChange);
      area.removeEventListener("gestureend", gestureEnd);
      gesture.current = null;
    };
  }, [layout]);

  /**
   * One step larger or smaller, from a key or a button: the row in the middle of the text stays in place.
   * `false` when the size is already at that end, or nothing stores it.
   */
  function stepBy(by: 1 | -1) {
    const element = content.current;
    const next = stepFrom(laidOut.current, by);
    if (!element || next === undefined || !latest.current.onScale) return false;
    const scroller = scrollerOf(element);
    const frame = scroller?.getBoundingClientRect();
    step(next, frame ? frame.top + frame.height / 2 : 0);
    latest.current.onResized?.();
    return true;
  }

  return { stepBy };
}

/** The parts of Safari's `GestureEvent` the trackpad pinch reads. */
interface GestureLike extends Event {
  scale: number;
  clientX: number;
  clientY: number;
}

/** The nearest element that scrolls [element] vertically: the reader's text area, or a pane of two. */
function scrollerOf(element: HTMLElement) {
  for (let node = element.parentElement; node; node = node.parentElement) {
    const { overflowY } = getComputedStyle(node);
    if (overflowY === "auto" || overflowY === "scroll") return node;
  }
  return null;
}

/** The row of [content] at the height [y] of the window, or the nearest one above it. */
function rowAt(content: HTMLElement, y: number) {
  let found: Element | null = null;
  for (const row of content.querySelectorAll("[data-zoom-anchor]")) {
    const box = row.getBoundingClientRect();
    if (box.bottom <= y) found = row;
    else return box.top <= y ? row : (found ?? row);
  }
  return found;
}
