/**
 * The turning pages: one page, or two facing pages, a view, turned with a swipe, a drag, the wheel or the keys.
 *
 * The pages are the slides of a `Carousel` (@ui-sdk/react), which scrolls natively with CSS scroll snap: the page
 * follows the finger on the compositor, a release springs to the next page or back, and the keys and a mouse drag
 * are its own (arrows in the reader's direction, Home and End). Every page has its slide, page 1 at the right, so
 * the next page comes in from the left as in a printed mushaf. Only the view and its two neighbours draw their
 * pages: they are mounted before the reader turns to them, so a turn shows a page that is already there. They and the
 * views two away are loaded in turn (`useInTurn`), the one the reader goes on to first, so a reader's own pace never
 * meets a page that is still loading. Each page is a [Slot] of the continuous view, which keeps the reader's page
 * mounted as the reader moves on and shows the page's number while one that was not loaded in time arrives.
 *
 * The page reached is reported to the reader once the slides come to rest, so nothing reflows under the finger.
 * A page asked for elsewhere (the slider, the index, a link, a key of the reader, the recitation) moves the slides:
 * a neighbour with the carousel's own spring, a page further away at once, the carousel starting again on it rather
 * than sweeping past hundreds of slides. As in the continuous view, the page the pager reported arriving late, after
 * the reader turned on meanwhile, never moves it back.
 *
 * The carousel makes the slides out of view inert, so the keyboard reaches the page on screen only. The wheel turns
 * the page too, one page for each movement of the wheel or the trackpad however long its momentum lasts.
 */
