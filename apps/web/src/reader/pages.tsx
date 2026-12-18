import { useTranslations } from "next-intl";
import {
  type ComponentProps,
  useEffect,
  useEffectEvent,
  useLayoutEffect,
  useRef,
  useState,
} from "react";
import { formatNumber } from "@/lib/format";
import { offlineCache, readData } from "./data";
import { Mushaf } from "./mushaf";
import { decodeImage, lineImage, preparedLines, preparePage, within } from "./prepare";
import { cachedPlainPage, loadPlainPage, plainFontKept } from "./qcf";
import type { ReaderPage } from "./types";

// How long a page waits for its font before it is drawn from its line images instead: about what the images
// themselves take on a slow connection. The font goes on loading, for the next time the page is prepared.
const FONT_WAIT_MS = 2500;

// The page the reader opens on, the first one prepared: see [prepare].
let opening = true;

/**
 * Prepares page [number] with its font, or its line images when the font does not come in time.
 *
 * The page the reader opens on, on a visit that has not kept its font, races the two: the font host answers a
 * first request in half a second or more on a mobile network, which the reader would see as a blank page where its
 * line images, smaller and closer, could show it already. Whichever is ready first draws the page. The pages after
 * it are fetched ahead of the reader (pager.tsx, Continuous), their fonts with them, so they never wait.
 */
function prepare(number: number, priority: RequestPriority) {
  const first = opening;
  opening = false;
  // The font's address needs only the page's number: it downloads alongside the page's data, not after it. An
  // installed mushaf is the exception: its pages carry their line images and take the font only when it is kept
  // already (prepare.ts), so a download would go to waste on every page.
  const early = Promise.resolve(installedHint(number)).then((yes) =>
    yes ? undefined : loadPlainPage(number, priority),
  );
  early.catch(() => {});
  return readData<ReaderPage>(`page/${number}`, undefined, priority).then(async (page) => {
    installed = page.lines.some((line) => line.image);
    const race = first && !(await plainFontKept(number));
    const font = () => {
      const loading = early.then((face) => face ?? loadPlainPage(number, priority));
      return within(race ? Promise.race([loading, imagesFirst(page)]) : loading, FONT_WAIT_MS);
    };
    return preparePage(page, { font, kept: plainFontKept, decode: decodeImage });
  });
}

/**
 * Whether the mushaf is installed for offline reading (offline.tsx), whose pages the service worker answers with
 * their line images inside: learned from the last page read, and before the first from the cache that holds them.
 */
let installed: boolean | undefined;
function installedHint(number: number) {
  if (installed !== undefined || typeof caches === "undefined") return installed ?? false;
  return caches
    .match(`/api/mushaf/page/${number}`, { cacheName: offlineCache })
    .then(Boolean, () => false);
}

/** Rejects once every line image of [page] is decoded, so that they draw it; never settles if one fails. */
function imagesFirst(page: ReaderPage) {
  return Promise.all(
    page.lines.filter((line) => !line.empty).map((line) => decodeImage(lineImage(page, line))),
  ).then(
    () => Promise.reject(new Error("The line images came first")),
    () => new Promise<never>(() => {}),
  );
}

/** Whether a page that was ready can still be drawn as it was prepared: its font may have been evicted since. */
const drawable = (page: ReaderPage) =>
  !preparedLines(page) || cachedPlainPage(page.page) !== undefined;

/**
 * The pages read or about to be read, most recent last. A hit moves the page to the end, so scrolling back and forth
 * over a few pages keeps them all; a page that failed leaves at once, so the next request asks for it again. [ready]
 * holds the same pages once they are complete, so a page coming back into view is drawn in its first frame instead
 * of after a blank one. A page prepared with a font that has been evicted since is prepared again.
 */
const cache = new Map<number, Promise<ReaderPage>>();
const ready = new Map<number, ReaderPage>();
const CACHE_SIZE = 12;
function request(number: number, priority: RequestPriority) {
  const pending = cache.get(number);
  const done = ready.get(number);
  if (pending && (!done || drawable(done))) {
    cache.delete(number);
    cache.set(number, pending);
    return pending;
  }
  const request: Promise<ReaderPage> = prepare(number, priority)
    .then((page) => {
      if (cache.get(number) === request) ready.set(number, page);
      return page;
    })
    .catch((error) => {
      if (cache.get(number) === request) cache.delete(number);
      throw error;
    });
  cache.delete(number);
  ready.delete(number);
  cache.set(number, request);
  if (cache.size > CACHE_SIZE) {
    const oldest = cache.keys().next().value ?? 0;
    cache.delete(oldest);
    ready.delete(oldest);
  }
  return request;
}

/** Page [number], complete: its data, and its font or its line images. */
export function loadPage(number: number) {
  return request(number, "auto");
}

