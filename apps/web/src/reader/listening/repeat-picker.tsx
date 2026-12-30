import { useTranslations } from "next-intl";
import {
  type KeyboardEvent,
  type MouseEvent,
  type PointerEvent,
  type ReactNode,
  useEffect,
  useLayoutEffect,
  useRef,
  useState,
} from "react";
import { counted, formatNumber } from "@/lib/format";
import { type RepeatInfo, repeatWithin } from "@/lib/quran";
import type { Catalog } from "../types";
import type { Player, RecitationState } from "./player";
import { recitesRepeat } from "./reciters";
import { inTimes, passageOf, usualCount, usualEnd } from "./repeat";
import { Counts } from "./repeat-panel";
import "./repeat-picker.css";

/** «من ٥٤ إلى ٥٧», or «الآية ٥٤» for one alone. */
export function useRangeLabel() {
  const t = useTranslations("Repeat");
  return (from: number, to: number) =>
    from === to
      ? t("one", { ayah: formatNumber(from) })
      : t("range", { from: formatNumber(from), to: formatNumber(to) });
}

type End = "from" | "to";

/** The passage being chosen, in the surah it was opened on, and what was repeated when the choice began. */
export interface Passage {
  surah: number;
  from: number;
  to: number;
  running: RepeatInfo | undefined;
  /** Asked for as this one ayah: a page that has only it, or only it in this surah, is something else. */
  alone?: boolean;
}

/** What the choice begins with: [ayah] alone, or what is repeated already, or the ayahs from the one heard on. */
export function passageAt(
  { surah, ayah: heard, repeat }: RecitationState,
  catalog: Catalog,
  ayah?: number,
): Passage {
  if (ayah) return { surah, from: ayah, to: ayah, running: repeat, alone: true };
  const [from, to] = (repeat && repeatWithin(repeat, surah)) || [];
  const count = catalog.surahs[surah - 1]?.count ?? heard;
  return { surah, from: from ?? heard, to: to ?? usualEnd(heard, count), running: repeat };
}

/** A press on [ayah] brings the nearer end of [passage] to it. */
export const reaching = (passage: Passage, ayah: number): Passage =>
  ayah - passage.from < passage.to - ayah ? { ...passage, from: ayah } : { ...passage, to: ayah };

/**
 * The passage to repeat, picked where the ayah slider was, with the ayah still over it: [children], the transport,
 * stands between the passage and how often, as it does without it. Nothing changes before «تم».
 *
 * It keeps to the surah it was opened on when the voice runs out of it, a short one being over before its passage is
 * chosen, and then names it; «تم» goes back there.
 */
export function RepeatPicker({
  player,
  state,
  passage,
  onChange,
  children,
  onDone,
  onClose,
}: {
  player: Player;
  state: RecitationState;
  passage: Passage;
  onChange: (passage: Passage) => void;
  children: ReactNode;
  /** The passage is repeated from now on. */
  onDone: () => void;
  onClose: () => void;
}) {
  const t = useTranslations("Repeat");
  const label = useRangeLabel();
  const { surah, from, to, running, alone } = passage;
  const [times, setTimes] = useState(running?.times ?? usualCount);
  const info = player.catalog.surahs[surah - 1];
  const range = label(from, to);
  const done = () => {
    // What is repeated already, a whole page too, keeps all but how often. It may be complete by now, or the voice
    // another one that lacks a surah of the page.
    const repeat =
      state.repeat ?? (running && recitesRepeat(state.reader, running) ? running : undefined);
    const [first, last] = (repeat && repeatWithin(repeat, surah)) || [];
    const same = !alone || repeat?.scope === "ayah";
    player.setRepeat(
      repeat && same && first === from && last === to
        ? inTimes(repeat, times)
        : passageOf(surah, from, to, times),
    );
    onDone();
    onClose();
  };
  return (
    <>
      <fieldset className="pick-passage">
        <legend className="sr-only">{t("title")}</legend>
        <p className="pick-range">
          <strong>
            {state.surah === surah ? range : t("elsewhere", { surah: info?.name ?? "", range })}
          </strong>
          <span>{t("ayahs", counted(to - from + 1))}</span>
        </p>
        <AyahStrip
          count={info?.count ?? to}
          heard={state.surah === surah ? state.ayah : undefined}
          from={from}
          to={to}
          change={(first, last) => onChange({ ...passage, from: first, to: last })}
        />
      </fieldset>
      {children}
      <div className="pick-times">
        <p aria-hidden="true">{t("count")}</p>
        <Counts value={times} className="pick-counts" onChange={setTimes} />
      </div>
      <div className="pick-actions">
        <button
          type="button"
          onClick={() => {
            player.setRepeat();
            onClose();
          }}
        >
          {t("none")}
        </button>
        <button type="button" className="pick-done" onClick={done}>
          {t("done")}
        </button>
      </div>
    </>
  );
}

/** How far from an edge of the strip a dragged end moves it on, and how fast at the edge itself, in pixels a frame. */
const edge = 36;
const edgePace = 7;

/**
 * The ayahs of the surah as cells that scroll sideways, with an end of the passage on either side of what is chosen.
 * A finger scrolls the cells and drags an end, which moves the strip on at its edges; a press on a cell brings the
 * nearer end there. For the keyboard and a screen reader each end is a
 * slider, and the cells are not there.
 */
