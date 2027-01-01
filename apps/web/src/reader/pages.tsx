import {
  type ComponentProps,
  type CSSProperties,
  type RefObject,
  useEffect,
  useEffectEvent,
  useLayoutEffect,
  useReducer,
  useRef,
  useState,
} from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { formatNumber } from "@/lib/format";
import { askAtOnce } from "./chrome-parts";
import { offlineCache, readData, takeEarly } from "./data";
import { LINES_AFTER_MS } from "./late";
import { Mushaf } from "./mushaf";
import { askedFirst, forgetLeft } from "./opening";
import {
  askAnew,
  decodeImage,
  isPrepared,
  LeftBehind,
  lineImage,
  preparedLines,
  preparePage,
  within,
} from "./prepare";
import { cachedPlainPage, loadPlainPage, plainFontKept } from "./qcf";
import { QUICK_MS, SETTLE_MS } from "./turns";
import type { ReaderPage } from "./types";

// How long a page waits for its font before it is drawn from its line images instead: about what the images
// themselves take on a slow connection. The font goes on loading, for the next time the page is prepared.
const FONT_WAIT_MS = 2500;

// For the page the reader opens on, the first one prepared: how long it waits for its font alone, and the priority of
// the line images it asks for then. See [prepare].
let opening: { alone: number; images?: "high" } | undefined = { alone: LINES_AFTER_MS };

/**
 * Prepares page [number] with its font, or its line images when the font does not come in time.
 *
 * The page the reader opens on, on a visit that has not kept its font, does not wait that long: once the font is
 * late (late.ts) the line images are asked for too, by the page's first script (boot.tsx) or else here, and
 * whichever is ready first draws the page. The pages after it are fetched ahead of the reader (pager.tsx,
 * Continuous), their fonts with them, so they never wait.
 */
function prepare(number: number, priority: RequestPriority) {
  const first = opening;
  opening = undefined;
  // The font's address needs only the page's number: it downloads alongside the page's data, not after it. An
  // installed mushaf is the exception: its pages carry their line images and take the font only when it is kept
  // already (prepare.ts), so a download would go to waste on every page.
  const early = Promise.resolve(installedHint(number)).then((yes) =>
    yes ? undefined : loadPlainPage(number, priority),
  );
  early.catch(() => {});
  const data = readData<ReaderPage>(`page/${number}`, undefined, priority);
  const inTime = first
    ? (takeEarly(`lines/${number}`) ?? data.then(() => within(early, first.alone)))
    : Promise.resolve();
  inTime.catch(() => {});
  return data.then(async (page) => {
    installed = page.lines.some((line) => line.image);
    const race = first && !(await plainFontKept(number));
    const font = () => {
      const loading = early.then((face) => face ?? loadPlainPage(number, priority));
      if (!race) return fontInTime(number, loading);
      const images = inTime.then(
        () => new Promise<never>(() => {}),
        () => imagesFirst(page, first.images),
      );
      return within(Promise.race([loading, images]), Math.max(FONT_WAIT_MS, 2 * first.alone));
    };
    return preparePage(page, { font, kept: plainFontKept, decode: decodeImage });
  });
}

/** The pages around the reader, as long as a view loads them in turn ([loadInTurn]). */
let nearby: Set<number> | undefined;

/** The pages on their way that something else than the turning of pages waits for, wherever the reader is ([loadPage]). */
const wanted = new Set<number>();

/**
 * [loading], the font of page [number], within [FONT_WAIT_MS]. A page that the reader has left behind by then is given up
 * instead ([LeftBehind]): the line images that would draw it are more than the font, and the page they went on to would
 * have to wait for both. It is asked for anew if they come back to it, and its font goes on loading until then.
 */