/** Warms page [number] (its data and its font) at a low priority, for a page the reader is likely to turn to. */
export function prefetchPage(number: number) {
  if (Number.isInteger(number) && number >= 1 && number <= 604)
    request(number, "low").catch(() => {});
}

/** Page [number] if it is complete already, without waiting. */
function loadedPage(number: number) {
  const page = ready.get(number);
  return page && drawable(page) ? page : undefined;
}

/**
 * Every line image of [page] decoded. Memorization draws a page from its line images always, clipping each word out
 * of its line (ink.tsx), and a page prepared with its font has not fetched them: a mask that fails to load would
 * leave its words blank without a word. A page prepared with its images has them decoded already.
 */
const decodedLines = new WeakMap<ReaderPage, Promise<void>>();
export function decodeLines(page: ReaderPage) {
  if (!preparedLines(page)) return Promise.resolve();
  let pending = decodedLines.get(page);
  if (!pending) {
    pending = Promise.all(
      page.lines.filter((line) => !line.empty).map((line) => decodeImage(lineImage(page, line))),
    ).then(() => {});
    // A failure is not kept: a retry fetches again.
    pending.catch(() => decodedLines.delete(page));
    decodedLines.set(page, pending);
  }
  return pending;
}

/** Whether [page]'s line images are ready to draw it ([decodeLines]), whether they failed, and a retry. */
export function useLineImages(page: ReaderPage) {
  const [result, setResult] = useState<{ page: ReaderPage; failed: boolean }>();
  const settled = result?.page === page ? result : undefined;
  const failed = settled?.failed === true;
  useEffect(() => {
    if (failed) return;
    let current = true;
    decodeLines(page).then(
      () => current && setResult({ page, failed: false }),
      () => current && setResult({ page, failed: true }),
    );
    return () => {
      current = false;
    };
  }, [page, failed]);
  return {
    ready: !preparedLines(page) || settled?.failed === false,
    failed,
    // Forgetting the failure runs the effect again.
    retry: () => setResult(undefined),
  };
}

export function Retry({ retry }: { retry: () => void }) {
  const t = useTranslations("Reader");
  return (
    // Positioned, so that it stays above a page's full-size toggle (the continuous view's slots).
    <div className="relative m-auto text-center p-6">
      <p role="alert" className="mb-4">
        {t("error")}
      </p>
      <button type="button" className="primary-btn" onClick={retry}>
        {t("retry")}
      </button>
    </div>
  );
}

type PageProps = Omit<ComponentProps<typeof Mushaf>, "page">;
function Neighbour({ number, ...props }: PageProps & { number: number }) {
  const [page, set] = useState<ReaderPage>();
  const [failed, fail] = useState(false);
  useEffect(() => {
    if (failed) return;
    let current = true;
    loadPage(number).then(
      (p) => {
        if (current) set(p);
      },
      () => {
        if (current) fail(true);
      },
    );
    return () => {
      current = false;
    };
  }, [number, failed]);
  if (failed) return <Retry retry={() => fail(false)} />;
  return page ? <Mushaf {...props} page={page} /> : null;
}

// Keep both slots in place while the other page decodes, including for links to the left page.
export function Spread({ page, ...props }: PageProps & { page: ReaderPage }) {
  const first = page.page % 2 ? page.page : page.page - 1;
  return (
    <div className="mushaf-spread">
      {[first, first + 1].map((number) => (
        <div key={number}>
          {number === page.page ? (
            <Mushaf {...props} page={page} />
          ) : (
            <Neighbour {...props} number={number} />
          )}
        </div>
      ))}
    </div>
  );
}

/**
 * One page of the continuous view: the reader's own page when [page] is it, otherwise the page loaded here. The same
 * component draws both, so a page stays mounted as the reader scrolls onto it or past it: no fade replayed, no masks
 * painted again. Without [load] a page that is not loaded yet waits as its number, while the reader flings past it.
 * [onLoaded] tells the view that the page arrived here, after a retry for instance, where the reader's own request
 * for it failed.
 */
function Slot({
  number,
  page,
  load,
  onLoaded,
  ...props
}: PageProps & { number: number; page: ReaderPage; load: boolean; onLoaded: () => void }) {
  const arrived = useEffectEvent(onLoaded);
  const [loaded, set] = useState(() => (page.page === number ? page : loadedPage(number)));
  const [failed, fail] = useState(false);
  // Keep the reader's page once the reader moves on: the slot goes on drawing it from its own state, not from a
  // fresh load that would show the placeholder for a frame and mount the page again.
  if (page.page === number && loaded !== page) {
    set(page);
    // The reader loaded it after all: whatever failed here earlier is over.
    if (failed) fail(false);
  }
  const shown = page.page === number ? page : loaded;
  useEffect(() => {
    if (shown || failed || !load) return;
    let current = true;
    loadPage(number).then(
      (p) => {
        if (!current) return;
        set(p);
        arrived();
      },
      () => {
        if (current) fail(true);
      },
    );
    return () => {
      current = false;
    };
  }, [number, shown, failed, load]);
  if (shown) return <Mushaf {...props} page={shown} />;
  if (failed) return <Retry retry={() => fail(false)} />;
  return <p className="page-placeholder">{formatNumber(number)}</p>;
}

