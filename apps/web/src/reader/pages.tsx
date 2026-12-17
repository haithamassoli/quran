import { useTranslations } from "next-intl";
import {
  type ComponentProps,
  useEffect,
  useEffectEvent,
  useLayoutEffect,
  useRef,
  useState,
} from "react";
import { readData } from "./data";
import { Mushaf } from "./mushaf";
import type { ReaderPage } from "./types";

// A CSS mask silently disappears on failure. Decode every required line before swapping the page
// so a partial download cannot be mistaken for the complete text. Use the same CORS mode as CSS.
async function prepare(page: ReaderPage) {
  await Promise.all(
    page.lines
      .filter((line) => !line.empty)
      .map(async ({ line, image: embedded }) => {
        const image = new Image();
        image.crossOrigin = "anonymous";
        image.src = embedded ?? `/api/mushaf/lines/${page.page}/${line}.png`;
        await image.decode();
      }),
  );
  return page;
}

// A short window of promises coalesces simultaneous page turns, scrolling and preload.
const cache = new Map<number, Promise<ReaderPage>>();
export function loadPage(number: number) {
  const pending = cache.get(number);
  if (pending) return pending;
  const request = readData<ReaderPage>(`page/${number}`)
    .then(prepare)
    .catch((error) => {
      cache.delete(number);
      throw error;
    });
  cache.set(number, request);
  if (cache.size > 7) cache.delete(cache.keys().next().value ?? 0);
  return request;
}

export function Retry({ retry }: { retry: () => void }) {
  const t = useTranslations("Reader");
  return (
    <div className="m-auto text-center p-6">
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

/**
 * Scroll through 604 fixed-size slots while keeping only the current and two adjacent pages mounted.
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
 */
export function Continuous({
  page,
  onScrollTo,
  auto,
  onAutoPause,
  ...props
}: PageProps & {
  page: ReaderPage;
  onScrollTo: (n: number) => void;
  auto?: { speed: number; paused: boolean };
  onAutoPause?: () => void;
}) {
  const t = useTranslations("Reader");
  const ref = useRef<HTMLDivElement>(null);
  const [center, set] = useState(page.page);
  const target = useRef(page.page);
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
    });
    observer.observe(el);
    return () => observer.disconnect();
  }, []);
  useLayoutEffect(() => {
    const el = ref.current;
    if (!el || page.page === target.current) return;
    target.current = page.page;
    el.scrollTop = (page.page - 1) * el.clientHeight;
    set(page.page);
  }, [page.page]);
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
        const n = Math.max(1, Math.min(604, Math.round(el.scrollTop / el.clientHeight) + 1));
        if (n !== target.current) {
          target.current = n;
          set(n);
          onScrollTo(n);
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
            {n === page.page ? (
              <Mushaf page={page} {...props} />
            ) : (
              <Neighbour number={n} {...props} />
            )}
          </div>
        ))}
    </div>
  );
}
