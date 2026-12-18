"use client";

import { useEffect } from "react";

/**
 * Says on `<html>` whether the last input was a pointer or the keyboard (`data-modality`), so globals.css can keep
 * the focus ring to the keyboard. Browsers guess this themselves for `:focus-visible`, but Safari on iOS guesses
 * wrong where it matters most: a sheet opened by a tap moves the focus to its first button with `showModal()`, and
 * Safari rings it as if a key had put it there. Keys with a modifier are shortcuts, not moves of the focus, and do not
 * count.
 */
export function FocusModality() {
  useEffect(() => {
    const root = document.documentElement;
    const pointer = () => {
      root.dataset.modality = "pointer";
    };
    const keyboard = (event: KeyboardEvent) => {
      if (event.metaKey || event.ctrlKey || event.altKey) return;
      root.dataset.modality = "keyboard";
    };
    window.addEventListener("pointerdown", pointer, { capture: true, passive: true });
    window.addEventListener("keydown", keyboard, { capture: true, passive: true });
    return () => {
      window.removeEventListener("pointerdown", pointer, { capture: true });
      window.removeEventListener("keydown", keyboard, { capture: true });
    };
  }, []);
  return null;
}
