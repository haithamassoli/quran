/**
 * The reader's entries in the browser's history: the address and the place Back returns to.
 *
 * Safari throws at a page that writes its address more than 100 times in 10 seconds, or in 30 before Safari 17, and
 * Firefox at 200 in 10. Every write counts twice: Next.js writes the address again as it draws, where a throw ends the
 * whole reader. So a turned page is written at once, as long as the turns before it left room: a write takes [EVERY_MS]
 * of it, and [ROOM_MS] may be taken ahead of the clock. In a long run of quick turns the pages then wait, and the last of
 * them is written each time there is room again: up to 41 writes in 30 seconds, however fast and long the pages turn.
 */

/** The page and the ayah of a history entry the reader wrote, which Back returns to. */
interface Entry {
  reader: true;
  page: number;
  key?: number;
}

// Below Safari's 50 in 30 seconds, for what never waits: a chosen place, another mode.
const EVERY_MS = 1000;
const ROOM_MS = 10 * EVERY_MS;

export const entryOf = (state: unknown): Entry | undefined => {
  const entry = state as Partial<Entry> | null;
  return entry?.reader === true && entry.page ? (entry as Entry) : undefined;
};
/**
 * Marks the history entries whose address the reader wrote itself (reader.tsx `reopenedSession`). A new object each
 * time: Next.js copies its router state into the one it is given, and skips its own bookkeeping for an object that
 * already has it.
 */
const ownEntry = (page: number, key?: number): Entry => ({ reader: true, page, key });

/** A place that waits to be written, over the address [from]. */
let held: { page: number; key?: number; path: string; from: string } | undefined;
let timer: ReturnType<typeof setTimeout> | undefined;
// Until when the writes so far have taken the clock.
let taken = 0;

const take = () => {
  taken = Math.max(taken, performance.now()) + EVERY_MS;
};
function drop() {
  clearTimeout(timer);
  held = undefined;
}
/** The place that waits, unless the address was changed meanwhile: whoever did (backup/tabs.ts) meant it. */
const waiting = () => (held?.from === location.href ? held : undefined);

/** Writes [path] over the address of the open entry, in place of one that still waits. */
export function replacePlace(path: string, page: number, key?: number) {
  drop();
  if (path === location.pathname + location.search + location.hash && entryOf(window.history.state))
    return;
  take();
  window.history.replaceState(ownEntry(page, key), "", path);
}

/** [replacePlace] for a page that was turned to, which may be one of many. */
export function turnPlace(path: string, page: number, key?: number) {
  const wait = taken - ROOM_MS - performance.now();
  if (wait <= 0) return replacePlace(path, page, key);
  drop();
  held = { page, key, path, from: location.href };
  timer = setTimeout(writeHeld, wait);
}

/**
 * Opens an entry for [path], which Back returns from to the place [left]. The entry left behind may be the home page's,
 * whose address does not say which page was open.
 */
export function pushPlace(
  path: string,
  page: number,
  key: number | undefined,
  left: { page: number; key?: number },
) {
  const behind = waiting()?.path ?? location.href;
  drop();
  take();
  window.history.replaceState(ownEntry(left.page, left.key), "", behind);
  window.history.pushState(ownEntry(page, key), "", path);
}

function writeHeld() {
  const last = waiting();
  if (last) replacePlace(last.path, last.page, last.key);
  else drop();
}

if (typeof window !== "undefined") {
  // A write the browser refuses all the same leaves the address behind, not the reader. Next.js calls these two for its
  // own writes as well, under the name they have on `history`, whether it has put its own there before or does so later.
  const { history } = window;
  for (const name of ["pushState", "replaceState"] as const) {
    const change = history[name].bind(history);
    history[name] = (...to) => {
      try {
        change(...to);
      } catch (error) {
        if ((error as Error).name !== "SecurityError") throw error;
      }
    };
  }
  // Hidden or left, the page may never run again. After Back or Forward the open entry is another one, and what waits
  // is not its place.
  window.addEventListener("pagehide", writeHeld);
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "hidden") writeHeld();
  });
  window.addEventListener("popstate", drop);
}
