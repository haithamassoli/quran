/**
 * The pointers pressed on the page now. A long press on a word opens its sheet while the finger is still down, and
 * the browser takes the finger's release over the backdrop for a press outside the sheet that closes it at once:
 * sheet.tsx lets presses outside close a sheet only once the pointer that opened it has gone up. The sheets load
 * when they first open, after that press began, so the reader imports this module itself to count it from the start.
 */
const pressed = new Set<number>();
if (typeof window !== "undefined") {
  window.addEventListener("pointerdown", (e) => pressed.add(e.pointerId), { capture: true });
  for (const type of ["pointerup", "pointercancel"])
    window.addEventListener(type, (e) => pressed.delete((e as PointerEvent).pointerId), {
      capture: true,
    });
}

export function pointerDown(): boolean {
  return pressed.size > 0;
}
