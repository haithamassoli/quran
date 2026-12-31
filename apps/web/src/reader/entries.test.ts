import { afterEach, beforeEach, expect, it, vi } from "vitest";
import type * as Entries from "./entries";

// The address and what the browser's Back returns to, in a browser of its own. The clock is the test's.

let entries: { path: string; state: unknown }[];
let at: number;
let writes: number[];
let refuses: boolean;
let place: typeof Entries;

const open = () => entries.map(({ path }) => path);
const turn = (page: number) => place.turnPlace(`/page/${page}`, page);
/** Turns the pages up to [page] so quickly, and so many, that the last ones wait to be written. */
function run(page: number) {
  for (let n = page - 30; n <= page; n++) turn(n);
}
const visit = (page: number, left: number) =>
  place.pushPlace(`/page/${page}`, page, undefined, { page: left });

function go(by: number) {
  at += by;
  window.dispatchEvent(new Event("popstate"));
}

beforeEach(async () => {
  vi.useFakeTimers();
  vi.resetModules();
  entries = [{ path: "/", state: null }];
  at = 0;
  writes = [];
  refuses = false;
  const written = () => {
    if (refuses) throw new DOMException("too many", "SecurityError");
    writes.push(performance.now());
  };
  const history = {
    get state() {
      return entries[at]?.state;
    },
    replaceState(state: unknown, _: string, path: string) {
      written();
      entries[at] = { path, state };
    },
    pushState(state: unknown, _: string, path: string) {
      written();
      entries.splice(++at, entries.length, { path, state });
    },
  };
  vi.stubGlobal("window", Object.assign(new EventTarget(), { history }));
  vi.stubGlobal("document", Object.assign(new EventTarget(), { visibilityState: "visible" }));
  vi.stubGlobal("location", {
    search: "",
    hash: "",
    get pathname() {
      return entries[at]?.path;
    },
    get href() {
      return entries[at]?.path;
    },
  });
  place = await import("./entries");
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

it("writes a page at once at a reader's own pace, and a few quick turns too", () => {
  for (let page = 2; page < 60; page++) {
    turn(page);
    expect(open()).toEqual([`/page/${page}`]);
    vi.advanceTimersByTime(1100);
  }
  for (const page of [60, 61, 62, 63, 64]) {
    turn(page);
    expect(open()).toEqual([`/page/${page}`]);
  }
});

it.each([30, 83, 250, 600])("keeps below Safari's limit with a page every %i ms", (pace) => {
  let page = 1;
  for (let time = 0; time < 90_000; time += pace) {
    turn(++page);
    vi.advanceTimersByTime(pace);
  }
  vi.advanceTimersByTime(2000);
  expect(open()).toEqual([`/page/${page}`]);
  // Safari 16: 100 in 30 seconds, and Next.js writes each again.
  for (const from of writes)
    expect(writes.filter((time) => time >= from && time < from + 30_000).length).toBeLessThan(50);
});

it("leaves the last page behind a place chosen right after quick turns, for Back", () => {
  run(40);
  expect(open()).not.toEqual(["/page/40"]);
  visit(600, 40);
  expect(open()).toEqual(["/page/40", "/page/600"]);
  // Nothing of the turns comes after it.
  vi.advanceTimersByTime(5000);
  expect(open()).toEqual(["/page/40", "/page/600"]);
  expect(entries.map(({ state }) => place.entryOf(state)?.page)).toEqual([40, 600]);
});

it("leaves each place behind as it was last written, not as a turn before it", () => {
  run(40);
  // Another mode, on the page the turn was to.
  place.replacePlace("/page/40?mode=text", 40);
  visit(600, 40);
  turn(601);
  visit(10, 601);
  visit(20, 10);
  expect(open()).toEqual(["/page/40?mode=text", "/page/601", "/page/10", "/page/20"]);
});

it("does not write a page over the entry that Back returns to", () => {
  turn(2);
  // To an ayah of the same page, and back to the page itself: the two entries have one address.
  place.pushPlace("/surah/1/1", 2, 1001, { page: 2 });
  run(40);
  vi.advanceTimersByTime(1000);
  turn(2);
  vi.advanceTimersByTime(1000);
  expect(open()).toEqual(["/page/2", "/page/2"]);
  turn(3);
  go(-1);
  vi.advanceTimersByTime(5000);
  expect(open()).toEqual(["/page/2", "/page/2"]);
});

it("writes the last page as the reader leaves or hides the page", () => {
  run(40);
  window.dispatchEvent(new Event("pagehide"));
  expect(open()).toEqual(["/page/40"]);
  turn(41);
  vi.stubGlobal("document", Object.assign(document, { visibilityState: "hidden" }));
  document.dispatchEvent(new Event("visibilitychange"));
  expect(open()).toEqual(["/page/41"]);
});

it("does not go back to a page turned past, nor over an address written elsewhere", () => {
  run(40);
  vi.advanceTimersByTime(1000);
  expect(open()).toEqual(["/page/40"]);
  turn(41);
  turn(40);
  vi.advanceTimersByTime(5000);
  expect(open()).toEqual(["/page/40"]);
  run(80);
  // An import is over (backup/tabs.ts).
  window.history.replaceState(null, "", "/");
  window.dispatchEvent(new Event("pagehide"));
  expect(open()).toEqual(["/"]);
  vi.advanceTimersByTime(20_000);
  run(120);
  window.history.replaceState(null, "", "/");
  visit(600, 120);
  expect(open()).toEqual(["/", "/page/600"]);
});

it("leaves the address behind when the browser refuses it, and nothing else", () => {
  refuses = true;
  expect(() => turn(2)).not.toThrow();
  expect(() => visit(600, 2)).not.toThrow();
  refuses = false;
  vi.advanceTimersByTime(2000);
  turn(601);
  expect(open()).toEqual(["/page/601"]);
});
