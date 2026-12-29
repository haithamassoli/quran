import { type MouseEvent, type PointerEvent, useEffect, useRef } from "react";
import { crosses } from "./exercise";

export type Choice = { key: number; box: DOMRect };
interface Handlers {
  peek: (key: number) => void;
  toggleMark: (key: number) => void;
  choose: (choice: Choice) => void;
  compare: (ayah: number) => void;
  toggleAyah: (ayah: number) => void;
  reveal: (keys: number[]) => void;
  /** A tap off the text: the names above the page, its number, a surah's title or the room around the page. */
  away: () => void;
}

interface Stroke {
  id: number;
  point: { x: number; y: number };
  boxes?: { rect: DOMRect; key: number }[];
  hit?: HTMLElement;
  held?: boolean;
  /** A finger that scrolls a page taller than the window: the browser takes it over, and no word shows meanwhile. */
  scrolls?: boolean;
  away: boolean;
}

/**
 * Whether a tap missed the text altogether. One between two words, or on a number the exercise hides, is a missed
 * hint: hidden words must not turn a miss into a surprise.
 */
function offTheText(target: EventTarget, x: number) {
  const row = target instanceof Element ? target.closest(".mushaf-row") : null;
  const boxes = Array.from(row?.querySelectorAll("[data-word],[data-ayah]") ?? [], (el) =>
    el.getBoundingClientRect(),
  );
  return !boxes.length || boxes.every((b) => x < b.left) || boxes.every((b) => x > b.right);
}

export function useGestures({
  peek,
  toggleMark,
  choose,
  compare,
  toggleAyah,
  reveal,
  away,
}: Handlers) {
  const stroke = useRef<Stroke | undefined>(undefined);
  const press = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  const heldAyah = useRef<number | undefined>(undefined);
  const previous = useRef<{ key: number; at: number } | undefined>(undefined);
  useEffect(() => () => clearTimeout(press.current), []);

  function hit(target: EventTarget) {
    return target instanceof Element
      ? (target.closest<HTMLElement>("[data-word],[data-ayah]") ?? undefined)
      : undefined;
  }

  function tap(element?: HTMLElement) {
    const key = Number(element?.dataset.word);
    const ayah = Number(element?.dataset.ayah);
    const last = previous.current;
    const now = performance.now();
    previous.current = undefined;
    if (key) {
      if (last?.key === key && now - last.at < 350) toggleMark(key);
      else {
        peek(key);
        previous.current = { key, at: now };
      }
    } else if (ayah) toggleAyah(ayah);
  }

  function onPointerDown(e: PointerEvent<HTMLDivElement>) {
    if (!e.isPrimary || e.button !== 0) return;
    heldAyah.current = undefined;
    e.currentTarget.setPointerCapture(e.pointerId);
    const element = hit(e.target);
    const start: Stroke = {
      id: e.pointerId,
      point: { x: e.clientX, y: e.clientY },
      hit: element,
      away: !element && offTheText(e.target, e.clientX),
    };
    stroke.current = start;
    if (element?.dataset.word || element?.dataset.ayah) {
      const key = Number(element.dataset.word);
      press.current = setTimeout(() => {
        start.held = true;
        previous.current = undefined;
        if (key) choose({ key, box: element.getBoundingClientRect() });
      }, 500);
    }
  }

  function onPointerMove(e: PointerEvent<HTMLDivElement>) {
    const s = stroke.current;
    if (!s || s.id !== e.pointerId || s.held || s.scrolls) return;
    const point = { x: e.clientX, y: e.clientY };
    if (!s.boxes) {
      if (Math.hypot(point.x - s.point.x, point.y - s.point.y) < 7) return;
      clearTimeout(press.current);
      previous.current = undefined;
      // Up and down it scrolls there, and across it shows the words.
      const { scrollHeight, clientHeight } = e.currentTarget;
      const across = Math.abs(point.x - s.point.x) > Math.abs(point.y - s.point.y);
      if (e.pointerType === "touch" && scrollHeight > clientHeight && !across) {
        s.scrolls = true;
        return;
      }
      // Measure once per drag, including short words between consecutive pointer samples.
      s.boxes = Array.from(e.currentTarget.querySelectorAll<HTMLElement>("[data-word]"), (el) => ({
        key: Number(el.dataset.word),
        rect: el.getBoundingClientRect(),
      }));
    }
    const crossed = s.boxes.filter((b) => crosses(s.point, point, b.rect)).map((b) => b.key);
    if (crossed.length) reveal(crossed);
    s.point = point;
  }

  function cancel(e: PointerEvent<HTMLDivElement>) {
    if (e.pointerId !== stroke.current?.id) return;
    clearTimeout(press.current);
    stroke.current = undefined;
  }

  function onPointerUp(e: PointerEvent<HTMLDivElement>) {
    const s = stroke.current;
    if (s?.id !== e.pointerId) return;
    onPointerMove(e);
    cancel(e);
    // The click after pointerup would light-dismiss a dialog opened during the gesture.
    if (s.held && s.hit?.dataset.ayah) heldAyah.current = Number(s.hit.dataset.ayah);
    else if (!s.boxes && !s.held && !s.scrolls) {
      if (s.away) away();
      else tap(s.hit);
    }
  }

  function onContextMenu(e: MouseEvent<HTMLDivElement>) {
    e.preventDefault();
    const element = hit(e.target);
    if (stroke.current) return;
    if (element?.dataset.ayah) compare(Number(element.dataset.ayah));
    else if (element?.dataset.word) {
      choose({ key: Number(element.dataset.word), box: element.getBoundingClientRect() });
    }
  }

  return {
    onPointerDown,
    onPointerMove,
    onPointerUp,
    onContextMenu,
    onPointerCancel: cancel,
    onLostPointerCapture: cancel,
    onClick: (e: MouseEvent<HTMLDivElement>) => {
      if (heldAyah.current) {
        compare(heldAyah.current);
        heldAyah.current = undefined;
      } else if (e.detail === 0) tap(hit(e.target));
    },
  };
}
