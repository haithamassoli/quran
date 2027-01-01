/**
 * The turning pages: one page, or two facing pages, a view, turned with a swipe, a drag, the wheel or the keys.
 *
 * The browser scrolls them, with CSS scroll snap: the page follows the finger on the compositor, and a release goes on
 * to the next page or back. Every view has its slide, page 1 at the right, so the next page comes in from the left as in
 * a printed mushaf. Nothing here runs for all of the 604 slides while they move: only the view in the middle and its two
 * neighbours hold their pages. They are mounted before the reader turns to them, so a turn shows a page that is already
 * there, and they and the views two away are loaded in turn (`useInTurn`), the one the reader goes on to first, so a
 * reader's own pace never meets a page that is still loading. Each page is a [Slot] of the continuous view, which keeps
 * the reader's page mounted as the reader moves on.
 *
 * A reader who turns faster than that leafs through the mushaf to find a place. The pages follow where the slides are,
 * not where they come to rest, and until a page is drawn its number stands there on a blank page: in the slides that
 * hold nothing it comes from the stylesheet, so that the browser has it to show even while this code is busy. Most
 * pages leafed past are not loaded, or the one the reader stops on would come after them all.
 *
 * The page reached is reported to the reader once the slides come to rest, so nothing reflows under the finger.
 * A page asked for elsewhere (the slider, the index, a link, a key of the reader) is turned to at once, before it has
 * come ([going]), and one the recitation goes on to once it has. A neighbour comes in smoothly, a page further away, or
 * one asked for while the last turn is under way, at once. As in the continuous view, the page the pager reported
 * arriving late, after the reader turned on meanwhile, never moves it back.
 *
 * The slides out of view are inert, so the keyboard reaches the page on screen only. The keys are the reader's
 * (reader.tsx). The wheel turns the page too, one page for each movement ([wheelTurn]).
 */
import {
  memo,
  type PointerEvent,
  type ReactNode,
  type RefObject,
  useDeferredValue,
  useEffect,
  useImperativeHandle,
  useLayoutEffect,
  useRef,
  useState,
} from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { formatNumber } from "@/lib/format";
import { type PageProps, Slot, useInTurn, useOpened } from "./pages";
import { useSteady } from "./steady";
import {
  firstOf,
  LEAFED_MS,
  pagesOf,
  QUICK_MS,
  SETTLE_MS,
  viewOf,
  type Wheel,
  wheelTurn,
} from "./turns";
import type { ReaderPage } from "./types";

const PAGES = 604;
// How far the mouse moves before it drags the page: less is a press.
const DRAG_PX = 6;
// A mouse let go faster than this, in pixels a millisecond, turns the page however little it was dragged.
const FLICK = 0.3;

/** A page that is not here yet: a new object each time one is asked for. */
export interface Going {
  page: number;
  /** The reader turned the slides to it. Else it was asked for elsewhere, and the slides go to it. */
  turned: boolean;
  /** It did not come: its slide offers to try again. */
  failed?: boolean;
}

/**
 * The width of a slide of [el], that of the viewport itself. Not a share of its `scrollWidth`: Firefox counts in it what
 * the words of the last page reach over their slide.
 */
const widthOf = (el: HTMLElement) => el.getBoundingClientRect().width;

/**
 * The slide of view [view], empty unless near: then the stylesheet writes its numbers. Memoized: every turn and tap
 * draws the pager with all of them.
 */
const Slide = memo(function Slide({
  view,
  step,
  shown,
  children,
}: {
  view: number;
  step: number;
  /** In the middle: the others are inert. */
  shown: boolean;
  children?: ReactNode;
}) {
  const t = useFirstTranslations("Reader");
  const [right, left] = pagesOf(view, step).map(formatNumber);
  const common = { className: "pager-page", "data-right": right, "data-left": left };
  if (!children) return <div {...common} aria-hidden="true" />;
  return (
    // biome-ignore lint/a11y/useSemanticElements: a slide of a carousel, as the ARIA pattern has it, is no fieldset.
    <div
      {...common}
      role="group"
      aria-roledescription={t("pagerSlide")}
      aria-label={t("page", { page: left ? `${right}، ${left}` : (right ?? "") })}
      inert={!shown}
    >
      {children}
    </div>
  );
});

