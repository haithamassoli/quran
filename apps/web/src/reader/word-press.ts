import { type MouseEvent, type PointerEvent, useEffect, useRef } from "react";

/** How long a finger rests on a word before its study opens. */
const HOLD_MS = 450;

/** What a word of a page that is only looked at does with a long press: nothing, the browser's menu included. */
export const noPress = { onContextMenu: (e: MouseEvent) => e.preventDefault() };

/**
 * The presses of a word, on the drawn page (mushaf.tsx) and in the text mushaf (study/text-mushaf.tsx): a finger that
 * rests on it studies it and a tap shows or hides the bars; a mouse studies it with either button, and so does the
 * keyboard. Returns the handlers of one word, or of an element that holds many: [study] is given what was pressed, and
 * [opens] says of a part that is not a word whether a tap on it does the same (`true`) or shows the bars (`false`).
 * [taken] has the taps of a finger and a mouse that go elsewhere, true for one it took: a word with a line under it
 * opens its similar passages, while a long press, the other button and the keyboard still study it.
 */
export function useWordPress() {
  const timer = useRef(0);
  // The finger's click comes after its long press opened the study: that click is over with it.
  const held = useRef(false);
  // A mouse on a tablet is no finger, whatever the device's own pointer is.
  const mouse = useRef(false);
  useEffect(() => () => clearTimeout(timer.current), []);
  const release = () => clearTimeout(timer.current);
  return (
    study: (target: Element) => void,
    toggle?: () => void,
    opens?: (target: Element) => boolean | undefined,
    taken?: (target: Element) => boolean,
  ) => ({
    onPointerDown: (e: PointerEvent) => {
      release();
      held.current = false;
      mouse.current = e.pointerType === "mouse";
      // A second finger makes it a pinch, not a long press.
      if (e.pointerType === "mouse" || !e.isPrimary) return;
      const target = e.target as Element;
      timer.current = window.setTimeout(() => {
        held.current = true;
        study(target);
      }, HOLD_MS);
    },
    onPointerCancel: release,
    onPointerMove: (e: PointerEvent) => {
      if (Math.abs(e.movementX) + Math.abs(e.movementY) > 3) release();
    },
    onPointerUp: release,
    onContextMenu: (e: MouseEvent) => {
      e.preventDefault();
      if (!held.current) study(e.target as Element);
    },
    onClick: (e: MouseEvent) => {
      if (held.current) return;
      const target = e.target as Element;
      if (e.detail > 0 && taken?.(target)) return;
      const clicked = e.detail === 0 || mouse.current || matchMedia("(pointer:fine)").matches;
      if (opens?.(target) ?? clicked) study(target);
      else toggle?.();
    },
  });
}