/** At 1× the automatic scroll moves one page a minute, whatever the size of the window and the frame rate. */
const MINUTE_MS = 60_000;
// After a stalled frame (a busy main thread, a tab coming back) the page never jumps past a line to catch up.
const MAX_FRAME_MS = 100;

/**
 * How far the automatic scroll moves in [elapsed] milliseconds on pages [pageHeight] pixels high, at [speed] pages a
 * minute (native `reader/AutoScroll.kt` `distance`).
 */
export function autoScrollDistance(pageHeight: number, speed: number, elapsed: number) {
  return (pageHeight * speed * Math.min(Math.max(elapsed, 0), MAX_FRAME_MS)) / MINUTE_MS;
}

// The keys that scroll a focused scroller: pressing one takes the page back from the automatic scroll.
const scrollKeys = new Set(["ArrowUp", "ArrowDown", "PageUp", "PageDown", "Home", "End", " "]);
// A tap shows or hides the bars; only a finger that moves this far drags the page.
const DRAG_PX = 8;
// Faster than a page in this time is a fling: the pages passed are not read, so they are not loaded either.
const FLING_PAGE_MS = 400;
// The speed is measured over at least this long, so one uneven frame does not make a fling.
const SAMPLE_MS = 50;
// The fling is over once the scroll has been slower than that for this long.
const SETTLE_MS = 150;

/**
 * Scroll through 604 fixed-size slots while keeping only the current and two adjacent pages mounted.
 *
 * Each mounted page is a [Slot] keyed by its number, so crossing into the next page moves the window by one slot
 * instead of drawing all three again. A fling past many pages loads none of them: the slots show their numbers, and
 * the page reached is reported to the reader, and loaded, once the scroll slows down. Otherwise a fling over a
 * hundred pages would queue a hundred pages of line images ahead of the one the reader stops on. Once it settles,
 * the page after the next one in the direction of travel is loaded in advance, so a reader's own pace never meets
 * a page that is still loading.
 *
 * The automatic scroll moves the same scroller, one animation frame at a time, so the slots, the three mounted pages
 * and the page reported to the reader stay exactly what a reader's own scrolling gives. Its position is kept as a
 * fraction of a pixel: a browser that rounds `scrollTop` would otherwise never move at 0.5× on a small screen. The
 * reader takes over by dragging, the wheel, the scrollbar or a scrolling key, which pauses it (`onAutoPause`); so
 * do reaching the end of page 604 and leaving the tab. It never starts or resumes by itself. Reduced motion does not
 * stop it: the reader asked for it, and it moves no faster than reading.
 *
 * @param auto the automatic scroll runs at `speed` pages a minute unless `paused`; the reader shows this view
 *   whatever the direction preference while it runs.
 * @param onAutoPause the reader dragged the page while it scrolled by itself, or it reached the end.
 * @param jump counts the pages asked for elsewhere (the slider, the index, a key): each brings the scroller to [page],
 *   even when that is the page the reader already had while the scroll had moved on.
 */
