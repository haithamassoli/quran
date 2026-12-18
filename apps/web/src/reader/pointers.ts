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

/** The press a @ui-sdk slider drags with: the first finger, or a pen's or a mouse's main button. */
export function primaryPress(e: PointerEvent): boolean {
  return e.isPrimary && e.button === 0;
}

/**
 * Calls [then] once the pointer of [down] has gone up or been cancelled, wherever it is by then, or the window has
 * lost it. After the slider has heard it: a @ui-sdk slider ends its drag with the move it was holding for the next
 * frame and commits only a value that changed, and what is left over is cleared after it. It hears the pointer on
 * the document, before the window; it hears the window's blur on the window too, after this listener, so that one
 * waits a task.
 */
export function afterRelease(down: PointerEvent, then: () => void) {
  const done = (e: Event) => {
    if (e instanceof PointerEvent && e.pointerId !== down.pointerId) return;
    for (const type of ["pointerup", "pointercancel", "blur"])
      window.removeEventListener(type, done);
    if (e.type === "blur") setTimeout(then);
    else then();
  };
  for (const type of ["pointerup", "pointercancel", "blur"]) window.addEventListener(type, done);
}