import {
  Carousel,
  CarouselContent,
  CarouselItem,
  CarouselViewport,
  createCarouselController,
} from "@ui-sdk/react/carousel";
import { memo, type ReactNode, useEffect, useLayoutEffect, useRef, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { formatNumber } from "@/lib/format";
import { type PageProps, Slot, useInTurn, useOpened } from "./pages";
import { firstOf, pagesOf, viewOf } from "./turns";
import type { ReaderPage } from "./types";

const PAGES = 604;
// A wheel turns one page once it has moved this far, and no more until it has rested this long: a trackpad's
// momentum goes on sending events for a second or more after the fingers have left it.
const WHEEL_PX = 60;
const WHEEL_REST_MS = 220;

/** The slide of view [view], empty unless near. Memoized: every turn and tap draws the carousel with all of them. */
const Slide = memo(function Slide({
  view,
  step,
  children,
}: {
  view: number;
  step: number;
  children: ReactNode;
}) {
  const t = useFirstTranslations("Reader");
  return (
    <CarouselItem
      className="pager-page"
      aria-roledescription={t("pagerSlide")}
      aria-label={t("page", { page: pagesOf(view, step).map(formatNumber).join("، ") })}
    >
      {children}
    </CarouselItem>
  );
});

export function Pager({
  page,
  step,
  jump,
  onTurn,
  ...props
}: PageProps & {
  page: ReaderPage;
  /** 1 for single pages, 2 for facing pages. */
  step: 1 | 2;
  /** Counts the pages asked for elsewhere, as in [Continuous]. */
  jump: number;
  /** The slides came to rest on the view that starts with page [n]. */
  onTurn: (n: number) => void;
}) {
  const t = useFirstTranslations("Reader");
  const views = Math.ceil(PAGES / step);
  const [controller] = useState(createCarouselController);
  // The view on screen, or on its way there: it picks the slides that draw their pages.
  const [view, setView] = useState(() => viewOf(page.page, step));
  const shown = useRef(view);
  // The reader came to [view] from the one after it, and is likely to go on that way.
  const [back, turnBack] = useState(false);
  // The page last reported to the reader, which lags behind the slides while the reader loads it.
  const reported = useRef(page.page);
  // Starts the carousel again on a page far away, instead of a spring over every slide on the way.
  const [start, restart] = useState(() => ({ view, key: 0 }));
  const jumped = useRef(jump);
  useLayoutEffect(() => {
    const asked = jump !== jumped.current;
    jumped.current = jump;
    const target = viewOf(page.page, step);
    if (target === shown.current || (!asked && page.page === reported.current)) return;
    reported.current = page.page;
    const far = Math.abs(target - shown.current) > 1;
    turnBack(target === shown.current - 1);
    shown.current = target;
    setView(target);
    if (far) restart((current) => ({ view: target, key: current.key + 1 }));
    else controller.setPage(target + 1);
  }, [page.page, step, jump, controller]);
  const around = useOpened();
  const on = back ? -1 : 1;
  const mayLoad = useInTurn(
    [view, view + on, view - on, view + 2 * on, view - 2 * on].map((i) => pagesOf(i, step)),
    around,
  );
  // A page the reader could not load, retried here: the reader takes its view once it has come, if it is on screen.
  // Any page of a view calls this as it loads, a neighbour too, so the view's first page is the one reported,
  // whichever of two facing pages came first.
  const arrived = (i: number) => () => {
    if (i === shown.current && viewOf(page.page, step) !== i) {
      const n = firstOf(i, step);
      reported.current = n;
      onTurn(n);
    }
  };
  /** Page [n], in view [i]. */
  const slot = (n: number, i: number) => (
    <Slot number={n} page={page} load={i === view || mayLoad(n)} onLoaded={arrived(i)} {...props} />
  );
  const wheel = useRef({ distance: 0, turned: false, timer: 0 });
  useEffect(() => () => clearTimeout(wheel.current.timer), []);
  return (
    <Carousel
      key={start.key}
      aria-label={t("title")}
      // The carousel describes itself and its slides in English otherwise.
      aria-roledescription={t("pagerRole")}
      defaultPage={start.view + 1}
      controller={controller}
      slidesPerPage={1}
      className="pager"
      onPageChange={(next) => {
        // A turn of the reader's own (a key) was noted as it was asked for.
        if (next - 1 !== shown.current) turnBack(next - 1 < shown.current);
        shown.current = next - 1;
        setView(next - 1);
      }}
      onPageChangeComplete={(next) => {
        // A link to the left page of two facing pages keeps that page, and its selected ayah, on arriving there.
        if (viewOf(reported.current, step) === next - 1) return;
        const n = firstOf(next - 1, step);
        reported.current = n;
        onTurn(n);
      }}
      onWheel={(e) => {
        // Sideways scrolling is the carousel's own; a pinch (Ctrl and the wheel) zooms the browser.
        if (e.ctrlKey || Math.abs(e.deltaY) <= Math.abs(e.deltaX)) return;
        const state = wheel.current;
        clearTimeout(state.timer);
        state.timer = window.setTimeout(() => {
          state.distance = 0;
          state.turned = false;
        }, WHEEL_REST_MS);
        if (state.turned) return;
        state.distance += e.deltaMode === 1 ? e.deltaY * 16 : e.deltaY;
        if (Math.abs(state.distance) < WHEEL_PX) return;
        state.turned = true;
        if (state.distance > 0) controller.next({ reason: "scroll" });
        else controller.previous({ reason: "scroll" });
      }}
    >
      <CarouselViewport className="pager-viewport">
        <CarouselContent className="pager-content">
          {Array.from({ length: views }, (_, i) => {
            const near = Math.abs(i - view) <= 1;
            return (
              // biome-ignore lint/suspicious/noArrayIndexKey: the slides are the views, which never move.
              <Slide key={i} view={i} step={step}>
                {near && (
                  <>
                    <button
                      type="button"
                      tabIndex={-1}
                      aria-label={t("bars")}
                      className="absolute inset-0"
                      onClick={props.onToggle}
                    />
                    {step === 2 ? (
                      <div className="mushaf-spread">
                        {pagesOf(i, step).map((n) => (
                          <div key={n}>{slot(n, i)}</div>
                        ))}
                      </div>
                    ) : (
                      slot(firstOf(i, step), i)
                    )}
                  </>
                )}
              </Slide>
            );
          })}
        </CarouselContent>
      </CarouselViewport>
    </Carousel>
  );
}