function AyahStrip({
  count,
  heard,
  from,
  to,
  change,
}: {
  count: number;
  heard: number | undefined;
  from: number;
  to: number;
  change: (from: number, to: number) => void;
}) {
  const t = useTranslations("Repeat");
  const strip = useRef<HTMLDivElement>(null);
  const cells = useRef<HTMLDivElement>(null);
  const start = useRef<HTMLButtonElement>(null);
  const dragged = useRef<{ end: End; x: number; held: number; frame: number }>(undefined);

  /** Brings [ayah] into sight, in the middle when it is not, as it opens. */
  const show = (ayah: number, block: ScrollLogicalPosition = "nearest") =>
    cells.current?.children[ayah - 1]?.scrollIntoView({ block: "nearest", inline: block });
  useLayoutEffect(() => start.current?.focus({ preventScroll: true }), []);
  // As it opens, and when the device is turned or folded, which changes the width of the cells: the middle of the
  // passage, or the start of one that is longer than the strip.
  const centre = useRef(from);
  useLayoutEffect(() => {
    centre.current = Math.min(Math.floor((from + to) / 2), from + 4);
  });
  // biome-ignore lint/correctness/useExhaustiveDependencies: `show` reads nothing but a ref.
  useLayoutEffect(() => {
    if (!strip.current) return;
    const sized = new ResizeObserver(() => show(centre.current, "center"));
    sized.observe(strip.current);
    return () => sized.disconnect();
  }, []);
  useEffect(() => () => cancelAnimationFrame(dragged.current?.frame ?? 0), []);

  const move = (end: End, ayah: number) => {
    const n = Math.min(count, Math.max(1, ayah));
    // One does not pass the other: they meet on one ayah.
    if (end === "from") change(Math.min(n, to), to);
    else change(from, Math.max(n, from));
  };
  /** The ayah under [x]: the cells run from the right, as the page reads. */
  const ayahAt = (x: number) => {
    const box = cells.current?.getBoundingClientRect();
    if (!box?.width) return 1;
    return Math.min(count, Math.max(1, Math.ceil(((box.right - x) / box.width) * count)));
  };
  const latest = useRef(move);
  useEffect(() => {
    latest.current = move;
  });
  /** The end follows the finger, and the strip goes on under a finger that waits at its edge. */
  const follow = () => {
    const drag = dragged.current;
    const box = strip.current?.getBoundingClientRect();
    if (!drag || !box) return;
    const past = Math.max(drag.x - (box.right - edge), 0) - Math.max(box.left + edge - drag.x, 0);
    strip.current?.scrollBy({ left: (Math.max(-edge, Math.min(edge, past)) / edge) * edgePace });
    latest.current(drag.end, ayahAt(drag.x - drag.held));
    drag.frame = requestAnimationFrame(follow);
  };
  const drop = () => {
    cancelAnimationFrame(dragged.current?.frame ?? 0);
    dragged.current = undefined;
  };
  const keys = (end: End, at: number) => (e: KeyboardEvent) => {
    const to: Record<string, number> = {
      ArrowLeft: at + 1,
      ArrowUp: at + 1,
      ArrowRight: at - 1,
      ArrowDown: at - 1,
      PageUp: at + 10,
      PageDown: at - 10,
      Home: 1,
      End: count,
    };
    const next = to[e.key];
    if (next === undefined) return;
    e.preventDefault();
    move(end, next);
  };
  // The end the keyboard moved, or the passage given another one, stays in sight.
  const seen = useRef({ from, to });
  useEffect(() => {
    if (!dragged.current) {
      if (seen.current.from !== from) show(from);
      else if (seen.current.to !== to) show(to);
    }
    seen.current = { from, to };
  });
  const press = (e: MouseEvent) => {
    const ayah = ayahAt(e.clientX);
    move(ayah - from < to - ayah ? "from" : "to", ayah);
  };
  const ends = [
    { end: "from", at: from, min: 1, max: to, label: t("start") },
    { end: "to", at: to, min: from, max: count, label: t("end") },
  ] as const;
  return (
    <div className="pick-strip" ref={strip} style={{ "--count": count } as object}>
      <div className="pick-track">
        {/* For the pointer: the ends say it all to the others. */}
        <div className="pick-cells" ref={cells} aria-hidden="true" onClick={press}>
          {Array.from({ length: count }, (_, i) => i + 1).map((ayah) => (
            <span
              key={ayah}
              data-picked={ayah >= from && ayah <= to ? "" : undefined}
              data-now={ayah === heard ? "" : undefined}
            >
              {formatNumber(ayah)}
            </span>
          ))}
        </div>
        {ends.map(({ end, at, min, max, label }) => (
          <button
            key={end}
            ref={end === "from" ? start : undefined}
            type="button"
            role="slider"
            className="pick-end"
            data-end={end}
            style={{ "--at": end === "from" ? at - 1 : at } as object}
            aria-label={label}
            aria-orientation="horizontal"
            aria-valuemin={min}
            aria-valuemax={max}
            aria-valuenow={at}
            aria-valuetext={t("one", { ayah: formatNumber(at) })}
            onKeyDown={keys(end, at)}
            onPointerDown={(e: PointerEvent<HTMLButtonElement>) => {
              if (!e.isPrimary || e.button !== 0) return;
              e.currentTarget.setPointerCapture(e.pointerId);
              // An end is held beside its ayah: the finger keeps that distance, or a press alone would move it.
              const cell = cells.current?.children[at - 1]?.getBoundingClientRect();
              const held = cell ? e.clientX - (cell.left + cell.width / 2) : 0;
              dragged.current = { end, x: e.clientX, held, frame: requestAnimationFrame(follow) };
            }}
            onPointerMove={(e) => {
              if (dragged.current) dragged.current.x = e.clientX;
            }}
            onLostPointerCapture={drop}
          />
        ))}
      </div>
    </div>
  );
}