export function Pager({
  page,
  step,
  jump,
  going,
  start,
  onTurn,
  at,
  ...props
}: PageProps & {
  page: ReaderPage;
  /** 1 for single pages, 2 for facing pages. */
  step: 1 | 2;
  /** Counts the pages asked for elsewhere, as in [Continuous]. */
  jump: number;
  going?: Going;
  /** The page the slides open on: the reader's, or the one on its way. */
  start: number;
  /** The slides came to rest on the view that starts with page [n]. */
  onTurn: (n: number) => void;
  /** Takes what tells the page the slides are at, or go to. */
  at: RefObject<(() => number) | null>;
}) {
  const t = useFirstTranslations("Reader");
  const views = Math.ceil(PAGES / step);
  const viewport = useRef<HTMLDivElement>(null);
  // The width of a slide: a fraction of a pixel, which over 604 slides is more than one of them, so not clientWidth.
  const width = useRef(0);
  // The view in the middle.
  // A window that turns starts the pager again, also in the middle of a turn that the reader has not been told of: until
  // this one is drawn, [at] tells where the last one was going.
  const [opened] = useState(() => at.current?.() ?? start);
  const [view, setView] = useState(() => viewOf(opened, step));
  const middle = useRef(view);
  // The view that the slides stood still at last.
  const [still, settle] = useState(view);
  // The pages are built when the browser has the time, never between two frames of a turn or a finger and its page.
  const drawn = useDeferredValue(view);
  // The reader came to [view] from the one after it, and is likely to go on that way.
  const [back, turnBack] = useState(false);
  // The reader leafs through the pages: two turns, made or asked for, within [QUICK_MS], until [LEAFED_MS] after the
  // last.
  const [quick, leaf] = useState(false);
  const turned = useRef(Number.NEGATIVE_INFINITY);
  const leafed = useRef(0);
  // The page last reported to the reader, or asked for by them, which lags behind the slides while the reader loads it.
  const reported = useRef(opened);
  // The view that the slides go to by themselves, until they are there or the reader takes hold of them.
  const heading = useRef<number>(undefined);
  const sent = useRef(Number.NEGATIVE_INFINITY);
  const resting = useRef(0);
  // The mouse's press on the slides, from where it was made, and the view it drags away from.
  const drag = useRef<{
    x: number;
    left: number;
    from: number;
    moving: boolean;
    at: number;
    speed: number;
  }>(undefined);
  useEffect(
    () => () => {
      clearTimeout(resting.current);
      clearTimeout(leafed.current);
    },
    [],
  );

  const scrollTo = (i: number, behavior: "instant" | "smooth") =>
    viewport.current?.scrollTo({ left: -i * width.current, behavior });
  const leafing = () => {
    leaf(true);
    clearTimeout(leafed.current);
    leafed.current = window.setTimeout(() => leaf(false), LEAFED_MS);
  };
  useImperativeHandle(
    at,
    () => () => {
      const i = heading.current ?? middle.current;
      return viewOf(reported.current, step) === i ? reported.current : firstOf(i, step);
    },
    [step],
  );
  // biome-ignore lint/correctness/useExhaustiveDependencies: what the last pager had not told, or had not got, once.
  useEffect(() => {
    if (opened !== start || opened !== page.page) onTurn(opened);
  }, []);
  /** Sends the slides to view [i]. */
  const go = (i: number) => {
    const now = performance.now();
    const quickly = now - sent.current < QUICK_MS;
    sent.current = now;
    heading.current = i;
    // Several keys within a frame are one scroll, which would not tell that the reader leafs.
    if (quickly) leafing();
    const smooth =
      !quickly &&
      Math.abs(i - middle.current) <= 1 &&
      !matchMedia("(prefers-reduced-motion: reduce)").matches;
    scrollTo(i, smooth ? "smooth" : "instant");
    // Where nothing moves, as for a page whose slide is there already, nothing says so either.
    restSoon();
  };
  const restSoon = () => {
    clearTimeout(resting.current);
    resting.current = window.setTimeout(rest, SETTLE_MS);
  };
  const rested = () => {
    const el = viewport.current;
    if (!el || !width.current || drag.current?.moving) return;
    // After a drag with the mouse the browser has the slides again.
    el.style.scrollSnapType = "";
    const at = -el.scrollLeft / width.current;
    const i = Math.round(at);
    if (heading.current !== undefined) {
      // A new layout may have ended the turn halfway, and Chromium adds the last step of a smooth turn to the place that
      // the next one was sent to at once. Nobody holds the pages: they go where they were sent, and that is looked at again.
      if (Math.abs(at - heading.current) * width.current > 1) {
        scrollTo(heading.current, "instant");
        restSoon();
        return;
      }
      heading.current = undefined;
    }
    // Between two pages: a finger holds them.
    else if (Math.abs(at - i) * width.current > 2) return;
    settle(i);
    // A link to the left page of two facing pages keeps that page, and its selected ayah, on arriving there.
    if (viewOf(reported.current, step) === i) return;
    const n = firstOf(i, step);
    reported.current = n;
    onTurn(n);
  };
  // For the timer, which a later drawing of the pager finds still running.
  const { rest } = useSteady({ rest: rested });

  useLayoutEffect(() => {
    const el = viewport.current;
    if (!el) return;
    const measure = () => {
      const next = widthOf(el);
      if (next === width.current) return;
      width.current = next;
      // The page read stays in place whatever the new width of the slides.
      el.scrollTo({ left: -(heading.current ?? middle.current) * next, behavior: "instant" });
    };
    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  const seen = useRef({ page: page.page, jump, going });
  // biome-ignore lint/correctness/useExhaustiveDependencies: [go] moves the slides for what changed here alone.
  useLayoutEffect(() => {
    const before = seen.current;
    seen.current = { page: page.page, jump, going };
    let to: number | undefined;
    if (going) {
      if (going !== before.going) to = going.page;
    } else if (jump !== before.jump) {
      // The slides went to it when it was asked for, and the reader may have turned on since.
      if (before.going?.page !== page.page) to = page.page;
    } else if (page.page !== before.page && page.page !== reported.current) to = page.page;
    if (to === undefined) return;
    reported.current = to;
    const i = viewOf(to, step);
    if (i !== (heading.current ?? middle.current)) go(i);
  }, [page.page, step, jump, going]);

  const around = useOpened();
  const on = back ? -1 : 1;
  const mayLoad = useInTurn(
    [view, view + on, view - on, view + 2 * on, view - 2 * on].map((i) => pagesOf(i, step)),
    around && !quick,
  );
  // A page the reader could not load, retried here: the reader takes its view once it has come, if it is on screen.
  // Any page of a view calls this as it loads, a neighbour too, so the page reported is the one turned to, whichever of
  // two facing pages came first. A view the slides have not come to rest on is reported then.
  const arrived = (n: number, i: number) => () => {
    const to = reported.current;
    // Beside the reader's page only the one turned to itself, tried again, is news.
    const news = viewOf(page.page, step) !== i || (n === to && n !== page.page);
    if (i === viewOf(to, step) && news) onTurn(to);
  };
  /** Page [n], in view [i]. */
  const slot = (n: number, i: number) => (
    <Slot
      number={n}
      page={page}
      load={!quick && (i === view || mayLoad(n))}
      onLoaded={arrived(n, i)}
      {...props}
    />
  );

  const wheel = useRef<Wheel>(undefined);
  /** The reader takes hold of the slides: they go nowhere by themselves any more. */
  const hold = () => {
    heading.current = undefined;
  };
  const endDrag = (e: PointerEvent, cancelled = false) => {
    const held = drag.current;
    drag.current = undefined;
    const el = viewport.current;
    if (!held?.moving || !el) return;
    // The press that dragged the page is none on the word it ended over.
    const swallow = (click: Event) => {
      click.stopPropagation();
      click.preventDefault();
    };
    el.addEventListener("click", swallow, { capture: true, once: true });
    setTimeout(() => el.removeEventListener("click", swallow, { capture: true }));
    const { from } = held;
    const flick = !cancelled && e.timeStamp - held.at < 100 && Math.abs(held.speed) > FLICK;
    const to = flick
      ? from + Math.sign(held.speed)
      : Math.round(Math.max(from - 1, Math.min(from + 1, -el.scrollLeft / width.current)));
    sent.current = Number.NEGATIVE_INFINITY;
    go(Math.max(0, Math.min(views - 1, to)));
  };
  return (
    <section
      aria-label={t("title")}
      aria-roledescription={t("pagerRole")}
      className="pager"
      onWheel={(e) => {
        // Sideways scrolling is the browser's own; a pinch (Ctrl and the wheel) zooms it.
        if (e.ctrlKey || Math.abs(e.deltaY) <= Math.abs(e.deltaX)) {
          if (!e.ctrlKey) hold();
          return;
        }
        // A wheel that scrolls by lines has notches; of the others the browser tells the steps in the units of Windows.
        const { wheelDeltaY = 0 } = e.nativeEvent as WheelEvent & { wheelDeltaY?: number };
        const lines = e.deltaMode === 1;
        const { wheel: next, turn } = wheelTurn(wheel.current, {
          delta: lines ? e.deltaY * 16 : e.deltaY,
          time: e.timeStamp,
          units: lines ? 120 : wheelDeltaY,
        });
        wheel.current = next;
        if (!turn) return;
        const to = (heading.current ?? middle.current) + (turn === "next" ? 1 : -1);
        if (to >= 0 && to < views) go(to);
      }}
    >
      {/* biome-ignore lint/a11y/noStaticElementInteractions: it only scrolls; every word and number in it is a button of
          its own, and the keys are the reader's. */}
      <div
        ref={viewport}
        className="pager-viewport"
        tabIndex={-1}
        onScroll={(e) => {
          const el = e.currentTarget;
          // A new width not measured yet: the measure puts the slides back where they were.
          if (widthOf(el) !== width.current) return;
          restSoon();
          const i = Math.max(0, Math.min(views - 1, Math.round(-el.scrollLeft / width.current)));
          if (i === middle.current) return;
          const now = performance.now();
          if (now - turned.current < QUICK_MS) leafing();
          turned.current = now;
          turnBack(i < middle.current);
          // The slide turned away from becomes inert, which would throw the focus in it out of the pages.
          const focused = document.activeElement;
          if (focused !== el && el.contains(focused)) el.focus({ preventScroll: true });
          middle.current = i;
          setView(i);
        }}
        onScrollEnd={rest}
        // Not as soon as it is down: a tap leaves a turn on its way.
        onTouchMove={hold}
        // The mouse drags the page as a finger does; a finger and a pen scroll it.
        onPointerDown={(e) => {
          if (e.pointerType !== "mouse" || e.button !== 0) return;
          drag.current = {
            x: e.clientX,
            left: 0,
            from: 0,
            moving: false,
            at: e.timeStamp,
            speed: 0,
          };
        }}
        onPointerMove={(e) => {
          const held = drag.current;
          if (!held) return;
          // Let go outside the window.
          if (!e.buttons) return endDrag(e, true);
          const el = e.currentTarget;
          if (!held.moving) {
            if (Math.abs(e.clientX - held.x) < DRAG_PX) return;
            held.moving = true;
            // The mouse may take the pages before the last turn has come halfway.
            held.from = heading.current ?? middle.current;
            hold();
            el.style.scrollSnapType = "none";
            held.left = el.scrollLeft;
            el.setPointerCapture(e.pointerId);
          }
          const left = held.left - (e.clientX - held.x);
          // To the right turns forward.
          const moved = el.scrollLeft - left;
          held.speed = moved / Math.max(1, e.timeStamp - held.at);
          held.at = e.timeStamp;
          el.scrollLeft = left;
        }}
        onPointerUp={endDrag}
        onPointerCancel={(e) => endDrag(e, true)}
        onDragStart={(e) => e.preventDefault()}
      >
        {Array.from({ length: views }, (_, i) => (
          // biome-ignore lint/suspicious/noArrayIndexKey: the slides are the views, which never move.
          <Slide key={i} view={i} step={step} shown={i === view}>
            {Math.abs(i - drawn) <= 1 && (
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
        ))}
      </div>
      {/* Says where a turn ended. The pages passed on the way, and all the words of the one it ended on, are not said. */}
      <p className="sr-only" aria-live="polite">
        {t("page", {
          page: formatNumber(viewOf(page.page, step) === still ? page.page : firstOf(still, step)),
        })}
      </p>
    </section>
  );
}
