import { useEffect, useRef } from "react";
import { WirdClock } from "@/lib/quran";
import { dayNumber } from "../days";
import { recall, remember } from "../settings";
import type { Command, WirdRecord } from "./model";
import { subscribeWird } from "./present";
import { onDay, sendWird, wirdBook } from "./store";

/**
 * Counts the reading for «وردي»: one clock (shared/core `WirdClock`) for the whole app, told what the screen shows and
 * when the reader touches it, asked every few seconds, and written down now and then.
 *
 * The mushaf counts only while the document is visible and its page is not covered: a sheet, a dialog or a menu over
 * it stops the count, as a recitation and the memorization do (the reader says so through [doing]). The tafsir counts
 * as tafsir. A pointer, the wheel, a key, a scroll and a turned page are signs of a reader; the automatic scroll and the
 * voice turning the page are not ([moving]), or a phone left scrolling overnight would have read all night.
 */
const clock = new WirdClock();
/** The clock wants to be asked every few seconds: a longer gap is a device that slept. */
const ASK_MS = 10_000;
const WRITE_MS = 30_000;
/** A menu a touch opens is in the page a moment after it. */
const SETTLE_MS = 150;
const noticedKey = "wird-done-day";

type Doing = "mushaf" | "tafsir" | null;

/** Something over the mushaf that the reader does not know of: the menus of its bars. */
const covered = () =>
  document.querySelector(
    'dialog[open]:not([data-free]),[role="menu"],.tools-menu,.surah-navigator',
  ) !== null;

/** Whether a wird is in force: without one the app keeps no record of a reading nobody asked it to follow. */
function follows(record: WirdRecord, today: number) {
  const { khatmaDays, reading, tafsir, surahs } = record;
  return [khatmaDays, reading, tafsir, ...Object.values(surahs)].some((goals) => {
    const goal = goals.findLast(({ from }) => from <= today);
    return goal !== undefined && !goal.ended;
  });
}

/** Writes what was counted. [onDone] when it made the day's wird done, once a day. */
function write(onDone: () => void) {
  const now = performance.now();
  const book = wirdBook();
  const today = book.today(dayNumber());
  const taken = clock.take(now, today);
  if (!taken || !follows(JSON.parse(book.record()) as WirdRecord, today)) return;
  const read = JSON.parse(taken) as Command & { type: "read" };
  const before = onDay(book, read.day, today).done;
  sendWird(read);
  const after = onDay(wirdBook(), read.day, today).done;
  if (!before && after && read.day === today && recall(noticedKey) !== String(today)) {
    remember(noticedKey, String(today));
    onDone();
  }
}

/** What the reader shows, as [startCounting] and [useWirdCount] are told it. */
export interface Shown {
  /** What the reader shows, as far as it knows: `null` under its own sheets, in a session, while a recitation plays. */
  doing: Doing;
  /** The pages in view: both facing pages of a spread. */
  pages: number[];
  /** The page moves by itself: the automatic scroll or the voice turns it. */
  moving: boolean;
}

/**
 * Starts counting what the reader is [show]n, until [stop]. Apart from React so that a test can drive it as the page
 * would: through the events of the window and the document and the passing of time. [onDone] when the day's wird
 * became done while reading.
 */
export function startCounting(onDone: () => void) {
  let shown: Shown = { doing: null, pages: [], moving: false };
  let told: { doing: Doing; key: string } = { doing: null, key: "" };
  let written = performance.now();
  let stopped = false;
  let settling = false;
  const flush = () => {
    written = performance.now();
    write(onDone);
  };
  /** Tells the clock what is on the screen now. */
  const update = () => {
    if (stopped) return;
    const visible = document.visibilityState === "visible";
    const now = visible && !(shown.doing === "mushaf" && covered()) ? shown.doing : null;
    const key = `${now}:${shown.pages.join(",")}:${shown.moving}`;
    if (key === told.key) return;
    const ended = told.doing !== null && now === null;
    told = { doing: now, key };
    clock.show(now, shown.pages, performance.now(), !shown.moving);
    if (ended) flush();
  };
  const signs = (event: Event) => {
    // A scroll the page makes by itself is no sign of a reader.
    if (event.type === "scroll" && shown.moving) return;
    clock.touch(performance.now());
    // One for all the events of a scroll.
    if (settling) return;
    settling = true;
    window.setTimeout(() => {
      settling = false;
      update();
    }, SETTLE_MS);
  };
  const paced = () => {
    const book = wirdBook();
    clock.paced(book.pace(book.today(dayNumber())));
  };
  paced();
  const unsubscribe = subscribeWird(paced);
  const options = { capture: true, passive: true } as const;
  const kinds = ["pointerdown", "wheel", "keydown", "scroll"] as const;
  for (const kind of kinds) window.addEventListener(kind, signs, options);
  const visibility = () => {
    update();
    if (document.visibilityState === "hidden") flush();
  };
  document.addEventListener("visibilitychange", visibility);
  window.addEventListener("pagehide", flush);
  const timer = window.setInterval(() => {
    update();
    const now = performance.now();
    clock.waiting(now);
    if (now - written >= WRITE_MS) flush();
  }, ASK_MS);
  return {
    show(next: Shown) {
      shown = next;
      update();
    },
    stop() {
      stopped = true;
      unsubscribe();
      for (const kind of kinds) window.removeEventListener(kind, signs, options);
      document.removeEventListener("visibilitychange", visibility);
      window.removeEventListener("pagehide", flush);
      clearInterval(timer);
      clock.show(null, [], performance.now(), true);
      flush();
    },
  };
}

export function useWirdCount({ doing, pages, moving, onDone }: Shown & { onDone: () => void }) {
  const counter = useRef<ReturnType<typeof startCounting>>(null);
  const done = useRef(onDone);
  useEffect(() => {
    done.current = onDone;
  });
  useEffect(() => {
    const started = startCounting(() => done.current());
    counter.current = started;
    return () => {
      counter.current = null;
      started.stop();
    };
  }, []);
  const pagesKey = pages.join(",");
  // biome-ignore lint/correctness/useExhaustiveDependencies: the pages are told again when they change, not each render.
  useEffect(() => {
    counter.current?.show({ doing, pages, moving });
  }, [doing, pagesKey, moving]);
}
