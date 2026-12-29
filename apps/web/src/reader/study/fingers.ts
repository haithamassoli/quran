/**
 * Tells [changed] whether a finger that came down in [scroller] is still there, at each that comes or lifts, until
 * [signal]. One beside the scroller does not count, and one whose word was taken from the page is still heard: its end is
 * told to the element it came down on, wherever that is by then.
 */
export function watchFingers(
  scroller: HTMLElement,
  signal: AbortSignal,
  changed: (touching: boolean) => void,
) {
  const fingers = new Set<number>();
  const passive = { passive: true, signal };
  const lifted = (e: Event) => {
    const before = fingers.size;
    for (const { identifier } of (e as TouchEvent).changedTouches) fingers.delete(identifier);
    if (fingers.size < before) changed(fingers.size > 0);
  };
  scroller.addEventListener(
    "touchstart",
    (e) => {
      for (const { identifier } of e.changedTouches) fingers.add(identifier);
      for (const type of ["touchend", "touchcancel"])
        e.target?.addEventListener(type, lifted, passive);
      changed(true);
    },
    passive,
  );
}
