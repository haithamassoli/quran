import { useEffect, useEffectEvent, useLayoutEffect, useRef, useState } from "react";
import { flushSync } from "react-dom";
import { forgetLeft } from "../opening";
import { type AutomaticScroll, Retry, useAutoScroll } from "../pages";
import type { Catalog, ReaderPage } from "../types";
import type { VoiceMark } from "../voice-position";
import { watchFingers } from "./fingers";
import { loadText, pageText } from "./page-text";
import { type Recited, useRecitedInView } from "./recited";
import { revealRow, tinted } from "./text-page";
import { PageText, useHeardInView } from "./text-rows";

const LAST = 604;
// The pages kept around the one being read. A fling meets the end of the text only after three pages in a row.
const ABOVE = 2;
const BELOW = 3;
// The scroll is over, or slow enough to say which page it is on, once it has kept to one for this long.
const SETTLE_MS = 150;

/** A point in the text, [fraction] of the way down [row], where it was laid out, and where the scroller stood then. */
interface Place {
  row: HTMLElement;
  fraction: number;
  at: number;
  scrolled: number;
}

/**
 * The run of pages to show around page [at], out of those [shown] and those [ready] to be: read on both sides as far as
 * the text is here. While the reader scrolls ([still] false) pages only join, those above only once the top is [near]:
 * they push the text down, and the scroll put back in place under a moving finger would stop there. Nothing joins above
 * before two pages stand below, or there would be no room to scroll the page being read back to the top.
 */
export function columnRun(
  at: number,
  shown: readonly [number, number],
  ready: (page: number) => boolean,
  { still, near }: { still: boolean; near: boolean },
): [number, number] {
  let from = at;
  let to = at;
  while (to < Math.min(LAST, at + BELOW) && (to < shown[1] || ready(to + 1))) to++;
  while (from > Math.max(1, at - ABOVE) && (from > shown[0] || ready(from - 1))) from--;
  if (to < Math.min(LAST, at + 2)) from = Math.max(from, shown[0]);
  if (still) return [from, to];
  return [near ? Math.min(from, shown[0]) : shown[0], Math.max(to, shown[1])];
}

/**
 * The text mushaf in one column, the vertical direction of «حركة الصفحات» (native `study/tafsir/TextColumnContent.kt`):
 * each page under the last, below its number, scrolled as one text. Only the pages around the one being read are
 * drawn. As they come and go, and whenever the text above is laid out anew (another width, a font that arrived), the
 * line being read stays where it is.
 *
 * It opens at the top of [page], or at its [selected] ayah, and from there on follows the scroll alone: the reader is
 * told which page is in the middle of the window ([onScrollTo]), and mounts another column for a page asked for
 * elsewhere (reader.tsx).
 */