function fontInTime<T>(number: number, loading: Promise<T>) {
  return within(loading, FONT_WAIT_MS).catch((error) => {
    if (!nearby || nearby.has(number) || awaited === number || wanted.has(number)) throw error;
    throw new LeftBehind();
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

/** Every line image of [page] decoded. */
const decodeImages = (page: ReaderPage, priority?: RequestPriority, came?: () => void) =>
  Promise.all(
    page.lines
      .filter((line) => !line.empty)
      .map((line) => decodeImage(lineImage(page, line), priority).then(came)),
  );

/** Rejects once every line image of [page] is decoded, so that they draw it; never settles if one fails. */
function imagesFirst(page: ReaderPage, priority?: "high") {
  return decodeImages(page, priority).then(
    () => Promise.reject(new Error("The line images came first")),
    () => new Promise<never>(() => {}),
  );
}

// How long the neighbours of the opening page wait for the rest of it at the most: see [whenOpened].
const REST_WAIT_MS = 3000;
let letters: Promise<unknown> | undefined;
let whole: Promise<void> | undefined;
let opened = false;

/**
 * Asks for the font of what the reader opens on, which only the stylesheet names, once the page is ready and before it
 * is drawn: that of the ayah numbers for the mushaf, whose words have a font of their own, or that of its text. The host
 * answers in the order it is asked, and what is written around the page asks for the interface font, 157 KB, as soon as
 * the browser lays it out: the numbers belong to the page, and showed nothing until all had come.
 */
export function askForLetters(family: "Markers" | "Hafs") {
  letters ??= document.fonts.load(`1em ${family}`).catch(() => {});
}

/**
 * Settles when what the reader opened on is whole, its ayah numbers and its controls included, and what they tapped
 * meanwhile is here, so that what comes next may load: the fonts of the three pages around, asked for in the same moment,
 * kept the numbers away for two seconds on a slow connection.
 */
export function whenOpened() {
  whole ??= within(Promise.all([letters, askAtOnce()]), REST_WAIT_MS).then(askedFirst, askedFirst);
  return whole.then(() => {
    opened = true;
  });
}

/**
 * Loads page [number] for a reader who opened on the listening screen, which shows only its text, and may go back to the
 * mushaf at once. It is asked for before the screen is drawn, whose names and numbers are written in fonts several times
 * larger, and it belongs to what the reader opened on: the pages around it wait for it ([whenOpened]).
 *
 * Nobody waits for it while the screen is open, and on 3G its line images, larger than its font, only kept it back: they
 * are asked for later than those of another opening page. Then not at the low priority of images: Chrome keeps these to
 * itself on a slow connection while a font host that does not answer has its other requests.
 */
export function prepareReturn(number: number) {
  opening = { alone: 4000, images: "high" };
  letters = Promise.allSettled([letters, loadPage(number)]);
}

/**
 * [whenOpened], for a view of pages to draw by. A reader who turns the page before that has the page they turn to
 * loaded at once.
 */
export function useOpened() {
  const [done, set] = useState(opened);
  useEffect(() => {
    if (!done) whenOpened().then(() => set(true));
  }, [done]);
  return done;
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
  const page = request(number, "auto");
  wanted.add(number);
  const here = () => wanted.delete(number);
  page.then(here, here);
  return page;
}

/** [loadPage] for a reader who turns to page [number], and waits for it: see [loadInTurn]. */
export function loadAwaited(number: number) {
  awaited = number;
  return request(number, "auto");
}

/** The reader leafs on from the page they waited for, and the one they stop on is not asked for yet. */
export function leaveAwaited() {
  awaited = 0;
}

/** Warms page [number] (its data and its font) at a low priority, for a page the reader is likely to turn to. */
export function prefetchPage(number: number) {
  if (Number.isInteger(number) && number >= 1 && number <= 604)
    request(number, "low").catch(() => {});
}

/** The [loadInTurn] on their way: they have pages to ask for that [cache] does not know yet. */
const inTurn = new Set<Promise<void>>();

/** Settles when every page asked for so far is complete or has failed, those that wait for their turn included. */
export const pagesSettled = () => Promise.allSettled([...cache.values(), ...inTurn]);

/** Whether a page is on its way, or waits for its turn. */
export const pagesComing = () => cache.size > ready.size || inTurn.size > 0;

// The page that the reader turned to last, or waits to turn to, and longer than such a turn takes to be drawn once the
// page is here. It may not be drawn at all: the reader may have gone elsewhere meanwhile.
let awaited = 0;
const TURN_MS = 500;

// The groups that a view mounts: the page read, and one on each side. Those after them are only warmed.
const MOUNTED = 3;

/**
 * Loads [groups] of pages one after another, each once the one before it is here or has failed, until the reader has
 * [left]. [reached] is told the last group asked for.
 *
 * Asked for together they share a slow connection, and the page the reader turns to next comes as late as the last.
 * They are, in two cases. Where one group at most is still to be asked for there is nothing to put in order, which is
 * every turn of a reader who has the pages around: to wait for a page on its way would cost a round trip at each quick
 * turn. And once a page had to do without its font: where the host of the fonts does not answer, each of them would
 * take [FONT_WAIT_MS] after the other.
 */
export function loadInTurn(
  groups: number[][],
  reached: (group: number) => void,
  left: AbortSignal,
) {
  nearby = new Set(groups.flat());
  const gone = new Promise<void>((resolve) => {
    left.addEventListener("abort", () => resolve(), { once: true });
  });
  // The reader is there: nobody waits for that page any more.
  if (groups[0]?.includes(awaited)) awaited = 0;
  const ask = (group: number[], priority: RequestPriority) =>
    Promise.allSettled(group.map((number) => request(number, priority)));
  /**
   * The groups from [first] on at once. Those that the view mounts come in the order of their pages: the one behind has
   * no turn to wait for here, and its line images come as soon as they can.
   */
  const askRest = async (first: number) => {
    reached(groups.length - 1);
    const mounted = groups.slice(first, MOUNTED).sort(([a = 0], [b = 0]) => a - b);
    const warmed = groups.slice(Math.max(first, MOUNTED));
    await Promise.all([
      ...mounted.map((group) => ask(group, "auto")),
      ...warmed.map((group) => ask(group, "low")),
    ]);
  };
  const load = async () => {
    const missing = groups.filter((group) => group.some((number) => !cache.has(number)));
    if (missing.length < 2) return askRest(0);
    for (const [i, group] of groups.entries()) {
      if (left.aborted) return;
      reached(i);
      const pages = await ask(group, i < MOUNTED ? "auto" : "low");
      if (left.aborted) return;
      if (pages.some((page) => page.status === "fulfilled" && !preparedLines(page.value)))
        return askRest(i + 1);
      // A reader who waited for this page is about to leave. What comes next is not the page behind them, which the one
      // after would have to share the connection with.
      if (i && group.includes(awaited)) await within(gone, TURN_MS).catch(() => {});
    }
  };
  // A page on a dead connection may take minutes to fail: a reader who has left it behind does not wait for it, and
  // neither does what is loaded after the pages.
  const run = Promise.race([load(), gone]);
  inTurn.add(run);
  void run.finally(() => inTurn.delete(run));
  return run;
}

/**
 * [loadInTurn] for the pages around the one read, the likeliest first, while [on]. Answers whether a page has had its
 * turn, and a [Slot] may load it.
 */
export function useInTurn(groups: number[][], on: boolean) {
  const order = JSON.stringify(
    groups.map((group) => group.filter((number) => number >= 1 && number <= 604)),
  );
  const [at, set] = useState({ order, group: -1 });
  // Also while nothing new is loaded, for a reader who leafs on: see [fontInTime].
  useEffect(() => {
    nearby = new Set(JSON.parse(order).flat());
  }, [order]);
  useEffect(() => {
    if (!on) return;
    const left = new AbortController();
    void loadInTurn(JSON.parse(order), (group) => set({ order, group }), left.signal);
    return () => left.abort();
  }, [order, on]);
  useEffect(
    () => () => {
      nearby = undefined;
    },
    [],
  );
  const reached = at.order === order ? at.group : -1;
  return (number: number) => groups.slice(0, reached + 1).some((group) => group.includes(number));
}

/** Page [number] if it is complete already, without waiting. */
export function loadedPage(number: number) {
  const page = ready.get(number);
  return page && drawable(page) ? page : undefined;
}

/**
 * Every line image of [page] decoded. Memorization draws a page from its line images always, clipping each word out
 * of its line (ink.tsx), and a page prepared with its font has not fetched them: a mask that fails to load would
 * leave its words blank without a word. A page prepared with its images has them decoded already.
 */
const decoded = new WeakSet<ReaderPage>();
export const hasImages = (page: ReaderPage) =>
  decoded.has(page) || (isPrepared(page) && !preparedLines(page));
const decodedLines = new WeakMap<ReaderPage, Promise<void>>();
// No image for this long most often means that the connection is gone, which a browser may not notice for minutes.
const STALL_MS = 30_000;
/**
 * The images that stalled, still on their way: the connection may be that slow, and nothing tells how much of an image
 * has come. So they may draw the page until it is asked for again.
 */
const stalled = new WeakMap<ReaderPage, Promise<void>>();
export function decodeLines(page: ReaderPage, priority?: RequestPriority) {
  // The race of the page the reader opens on ([prepare]) is over: these images would win it from the font of the first
  // page seen in reading.
  opening = undefined;
  if (hasImages(page)) return Promise.resolve();
  let pending = decodedLines.get(page);
  if (!pending) {
    if (stalled.delete(page)) askAnew(page);
    pending = new Promise((resolve, reject) => {
      let timer: ReturnType<typeof setTimeout>;
      let over = false;
      const end = () => {
        over = true;
        clearTimeout(timer);
      };
      const wait = () => {
        clearTimeout(timer);
        if (over) return;
        timer = setTimeout(() => {
          end();
          stalled.set(page, images);
          reject(new Error("The line images stalled"));
        }, STALL_MS);
      };
      wait();
      const images: Promise<void> = decodeImages(page, priority, wait).then(() => {
        // The page is drawn from the address asked for last.
        if (over && stalled.get(page) !== images) throw new Error("Asked for again");
        decoded.add(page);
      });
      images.then(resolve, reject).finally(end);
    });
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
  // Those that stalled may still come by themselves. «استمع وردّد» over this page asks for them again, so each time this
  // is drawn, as when that closes, it looks for the request to follow.
  useEffect(() => {
    if (!failed) return;
    let current = true;
    (decodedLines.get(page) ?? stalled.get(page))?.then(
      () => current && setResult({ page, failed: false }),
      () => {},
    );
    return () => {
      current = false;
    };
  });
  return {
    ready: hasImages(page) || settled?.failed === false,
    failed,
    // Forgetting the failure runs the effect again.
    retry: () => setResult(undefined),
  };
}

export function Retry({ retry }: { retry: () => void }) {
  const t = useFirstTranslations("Reader");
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

/** What every page of a view is drawn with. */
export type PageProps = Omit<ComponentProps<typeof Mushaf>, "page">;

/**
 * What is selected, recited and heard, where [page] has it: the pages around it are not built again for an ayah they do
 * not show (mushaf.tsx), as those of the text column are not (study/text-column.tsx).
 */
export function onPage(
  page: Pick<ReaderPage, "ayahs" | "words">,
  { selected, last, playing, repeatFrom, repeatTo, voice }: Partial<PageProps>,
) {
  const has = (from?: number, to = from) =>
    page.ayahs.some(({ key }) => from && to && from <= key && key <= to);
  const tinted = has(selected, last);
  const repeats = has(repeatFrom, repeatTo);
  return {
    selected: tinted ? selected : undefined,
    last: tinted ? last : undefined,
    playing: has(playing) ? playing : undefined,
    repeatFrom: repeats ? repeatFrom : undefined,
    repeatTo: repeats ? repeatTo : undefined,
    voice: voice && page.words.some(({ key }) => key === voice.key) ? voice : undefined,
  };
}

/**
 * One page of the continuous view or the turning pages (pager.tsx): the reader's own page when [page] is it,
 * otherwise the page loaded here. The same component draws both, so a page stays mounted as the reader scrolls or
 * turns onto it or past it: no fade replayed, no page drawn again. The reader's own page is loaded here as well where
 * it was read as text until now, without what draws it (reader.tsx `drawsPage`); one that comes from memorization shows
 * the line images it has until then (lines.ts). A page that is not here yet stands as a blank one with its number, which
 * is all there is without [load], while the reader flings past it. [onLoaded] tells the view that the page arrived here,
 * after a retry for instance, where the reader's own request for it failed.
 */
export function Slot({
  number,
  page,
  load,
  onLoaded,
  ...props
}: PageProps & { number: number; page: ReaderPage; load: boolean; onLoaded: () => void }) {
  const arrived = useEffectEvent(onLoaded);
  const own = page.page === number && isPrepared(page) ? page : undefined;
  const [loaded, set] = useState(() => own ?? loadedPage(number));
  const [failed, fail] = useState(false);
  // Keep the reader's page once the reader moves on: the slot goes on drawing it from its own state, not from a
  // fresh load that would show the placeholder for a frame and mount the page again.
  if (own && loaded !== own) {
    set(own);
    // The reader loaded it after all: whatever failed here earlier is over.
    if (failed) fail(false);
  }
  const shown = own ?? (loaded?.page === number ? loaded : undefined);
  useEffect(() => {
    if (shown || failed || !load) return;
    let current = true;
    request(number, "auto").then(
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
  // The line images of a page that comes from memorization stand in for it, also when the reader has moved on before its
  // font is here.
  const images = page.page === number && hasImages(page) ? page : undefined;
  const [kept, keep] = useState(images);
  if (images && kept !== images) keep(images);
  const drawn = shown ?? images ?? (kept?.page === number ? kept : undefined);
  if (drawn) return <Mushaf {...props} {...onPage(drawn, props)} page={drawn} />;
  if (failed) return <Retry retry={() => fail(false)} />;
  // A blank page: its frame and lines are the stylesheet's (reader.css), as those of the slides that hold nothing yet.
  return <p className="mushaf page-placeholder">{formatNumber(number)}</p>;
}

// The room between two pages of the vertical view, as a fraction of the page's width: a thin margin, as in a
// bound mushaf, rather than a window's height.
const GAP = 0.03;

/**
 * The vertical view's slots: each as high as its page and a small gap, the page as large as the stage would lay it out
 * alone ([page], the probe's box, in a window [window] pixels high). A page that fits in the window never takes a slot
 * higher than it, so that it stands there whole. One that is [tall]er, enlarged to the width beside the rails
 * (page-size.tsx), is scrolled through. [room] is what a slot leaves of the window, shared above the first page and
 * below the last.
 */
export function pageSize(window: number, page: { width: number; height: number }) {
  const tall = page.height > window;
  const whole = Math.round(page.height + page.width * GAP);
  const slot = Math.max(1, tall ? whole : Math.min(window, whole));
  return { slot, width: page.width, room: Math.max(0, window - slot), tall };
}

/**
 * How far into a [slot] higher than the window the window's top goes, to show the lines from [top] to [bottom] of its
 * page (an ayah, a word), of which the last [foot] pixels are under a bar: the lines in the middle, or their beginning
 * under the line above when they are too many. Never out of the slot, or the page beside it would be the one read.
 */
export function revealIn(
  window: number,
  slot: number,
  { top, bottom }: { top: number; bottom: number },
  foot: number,
) {
  const free = window - foot - (bottom - top);
  return Math.max(0, Math.min(slot - window, top - Math.max(free / 2, window / 8)));
}

/**
 * Scrolls [el] to the words of page [n] that [wanted] picks, on the page that takes [height] pixels of it from [start]
 * and is higher than the window. Whether the page has such words.
 */
function showWords(
  el: HTMLElement,
  { n, start, height }: { n: number; start: number; height: number },
  wanted: (word: number) => boolean,
  glide: boolean,
) {
  const lines = [...el.querySelectorAll<HTMLElement>(`[data-page="${n}"] [data-word]`)]
    .filter((word) => wanted(Number(word.dataset.word)))
    .map((word) => word.getBoundingClientRect());
  if (!lines.length) return false;
  const box = el.getBoundingClientRect();
  const foot = Number.parseFloat(getComputedStyle(el).scrollPaddingBottom) || 0;
  const top = Math.min(...lines.map((line) => line.top)) - box.top;
  const bottom = Math.max(...lines.map((line) => line.bottom)) - box.top;
  // While it glides, what is in sight stays where it is.
  if (glide && top >= 0 && bottom <= el.clientHeight - foot) return true;
  const within = { top: top + el.scrollTop - start, bottom: bottom + el.scrollTop - start };
  el.scrollTo({
    top: start + revealIn(el.clientHeight, height, within, foot),
    behavior:
      glide && !matchMedia("(prefers-reduced-motion: reduce)").matches ? "smooth" : "instant",
  });
  return true;
}

const ofAyah = (key?: number) => (word: number) => Math.floor(word / 1000) === key;

/**
 * The page that stands on the stage by itself, the reader turning it. Enlarged it is taller than the window, and the
 * stage scrolls: it opens at the ayah recited or selected on it and goes on with the recitation, as [Continuous] does.
 */
export function Alone({ page, jump, ...props }: PageProps & { page: ReaderPage; jump: number }) {
  const here = useRef<HTMLSpanElement>(null);
  const landed = useRef<number>(undefined);
  const [, drawn] = useReducer((times: number) => times + 1, 0);
  const { playing, selected } = props;
  const reveal = (key: number | undefined, glide = false) => {
    const el = here.current?.closest<HTMLElement>(".zoomed");
    if (!el) return false;
    return showWords(el, { n: page.page, start: 0, height: el.scrollHeight }, ofAyah(key), glide);
  };
  // Once for each place asked for, when the page is drawn: its words say where the ayah is. A page that was still
  // coming draws itself alone, and says so ([drawn]).
  useLayoutEffect(() => {
    if (landed.current === jump || !here.current?.parentElement?.querySelector("[data-word]"))
      return;
    landed.current = jump;
    if (!reveal(playing)) reveal(selected);
  });
  const follow = useEffectEvent(() => reveal(playing, true));
  // biome-ignore lint/correctness/useExhaustiveDependencies: each ayah the voice reaches, and nothing else, moves the page.
  useEffect(() => {
    follow();
  }, [playing]);
  return (
    <>
      <span ref={here} hidden />
      <Slot number={page.page} page={page} load onLoaded={drawn} {...props} />
    </>
  );
}

/**
 * Where the scroller goes, in slots from the first, when the window changes from one that shows pages whole to one
 * they are taller than, or back (a phone that turns): [at] the place it had, [page] the one in its middle. That page
 * stays the one read: from its top at the least, or whole.
 */
export function turnedPlace({ at, page }: { at: number; page: number }, tall: boolean) {
  return tall ? Math.max(page - 1, at) : page - 1;
}

/**
 * The pages a window [window] pixels high shows at [top] over slots [slot] pixels high: the first and the last,
 * partly or whole, and the one at its middle, which is the page the reader is on.
 */
export function pagesInView(top: number, window: number, slot: number) {
  const clamp = (n: number) => Math.max(1, Math.min(604, n));
  const room = Math.max(0, window - slot);
  // Slot n spans [room / 2 + (n - 1) * slot, room / 2 + n * slot) of the content.
  const at = (y: number) => Math.floor((y - room / 2) / slot) + 1;
  return [clamp(at(top + 1)), clamp(at(top + window - 1)), clamp(at(top + window / 2))] as const;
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

export interface AutomaticScroll {
  speed: number;
  paused: boolean;
  pause: () => void;
  next?: (signal: AbortSignal) => void;
  /** Whether more text is still to come under the last line: the scroll waits at the end for it. */
  more?: () => boolean;
}

/**
 * The same clock and interruptions for both mushafs. A page takes its minute whatever its height: that of a [slot] of
 * the vertical view or of the page being read in the text column, or else the text mushaf's article alone. The text
 * scrolls in the whole window or only in the pane beside the printed page.
 */
export function useAutoScroll(
  ref: RefObject<HTMLElement | null>,
  auto?: AutomaticScroll,
  slot?: RefObject<number>,
  panes?: boolean,
) {
  const running = Boolean(auto && !auto.paused);
  // Read on every frame, so a change of pace never restarts the scroll.
  const speed = useRef(auto?.speed ?? 1);
  useEffect(() => {
    speed.current = auto?.speed ?? 1;
  }, [auto?.speed]);
  const pause = useEffectEvent(() => auto?.pause());
  const more = useEffectEvent(() => auto?.more?.() === true);
  const end = useEffectEvent((signal: AbortSignal) => {
    if (auto?.next) auto.next(signal);
    else pause();
  });
  useEffect(() => {
    const content = ref.current;
    if (!content || !running) return;
    const el = content.closest<HTMLElement>(panes ? ".text-pane" : ".reader-text") ?? content;
    const controller = new AbortController();
    let frame = 0;
    let previous: number | undefined;
    let position = el.scrollTop;
    let expected = el.scrollTop;
    const step = (now: number) => {
      // The slider, a link or a resize moved the scroller: go on from where it is now.
      if (Math.abs(el.scrollTop - expected) >= 1) position = el.scrollTop;
      const limit = el.scrollHeight - el.clientHeight;
      if (position >= limit - 0.5 && !more()) {
        end(controller.signal);
        return;
      }
      if (previous !== undefined)
        position = Math.min(
          limit,
          position +
            autoScrollDistance(
              slot?.current ?? content.scrollHeight,
              speed.current,
              now - previous,
            ),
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
      [
        window,
        "keydown",
        (e: KeyboardEvent) => {
          // Keys meant for a control are not the reader taking the page back: Space presses a button, the arrows,
          // Home and End move the page slider.
          if (
            e.target instanceof Element &&
            (e.target.closest("input,textarea,[role=slider]") ||
              (e.key === " " && e.target.closest("button,a,[role=button]")))
          )
            return;
          if (scrollKeys.has(e.key)) pause();
        },
      ],
      [document, "visibilitychange", () => document.hidden && pause()],
    ];
    for (const [target, type, listener] of listeners)
      target.addEventListener(type, listener as EventListener, { passive: true });
    return () => {
      controller.abort();
      cancelAnimationFrame(frame);
      for (const [target, type, listener] of listeners)
        target.removeEventListener(type, listener as EventListener);
    };
  }, [running, ref, slot, panes]);
}

// The speed is measured over at least this long, so one uneven frame does not make a fling.
const SAMPLE_MS = 50;

/**
 * Scroll through 604 fixed-size slots while keeping only the current and two adjacent pages mounted.
 *
 * An [enlarged] page (page-size.tsx) is taller than the window. A page asked for then opens at its top, or at the ayah
 * selected, recited or heard on it, and the recited ayah is brought into sight as the voice goes on down the page.
 *
 * Each mounted page is a [Slot] keyed by its number, so crossing into the next page moves the window by one slot
 * instead of drawing all three again. A fling past many pages loads none of them: the slots show their numbers, and
 * the page reached is reported to the reader, and loaded, once the scroll slows down. Otherwise a fling over a
 * hundred pages would queue a hundred pages of line images ahead of the one the reader stops on. Once it settles,
 * the pages around are loaded in turn ([useInTurn]): the next one in the direction of travel, the one behind, and the
 * one after the next, so a reader's own pace never meets a page that is still loading.
 *
 * The automatic scroll moves the same scroller, one animation frame at a time, so the slots, the three mounted pages
 * and the page reported to the reader stay exactly what a reader's own scrolling gives. Its position is kept as a
 * fraction of a pixel: a browser that rounds `scrollTop` would otherwise never move at 0.5× on a small screen. The
 * reader takes over by dragging, the wheel, the scrollbar or a scrolling key, which pauses it; so
 * do reaching the end of page 604 and leaving the tab. It never starts or resumes by itself. Reduced motion does not
 * stop it: the reader asked for it, and it moves no faster than reading.
 *
 * @param auto the automatic scroll runs at `speed` pages a minute unless `paused`; the reader shows this view
 *   whatever the direction preference while it runs.
 * @param jump counts the pages asked for elsewhere (the slider, the index, a key): each brings the scroller to [page],
 *   even when that is the page the reader already had while the scroll had moved on.
 */
export function Continuous({
  page,
  onScrollTo,
  jump,
  auto,
  enlarged,
  ...props
}: PageProps & {
  page: ReaderPage;
  onScrollTo: (n: number) => void;
  jump: number;
  /** The page takes the width between the rails rather than the height of the window. */
  enlarged: boolean;
  auto?: AutomaticScroll;
}) {
  const t = useFirstTranslations("Reader");
  const ref = useRef<HTMLDivElement>(null);
  const probe = useRef<HTMLDivElement>(null);
  // The height of a slot and the width of its page, measured on the probe (pageSize): 0 until then.
  const [size, setSize] = useState({ slot: 0, width: 0, room: 0, tall: false });
  const slot = useRef(0);
  const restore = useRef<number | null>(null);
  // The page that has just been asked for, or that the window turned on, until it has been brought to its ayah.
  const landing = useRef<number>(undefined);
  const [, drawn] = useReducer((times: number) => times + 1, 0);
  // The reader's place in pages from the first, the part of a page scrolled included, the page in the middle of the
  // window there, and the scroller's height it was read at. A scroller that grows taller near the end has its position cut short by the browser before the
  // resize is measured: the scroll that reports it is not the reader's, and leaves this place alone.
  const place = useRef({ at: page.page - 1, page: page.page, height: 0 });
  const [center, set] = useState(page.page);
  // The reader scrolled to [center] from the page after it, and is likely to go on that way.
  const [back, turnBack] = useState(false);
  // The pages in view, partly or whole: the others are inert, so the keyboard never reaches, and scrolls to, a page
  // above or below the window. A page partly in view keeps its words for the pointer and the keyboard alike.
  const [inView, setInView] = useState<[number, number]>([page.page, page.page]);
  const target = useRef(page.page);
  // The page last reported to the reader, which may lag behind [target] during a fling.
  const reported = useRef(page.page);
  const [flinging, fling] = useState(false);
  const sample = useRef({ top: 0, time: 0 });
  const settle = useRef(0);
  useEffect(() => () => clearTimeout(settle.current), []);
  const report = useEffectEvent((n: number) => {
    if (n === reported.current) return;
    reported.current = n;
    onScrollTo(n);
  });
  const around = useOpened();
  useEffect(() => {
    if (!flinging) report(center);
  }, [center, flinging]);
  const on = back ? -1 : 1;
  const mayLoad = useInTurn(
    [[center], [center + on], [center - on], [center + 2 * on]],
    around && !flinging,
  );
  useAutoScroll(ref, auto, slot);
  useLayoutEffect(() => {
    const el = ref.current;
    const page = probe.current;
    if (!el || !page) return;
    let tall = false;
    const measure = () => {
      const next = pageSize(el.clientHeight, page.getBoundingClientRect());
      if (next.tall !== tall) {
        place.current.at = turnedPlace(place.current, next.tall);
        if (next.tall) landing.current = place.current.page;
      }
      tall = next.tall;
      // The page read stays in place whatever the new size of the slots. Restored once the spacer has its new
      // height (below): set here, against the old one, a position past it would be cut short as well.
      restore.current = place.current.at;
      place.current.height = el.clientHeight;
      slot.current = next.slot;
      setSize(next);
    };
    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(el);
    observer.observe(page);
    return () => observer.disconnect();
  }, []);
  useLayoutEffect(() => {
    const el = ref.current;
    const at = restore.current;
    if (!el || at === null || !size.slot) return;
    restore.current = null;
    el.scrollTop = at * size.slot;
    sample.current = { top: el.scrollTop, time: performance.now() };
  }, [size]);
  const jumped = useRef(jump);
  useLayoutEffect(() => {
    const el = ref.current;
    const asked = jump !== jumped.current;
    jumped.current = jump;
    // The page this view reported arrives late, the reader having scrolled on meanwhile: only a page asked for
    // elsewhere (the slider, the index, a link) moves the scroller, back to it too where it had scrolled on in it.
    if (!el || (!asked && (page.page === target.current || page.page === reported.current))) return;
    // From there the reader goes on forward. After a key's turn back too the pages it passed are here already, and the
    // one behind is the first to load.
    turnBack(false);
    target.current = page.page;
    reported.current = page.page;
    el.scrollTop = (page.page - 1) * slot.current;
    landing.current = page.page;
    // A jump is no fling: measure the speed from here.
    sample.current = { top: el.scrollTop, time: performance.now() };
    set(page.page);
  }, [page.page, jump]);
  const { slot: height, width, room, tall } = size;
  /** Brings the words of page [n] that [wanted] picks into sight, on a page taller than the window. */
  const reveal = (n: number, wanted: (word: number) => boolean, glide = false) => {
    const el = ref.current;
    if (!el || !tall) return false;
    return showWords(el, { n, start: (n - 1) * height, height }, wanted, glide);
  };
  // After the effects that move the scroller, and again once the page they moved it to is drawn: its words say where
  // the ayah is.
  useLayoutEffect(() => {
    const n = landing.current;
    if (n === undefined || !height) return;
    if (tall && !ref.current?.querySelector(`[data-page="${n}"]`)) return;
    landing.current = undefined;
    if (!tall) return;
    const { voice, selected, playing } = props;
    if (voice && reveal(n, (word) => word === voice.key)) return;
    // The recited ayah first: the one selected before the recitation keeps its tint, and may be further down.
    if (reveal(n, ofAyah(playing))) return;
    reveal(n, ofAyah(selected));
  });
  const followRecited = useEffectEvent(() => {
    if (!auto) reveal(target.current, ofAyah(props.playing), true);
  });
  // biome-ignore lint/correctness/useExhaustiveDependencies: each ayah the voice reaches, and nothing else, moves the page.
  useEffect(() => followRecited(), [props.playing]);
  return (
    <>
      {/* A page as the stage would lay it out alone, invisible: its size sets the slots' (pageSize). */}
      <div
        aria-hidden="true"
        className="continuous-probe"
        data-enlarged={enlarged ? "" : undefined}
      >
        <div className="mushaf" ref={probe} />
      </div>
      <div
        className="absolute inset-0 overflow-y-auto overscroll-contain"
        data-continuous={tall ? "tall" : ""}
        ref={ref}
        onScroll={(e) => {
          const el = e.currentTarget;
          // A resize not measured yet (place): the measure puts the reader back where they were.
          if (!slot.current || el.clientHeight !== place.current.height) return;
          forgetLeft();
          place.current.at = el.scrollTop / slot.current;
          const now = performance.now();
          const last = sample.current;
          if (now - last.time >= SAMPLE_MS) {
            const moved = el.scrollTop - last.top;
            sample.current = { top: el.scrollTop, time: now };
            if (Math.abs(moved) / (now - last.time) > slot.current / QUICK_MS) {
              clearTimeout(settle.current);
              fling(true);
              settle.current = window.setTimeout(() => fling(false), SETTLE_MS);
            }
          }
          const [lo, hi, n] = pagesInView(el.scrollTop, el.clientHeight, slot.current);
          place.current.page = n;
          if (lo !== inView[0] || hi !== inView[1]) setInView([lo, hi]);
          if (n !== target.current) {
            turnBack(n < target.current);
            target.current = n;
            set(n);
          }
        }}
      >
        {/* The 604 slots, and half the room a page leaves in the window above the first and below the last, so that
          every page, the first and the last too, can stand in the middle of the window. Under pages taller than the
          window, the room of the bar at its foot, which would otherwise cover the last lines of the last page. */}
        <div style={{ height: `calc(${604 * height + room}px + var(--pages-foot, 0px))` }} />
        {height > 0 &&
          [center - 1, center, center + 1]
            .filter((n) => n > 0 && n <= 604)
            .map((n) => (
              <div
                key={n}
                className="continuous-slot"
                style={
                  {
                    top: room / 2 + (n - 1) * height,
                    height,
                    "--page-width": `${width}px`,
                  } as CSSProperties
                }
                inert={n < inView[0] || n > inView[1]}
              >
                <button
                  type="button"
                  tabIndex={-1}
                  aria-label={t("bars")}
                  className="absolute inset-0"
                  onClick={props.onToggle}
                />
                <Slot
                  number={n}
                  page={page}
                  load={!flinging && (n === center || mayLoad(n))}
                  onLoaded={() => {
                    // Its ayah is still to be brought into sight, which this view does as it is drawn.
                    if (n === landing.current) drawn();
                    // A page the reader could not load, retried here: the reader takes it once it has come.
                    if (n === target.current && n !== page.page) onScrollTo(n);
                  }}
                  {...props}
                />
              </div>
            ))}
      </div>
    </>
  );
}
