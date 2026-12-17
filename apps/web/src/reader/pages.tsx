import { useTranslations } from "next-intl";
import { type ComponentProps, useEffect, useLayoutEffect, useRef, useState } from "react";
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

/**
 * Scroll through 604 fixed-size slots while keeping only the current and two adjacent pages mounted.
 *
 * @param auto the automatic scroll runs at `speed` pages a minute unless `paused`; the reader shows this view
 *   whatever the direction preference while it runs.
 * @param onAutoPause the reader dragged the page while it scrolled by itself.
 */
export function Continuous({
  page,
  onScrollTo,
  auto: _auto,
  onAutoPause: _onAutoPause,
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