export function Continuous({
  page,
  onScrollTo,
  jump,
  auto,
  onAutoPause,
  ...props
}: PageProps & {
  page: ReaderPage;
  onScrollTo: (n: number) => void;
  jump: number;
  auto?: { speed: number; paused: boolean };
  onAutoPause?: () => void;
}) {
  const t = useTranslations("Reader");
  const ref = useRef<HTMLDivElement>(null);
  const [center, set] = useState(page.page);
  const target = useRef(page.page);
  // The page last reported to the reader, which may lag behind [target] during a fling.
  const reported = useRef(page.page);
  const [flinging, fling] = useState(false);
  const sample = useRef({ top: 0, time: 0 });
  const settle = useRef(0);
  const direction = useRef(1);
  useEffect(() => () => clearTimeout(settle.current), []);
  const report = useEffectEvent((n: number) => {
    if (n === reported.current) return;
    reported.current = n;
    onScrollTo(n);
  });
  useEffect(() => {
    if (flinging) return;
    report(center);
    const ahead = center + 2 * direction.current;
    if (ahead >= 1 && ahead <= 604) loadPage(ahead).catch(() => {});
  }, [center, flinging]);
  const running = Boolean(auto && !auto.paused);
  // Read on every frame, so a change of pace never restarts the scroll.
  const speed = useRef(auto?.speed ?? 1);
  useEffect(() => {
    speed.current = auto?.speed ?? 1;
  }, [auto?.speed]);
  const pause = useEffectEvent(() => onAutoPause?.());
  useLayoutEffect(() => {
    const el = ref.current;
    if (!el) return;
    const observer = new ResizeObserver(() => {
      el.scrollTop = (target.current - 1) * el.clientHeight;
      sample.current = { top: el.scrollTop, time: performance.now() };
    });
    observer.observe(el);
    return () => observer.disconnect();
  }, []);
  const jumped = useRef(jump);
  useLayoutEffect(() => {
    const el = ref.current;
    const asked = jump !== jumped.current;
    jumped.current = jump;
    // The page this view reported arrives late, the reader having scrolled on meanwhile: only a page asked for
    // elsewhere (the slider, the index, a link) moves the scroller.
    if (!el || page.page === target.current || (!asked && page.page === reported.current)) return;
    target.current = page.page;
    reported.current = page.page;
    el.scrollTop = (page.page - 1) * el.clientHeight;
    // A jump is no fling: measure the speed from here.
    sample.current = { top: el.scrollTop, time: performance.now() };
    set(page.page);
  }, [page.page, jump]);
  useEffect(() => {
    const el = ref.current;
    if (!el || !running) return;
    let frame = 0;
    let previous: number | undefined;
    let position = el.scrollTop;
    let expected = el.scrollTop;
    const step = (now: number) => {
      // The slider, a link or a resize moved the scroller: go on from where it is now.
      if (Math.abs(el.scrollTop - expected) >= 1) position = el.scrollTop;
      const end = el.scrollHeight - el.clientHeight;
      if (position >= end - 0.5) {
        pause();
        return;
      }
      if (previous !== undefined)
        position = Math.min(
          end,
          position + autoScrollDistance(el.clientHeight, speed.current, now - previous),
        );
      previous = now;
      el.scrollTop = position;
      expected = el.scrollTop;
      frame = requestAnimationFrame(step);
    };
    frame = requestAnimationFrame(step);
    // The reader takes the page back: a drag, the wheel, the scrollbar or a key, or another tab.
    let touch: number | undefined;
    const listeners: [EventTarget, string, (event: never) => void][] = [
      [el, "wheel", () => pause()],
      [
        el,
        "touchstart",
        (e: TouchEvent) => {
          touch = e.touches[0]?.clientY;
        },
      ],
      [
        el,
        "touchmove",
        (e: TouchEvent) => {
          const y = e.touches[0]?.clientY;
          if (touch !== undefined && y !== undefined && Math.abs(y - touch) > DRAG_PX) pause();
        },
      ],
      // Only the scrollbar is the scroller itself: the pages cover the rest of it.
      [el, "pointerdown", (e: PointerEvent) => e.target === el && pause()],
      [el, "keydown", (e: KeyboardEvent) => scrollKeys.has(e.key) && pause()],
      [document, "visibilitychange", () => document.hidden && pause()],
    ];
    for (const [target, type, listener] of listeners)
      target.addEventListener(type, listener as EventListener, { passive: true });
    return () => {
      cancelAnimationFrame(frame);
      for (const [target, type, listener] of listeners)
        target.removeEventListener(type, listener as EventListener);
    };
  }, [running]);
  return (
    <div
      className="absolute inset-0 overflow-y-auto overscroll-contain"
      ref={ref}
      onScroll={(e) => {
        const el = e.currentTarget;
        const now = performance.now();
        const last = sample.current;
        if (now - last.time >= SAMPLE_MS) {
          const moved = el.scrollTop - last.top;
          if (moved) direction.current = Math.sign(moved);
          sample.current = { top: el.scrollTop, time: now };
          if (Math.abs(moved) / (now - last.time) > el.clientHeight / FLING_PAGE_MS) {
            clearTimeout(settle.current);
            fling(true);
            settle.current = window.setTimeout(() => fling(false), SETTLE_MS);
          }
        }
        const n = Math.max(1, Math.min(604, Math.round(el.scrollTop / el.clientHeight) + 1));
        if (n !== target.current) {
          target.current = n;
          set(n);
        }
      }}
    >
      <div style={{ height: "60400%" }} />
      {[center - 1, center, center + 1]
        .filter((n) => n > 0 && n <= 604)
        .map((n) => (
          <div
            key={n}
            className="reader-stage inset-x-0 h-full"
            style={{ position: "absolute", top: `${(n - 1) * 100}%`, margin: 0 }}
          >
            <button
              type="button"
              aria-label={t("bars")}
              className="absolute inset-0"
              onClick={props.onToggle}
            />
            <Slot
              number={n}
              page={page}
              load={!flinging}
              // A page the reader could not load, retried here: the reader takes it once it has come.
              onLoaded={() => n === target.current && n !== page.page && onScrollTo(n)}
              {...props}
            />
          </div>
        ))}
    </div>
  );
}
