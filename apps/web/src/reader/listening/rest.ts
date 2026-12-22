/**
 * The listening screen at rest (native `ListeningRest.kt`): a while after the reader last touched it only the ayah
 * and the scene behind it are left, the ayah in the middle of the screen, and the next touch, pointer move or key brings the header and the controls back.
 * The press that wakes the screen does nothing else: a finger looking for the controls must not pause the recitation
 * by landing on a button it could not see.
 */
import { type RefObject, useEffect, useState } from "react";
import { pointerDown } from "../pointers";

const quiet = 8000;

/**
 * Keeps the way from the ayah's stage to the middle of the screen on the stage as --to-middle, which listening.css
 * moves it by while the screen rests. Offsets do not count that move, so the way stays the same while it is on it.
 */
export function useWayToMiddle(stage: RefObject<HTMLElement | null>): void {
  useEffect(() => {
    const moved = stage.current;
    const screen = moved?.parentElement;
    if (!moved || !screen) return;
    const measure = () => {
      const x = (screen.clientWidth - moved.offsetWidth) / 2 - moved.offsetLeft;
      const y = (screen.clientHeight - moved.offsetHeight) / 2 - moved.offsetTop;
      // At once: a window turned while the screen rests must not send the ayah on another slow journey, which would
      // start from outside the window.
      moved.style.setProperty("--to-middle", `${x}px ${y}px`);
      for (const journey of moved.getAnimations()) journey.finish();
    };
    const observer = new ResizeObserver(measure);
    observer.observe(moved);
    observer.observe(screen);
    return () => observer.disconnect();
  }, [stage]);
}

/** Whether [screen] rests. It does so only while it [mayRest]: a pause, an error or an open sheet needs the controls. */
export function useRest(mayRest: boolean, screen: RefObject<HTMLElement | null>): boolean {
  const [resting, setResting] = useState(false);
  useEffect(() => {
    if (!mayRest) return;
    let asleep = false;
    let waking = false;
    let timer = 0;
    const wake = () => {
      if (asleep) setResting(false);
      asleep = false;
      clearTimeout(timer);
      timer = window.setTimeout(rest, quiet);
    };
    const rest = () => {
      // A finger holding a control, or the keyboard's focus on one, keeps it in sight.
      if (pointerDown() || screen.current?.querySelector(":focus-visible")) return wake();
      asleep = true;
      setResting(true);
    };
    const press = () => {
      waking = asleep;
      wake();
    };
    const key = () => {
      waking = false;
      wake();
    };
    // By the time a finger's click comes the controls are back under it.
    const click = (e: MouseEvent) => {
      if (!waking) return;
      waking = false;
      e.preventDefault();
      e.stopPropagation();
    };
    const listeners = new AbortController();
    const options = { capture: true, passive: true, signal: listeners.signal };
    window.addEventListener("pointerdown", press, options);
    window.addEventListener("keydown", key, options);
    window.addEventListener("click", click, { capture: true, signal: listeners.signal });
    for (const type of ["pointermove", "pointerup", "pointercancel", "wheel", "focusin"])
      window.addEventListener(type, wake, options);
    wake();
    return () => {
      listeners.abort();
      clearTimeout(timer);
      setResting(false);
    };
  }, [mayRest, screen]);
  return resting;
}
