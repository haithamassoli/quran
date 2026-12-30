import { type MouseEvent, type PointerEvent, useEffect, useRef } from "react";

/** As long as on a word of the mushaf (word-press.ts). */
const HOLD_MS = 450;

/**
 * The presses of a list, for the element that holds its rows: a tap, a click or Enter calls [press] with what was
 * pressed; a finger that rests on it, the other button of a mouse and the menu key call [hold].
 */
export function useHold(press: (target: Element) => void, hold: (target: Element) => void) {
  const timer = useRef(0);
  // The finger's click comes after its long press opened something: that click is over with it.
  const held = useRef(false);
  useEffect(() => () => clearTimeout(timer.current), []);
  const release = () => clearTimeout(timer.current);
  return {
    onPointerDown: (e: PointerEvent) => {
      release();
      held.current = false;
      if (e.pointerType === "mouse" || !e.isPrimary) return;
      const target = e.target as Element;
      timer.current = window.setTimeout(() => {
        held.current = true;
        hold(target);
      }, HOLD_MS);
    },
    onPointerCancel: release,
    onPointerMove: (e: PointerEvent) => {
      if (Math.abs(e.movementX) + Math.abs(e.movementY) > 3) release();
    },
    onPointerUp: release,
    onContextMenu: (e: MouseEvent) => {
      e.preventDefault();
      // Some browsers also ask for the menu of a finger's long press: that is the same ayah again.
      release();
      hold(e.target as Element);
    },
    onClick: (e: MouseEvent) => {
      // One from the keyboard has no press before it.
      if (held.current && e.detail > 0) return;
      press(e.target as Element);
    },
  };
}
