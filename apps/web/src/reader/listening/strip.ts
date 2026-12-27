import { type KeyboardEvent, useLayoutEffect, useRef } from "react";

const reducedMotion = () => matchMedia("(prefers-reduced-motion: reduce)").matches;

/**
 * A row of options that scrolls sideways under a fixed middle, for the surah dial and the selected recitations: the
 * one heard is brought to the middle and followed when the recitation moves on, and browsing the row changes nothing
 * until an option is pressed. The arrows browse too (left is the next one, as the page reads).
 *
 * [current] is the place of the one heard among the children of the element given `ref`.
 */
export function useStrip(current: number) {
  const ref = useRef<HTMLDivElement>(null);
  const placed = useRef(false);
  useLayoutEffect(() => {
    const el = ref.current;
    if (!el) return;
    const center = (smooth: boolean) =>
      el.children[current]?.scrollIntoView({
        block: "nearest",
        inline: "center",
        behavior: smooth ? "smooth" : "instant",
      });
    // The first time in place at once; then moving with the recitation, as the native dial animates.
    center(placed.current && !reducedMotion());
    placed.current = true;
    const observer = new ResizeObserver(() => center(false));
    observer.observe(el);
    // On a desktop mouse, use the vertical wheel to browse the horizontal strip.
    const scroll = (e: WheelEvent) => {
      if (Math.abs(e.deltaX) >= Math.abs(e.deltaY) || e.ctrlKey) return;
      e.preventDefault();
      el.scrollBy({ left: -Math.sign(e.deltaY) * (el.firstElementChild?.clientWidth ?? 0) });
    };
    el.addEventListener("wheel", scroll, { passive: false });
    return () => {
      observer.disconnect();
      el.removeEventListener("wheel", scroll);
    };
  }, [current]);
  const browse = (e: KeyboardEvent<HTMLElement>, index: number) => {
    const options = ref.current?.children;
    if (!options) return;
    const moves: Record<string, number> = {
      ArrowLeft: index + 1,
      ArrowRight: index - 1,
      Home: 0,
      End: options.length - 1,
    };
    const option = options[moves[e.key] ?? -1];
    if (!(option instanceof HTMLElement)) return;
    e.preventDefault();
    option.focus({ preventScroll: true });
    option.scrollIntoView({
      block: "nearest",
      inline: "center",
      behavior: reducedMotion() ? "instant" : "smooth",
    });
  };
  return { ref, browse };
}