export function TextColumn({
  page,
  catalog,
  selected,
  last: until,
  playing,
  repeatFrom,
  repeatTo,
  voice,
  marks,
  panes,
  scale,
  auto,
  onScrollTo,
  recited,
}: {
  page: ReaderPage;
  catalog: Catalog;
  selected?: number;
  /** The last ayah of a range a link names, from `selected`; it may be on a later page. */
  last?: number;
  playing?: number;
  /** The first and the last ayah of the passage the recitation repeats. */
  repeatFrom?: number;
  repeatTo?: number;
  voice?: VoiceMark;
  /** The words with a line under them (text-rows.tsx). */
  marks?: (key: number) => number[];
  /** It scrolls in the pane beside the drawn page. */
  panes: boolean;
  scale: number;
  auto?: AutomaticScroll;
  onScrollTo: (page: number) => void;
  recited: Recited;
}) {
  const root = useRef<HTMLDivElement>(null);
  const [pages, setPages] = useState([page]);
  // The page next to those shown that could not be read.
  const [failed, fail] = useState<number>();
  // The height of the page being read, which the automatic scroll takes a minute for.
  const height = useRef(0);
  const again = useRef(() => {});
  // Told before the text goes to an ayah of a page.
  const aim = useRef((_page: number) => {});
  // Where the column stood when a rotation took it to another scroller.
  const left = useRef<{ at: number; place?: Place; landed: boolean }>(undefined);
  const last = pages.at(-1)?.page ?? page.page;

  useHeardInView(root, voice);
  useAutoScroll(
    root,
    auto && { ...auto, more: () => last < LAST && failed !== last + 1 },
    height,
    panes,
  );

  const report = useEffectEvent((at: number) => {
    onScrollTo(at);
  });
  const state = useEffectEvent(() => ({
    pages,
    failed,
    scale,
    running: auto !== undefined && !auto.paused,
  }));

  // biome-ignore lint/correctness/useExhaustiveDependencies: the column opens on the first page it was given and is mounted anew for another; only another scroller starts this over.
  useLayoutEffect(() => {
    const content = root.current;
    const scroller = content?.closest<HTMLElement>(panes ? ".text-pane" : ".reader-text");
    if (!content || !scroller) return;
    let live = true;
    let at = left.current?.at ?? page.page;
    // The pages that could not be read: the first of them next to those shown offers to ask again.
    const lost = new Set<number>();
    // Where the scroller stands on the page asked for, until the reader scrolls. A page may be shorter than half a
    // window: the one in the middle is not the one asked for then.
    let landed: number | undefined;
    let laidOut = scale;
    let touching = false;
    let moving = false;
    // The text is gliding to where a key or an ayah sent it: a page put in above it would stop it on the way.
    let gliding = false;
    // The page of the ayah it was sent to: the one being read, also where another reaches the middle.
    let aimed: number | undefined;
    let settling = 0;
    let reporting = 0;
    // A point in the text at the top of the window, and where it was laid out: it tells how far a change of the text
    // above moved what the reader sees, whatever they scrolled in between.
    let place: Place | undefined;

    const article = (n: number) => content.querySelector<HTMLElement>(`[data-page="${n}"]`);
    // Offsets rather than boxes: a pinch may be drawing the text larger than it is laid out.
    const offset = (row: HTMLElement, fraction: number) =>
      row.offsetTop + fraction * row.offsetHeight;
    const top = () =>
      scroller.getBoundingClientRect().top +
      Number.parseFloat(getComputedStyle(scroller).paddingTop) +
      1;
    const note = () => {
      const y = top();
      for (const row of content.querySelectorAll<HTMLElement>("[data-zoom-anchor]")) {
        const box = row.getBoundingClientRect();
        if (box.bottom <= y) continue;
        const fraction = (y - box.top) / Math.max(1, box.height);
        place = { row, fraction, at: offset(row, fraction), scrolled: scroller.scrollTop };
        break;
      }
      height.current = article(at)?.offsetHeight ?? 0;
    };
    const move = (by: number) => {
      if (Math.abs(by) < 1) return;
      scroller.scrollTop += by;
      if (landed !== undefined) landed = scroller.scrollTop;
    };
    /** Puts the text back where it was if it was laid out anew since [place] was noted. */
    const hold = () => {
      const { scale: now } = state();
      if (now !== laidOut) {
        laidOut = now;
        // A step of a gesture has put the line under the fingers back already (use-text-zoom.ts); a size chosen in
        // «العرض» has left the scroller where it was.
        if (scroller.scrollTop !== place?.scrolled) {
          if (landed !== undefined) landed = scroller.scrollTop;
          return;
        }
      }
      if (place?.row.isConnected) {
        move(offset(place.row, place.fraction) - place.at);
      }
    };
    /** Draws what [draw] changes with the page being read where it is. */
    const keep = (draw: () => void) => {
      hold();
      const from = scroller.scrollTop;
      const before = article(at)?.offsetTop ?? 0;
      flushSync(draw);
      const by = (article(at)?.offsetTop ?? before) - before;
      // From where it was, not from where it is: the browser cuts the position short once the text is shorter.
      move(from + by - scroller.scrollTop);
      note();
    };
    const fit = () => {
      const { pages: shown, running } = state();
      const first = shown[0]?.page ?? at;
      const end = shown.at(-1)?.page ?? at;
      const [from, to] = columnRun(at, [first, end], (n) => pageText(n) !== undefined, {
        still: running || !(moving || touching),
        near: scroller.scrollTop < (gliding ? 1 : scroller.clientHeight),
      });
      if (from !== first || to !== end) {
        const next: ReaderPage[] = [];
        for (let n = from; n <= to; n++) {
          const text = shown[n - first] ?? pageText(n);
          if (text) next.push(text);
        }
        keep(() => setPages(next));
      }
      const edge = [to + 1, from - 1].find((n) => lost.has(n));
      if (edge !== state().failed) keep(() => fail(edge));
    };
    const read = () => {
      for (let n = Math.max(1, at - ABOVE); n <= Math.min(LAST, at + BELOW); n++) {
        if (pageText(n) || state().pages.some((shown) => shown.page === n)) continue;
        loadText(n).then(
          () => {
            lost.delete(n);
            if (live) fit();
          },
          () => {
            lost.add(n);
            if (live) fit();
          },
        );
      }
    };
    again.current = () => {
      lost.clear();
      fit();
      read();
    };
    const middle = () => {
      const { pages: shown } = state();
      const end = scroller.scrollHeight - scroller.clientHeight;
      if (shown.at(-1)?.page === LAST && scroller.scrollTop >= end - 1) return LAST;
      const box = scroller.getBoundingClientRect();
      const y = box.top + box.height / 2;
      const found = shown.find((p) => (article(p.page)?.getBoundingClientRect().bottom ?? 0) > y);
      return (found ?? shown.at(-1))?.page ?? at;
    };
    const settle = () => {
      if (touching) return;
      moving = false;
      gliding = false;
      if (aimed !== undefined) {
        // Something else may have scrolled it on in the meantime: the keys in the text, the scrollbar, the voice.
        const page = article(aimed)?.getBoundingClientRect();
        const window = scroller.getBoundingClientRect();
        const there = page && page.bottom > window.top && page.top < window.bottom;
        landed = there ? scroller.scrollTop : undefined;
        if (!there) at = middle();
        aimed = undefined;
      }
      read();
      fit();
      report(at);
    };
    const settleSoon = () => {
      clearTimeout(settling);
      settling = window.setTimeout(settle, SETTLE_MS);
    };
    const glide = () => {
      gliding = true;
      moving = true;
      aimed = undefined;
      settleSoon();
    };
    aim.current = (n) => {
      glide();
      aimed = n;
      if (n === at) return;
      at = n;
      read();
    };
    /** The reader takes the text over from the glide. */
    const taken = () => {
      gliding = false;
      aimed = undefined;
    };
    const scrolled = () => {
      hold();
      forgetLeft();
      moving = true;
      settleSoon();
      if (aimed !== undefined) landed = scroller.scrollTop;
      else if (landed === undefined || Math.abs(scroller.scrollTop - landed) >= 1) {
        landed = undefined;
        const now = middle();
        if (now !== at) {
          at = now;
          read();
          // The automatic scroll never settles, and a fling is told of only where it slows down.
          clearTimeout(reporting);
          reporting = window.setTimeout(() => report(at), SETTLE_MS);
        }
      }
      fit();
      note();
    };
    const touched = (now: boolean) => {
      touching = now;
      if (touching) taken();
      else settleSoon();
    };
    const resized = new ResizeObserver(() => {
      hold();
      note();
    });
    if (left.current?.place?.row.isConnected) {
      const { row, fraction } = left.current.place;
      const box = row.getBoundingClientRect();
      scroller.scrollTop += box.top + fraction * box.height - top();
    }
    if (left.current?.landed !== false) landed = scroller.scrollTop;
    note();
    read();
    // The pages around it may be here already; React does not draw at once from within an effect.
    queueMicrotask(() => live && fit());
    scroller.addEventListener("scroll", scrolled, { passive: true });
    scroller.addEventListener("wheel", taken, { passive: true });
    // Sent by the reader's keys (reader.tsx).
    scroller.addEventListener("glide", glide);
    const watch = new AbortController();
    watchFingers(scroller, watch.signal, touched);
    resized.observe(content);
    resized.observe(scroller);
    return () => {
      live = false;
      left.current = { at, place, landed: landed !== undefined };
      clearTimeout(settling);
      clearTimeout(reporting);
      resized.disconnect();
      scroller.removeEventListener("scroll", scrolled);
      scroller.removeEventListener("wheel", taken);
      scroller.removeEventListener("glide", glide);
      watch.abort();
    };
  }, [panes]);

  // Once for each ayah selected, not each time its page is drawn again as the reader comes back to it.
  const opened = useRef(false);
  useEffect(() => {
    const row = selected && root.current?.querySelector<HTMLElement>("[aria-current]");
    if (row) {
      aim.current(Number(row.closest<HTMLElement>("[data-page]")?.dataset.page));
      revealRow(row, !opened.current);
    }
    opened.current = true;
  }, [selected]);
  // After the selected ayah: the recited one goes first.
  useRecitedInView(root, recited, panes, pages, (n) => aim.current(n));

  const retry = <Retry retry={() => again.current()} />;
  const own = (key: number | undefined, of: ReaderPage) =>
    of.ayahs.some((ayah) => ayah.key === key) ? key : undefined;
  return (
    <div ref={root} className="text-column">
      {failed !== undefined && failed < (pages[0]?.page ?? 0) && retry}
      {pages.map((shown) => (
        <PageText
          key={shown.page}
          numbered
          page={shown}
          catalog={catalog}
          {...(shown.ayahs.some((ayah) => tinted(ayah.key, selected, until)) && {
            selected,
            last: until,
          })}
          playing={own(playing, shown)}
          {...(shown.ayahs.some((ayah) => tinted(ayah.key, repeatFrom, repeatTo)) && {
            repeatFrom,
            repeatTo,
          })}
          marks={marks}
          voice={voice && own(Math.floor(voice.key / 1000), shown) ? voice : undefined}
        />
      ))}
      {failed !== undefined && failed > last && retry}
    </div>
  );
}
