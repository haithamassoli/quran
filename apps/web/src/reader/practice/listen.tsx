import type { MemorizationPassage } from "@tilawa/core";
import {
  AudioLines,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Minus,
  Pause,
  Play,
  Plus,
  SkipBack,
  SkipForward,
  SlidersHorizontal,
  X,
} from "lucide-react";
import { useTranslations } from "next-intl";
import {
  type CSSProperties,
  Fragment,
  type PointerEvent,
  type ReactNode,
  useEffect,
  useEffectEvent,
  useId,
  useRef,
  useState,
} from "react";
import { createPortal } from "react-dom";
import { counted, formatNumber } from "@/lib/format";
import { readData } from "../data";
import { isComplete, listReciters } from "../listening/reciters";
import { Mushaf } from "../mushaf";
import { forget } from "../opening";
import { pageOf } from "../page-of";
import { decodeLines, loadPage, Retry } from "../pages";
import { Sheet } from "../sheet";
import { ReaderSwitch } from "../switch";
import type { Ayah, Catalog, ReaderPage } from "../types";
import { useRead } from "../use-read";
import { inPassage, passages } from "./exercise";
import { NumberField } from "./fields";
import { Guided } from "./guided";
import { ayahAt, type End, hiddenWords, spansOf, withEnd, withTap } from "./passage";
import { useRepeat } from "./repeat";
import { usePracticeSettings } from "./settings";
import "./listen.css";

interface Point {
  x: number;
  y: number;
}

/** The pointer has moved this far: a drag, or a page being turned, and no tap. */
const SLOP = 8;
/** How far a finger goes across to turn the page, as in the reader. */
const SWIPE = 55;
/** A handle this near the edge of what can be seen of the page scrolls it. */
const EDGE = 36;
/** More of them than this do not fit beside the state: the count says it alone. */
const BEADS = 5;

/** The page of the screen: page [number] once it is complete, and the one before it until then. */
function useShownPage(first: ReaderPage) {
  const [number, turnTo] = useState(first.page);
  const [shown, show] = useState(first);
  const [failed, fail] = useState(false);
  useEffect(() => {
    if (failed) return;
    let current = true;
    // Memorization draws the page from its line images (pages.tsx decodeLines).
    loadPage(number)
      .then((page) => decodeLines(page).then(() => page))
      .then(
        (page) => {
          if (current) show(page);
        },
        () => {
          if (current) fail(true);
        },
      );
    return () => {
      current = false;
    };
  }, [number, failed]);
  return { number, shown, failed, turnTo, retry: () => fail(false) };
}

/**
 * One end of the passage on the page: a ball over its first line or under its last, on a bar beside the text. The arrows
 * move it by ayah, the left one and the one down onwards, as the text runs. It stays the same element as it goes from line to line and
 * from page to page, or it would lose the focus and the finger that holds it.
 */
function Handle({
  end,
  label,
  value,
  min,
  max,
  line,
  x,
  outside,
  onKey,
  onHold,
  onMove,
  onMoved,
}: {
  end: End;
  label: string;
  value: number;
  min: number;
  max: number;
  line: number;
  x: number;
  /** The passage goes on past this page: the handle waits at its edge. */
  outside: boolean;
  onKey: (by: 1 | -1) => void;
  onHold: (held: boolean) => void;
  /** Dragged so that its bar stands at a point of the window. */
  onMove: (point: Point) => void;
  /** Moved by the keyboard, it may have left the window. */
  onMoved: (handle: Element) => void;
}) {
  const t = useTranslations("Training");
  const ref = useRef<HTMLDivElement>(null);
  const grip = useRef<{ from: Point; off: Point; moved: boolean } | undefined>(undefined);
  const moved = useEffectEvent(onMoved);
  // biome-ignore lint/correctness/useExhaustiveDependencies: wherever it went, not when the callback changes.
  useEffect(() => {
    if (!grip.current && ref.current && document.activeElement === ref.current) moved(ref.current);
  }, [value, line, x]);
  function release() {
    grip.current = undefined;
    onHold(false);
  }
  return (
    <div
      ref={ref}
      role="slider"
      tabIndex={0}
      className="recall-handle"
      data-end={end}
      data-outside={outside ? "" : undefined}
      aria-label={label}
      aria-valuemin={min}
      aria-valuemax={max}
      aria-valuenow={value}
      aria-valuetext={t("clipAyah", { ayah: formatNumber(value) })}
      style={{ "--line": line - 1, "--x": x } as CSSProperties}
      onKeyDown={(e) => {
        const by =
          e.key === "ArrowLeft" || e.key === "ArrowDown"
            ? 1
            : e.key === "ArrowRight" || e.key === "ArrowUp"
              ? -1
              : undefined;
        if (!by) return;
        e.preventDefault();
        onKey(by);
      }}
      onPointerDown={(e) => {
        if (!e.isPrimary || e.button !== 0) return;
        e.stopPropagation();
        e.currentTarget.setPointerCapture(e.pointerId);
        const box = e.currentTarget.getBoundingClientRect();
        // The ball is off the line that the bar stands on: the drag moves the bar.
        const off = {
          x: e.clientX - (box.left + box.right) / 2,
          y: e.clientY - (box.top + box.bottom) / 2,
        };
        grip.current = { from: { x: e.clientX, y: e.clientY }, off, moved: false };
      }}
      onPointerMove={(e) => {
        const held = grip.current;
        if (!held) return;
        if (!held.moved) {
          if (Math.hypot(e.clientX - held.from.x, e.clientY - held.from.y) < SLOP) return;
          held.moved = true;
          onHold(true);
        }
        onMove({ x: e.clientX - held.off.x, y: e.clientY - held.off.y });
      }}
      onPointerUp={(e) => {
        e.stopPropagation();
        release();
      }}
      onPointerCancel={release}
    />
  );
}

/** − and ＋ around a number, in a tile of its own. */
function Stepper({
  label,
  value,
  text = formatNumber(value),
  min = 1,
  onChange,
}: {
  label: string;
  value: number;
  text?: string;
  min?: number;
  onChange: (value: number) => void;
}) {
  const t = useTranslations("Training");
  const max = 10;
  // At its end a button is only marked so: disabled, it would drop the keyboard's focus.
  const button = (by: 1 | -1, name: string, icon: ReactNode) => (
    <button
      type="button"
      aria-label={name}
      aria-disabled={value + by < min || value + by > max}
      onClick={() => onChange(Math.min(max, Math.max(min, value + by)))}
    >
      {icon}
    </button>
  );
  return (
    <fieldset className="recall-stepper" aria-label={label}>
      <span aria-hidden="true">{label}</span>
      <div>
        {button(-1, t("less", { name: label }), <Minus aria-hidden />)}
        <output aria-live="polite">{text}</output>
        {button(1, t("more", { name: label }), <Plus aria-hidden />)}
      </div>
    </fieldset>
  );
}

/**
 * The ring around the pause button: how much of the ayah was heard, then how much is left of the time to repeat it, which
 * is counted down in seconds inside. It draws itself every frame, and the page around it does not.
 */
function Ring({
  progress,
  gap,
  running,
  yours,
}: {
  progress: () => number;
  gap: number;
  running: boolean;
  yours: boolean;
}) {
  const arc = useRef<SVGCircleElement>(null);
  const [left, setLeft] = useState(gap);
  const read = useEffectEvent(progress);
  useEffect(() => {
    // Halted it is empty: it goes on from the beginning of the ayah.
    arc.current?.style.setProperty("opacity", running ? "1" : "0");
    if (!running) return;
    let frame = 0;
    const draw = () => {
      const part = read();
      arc.current?.style.setProperty("stroke-dasharray", `${part} 2`);
      if (yours) setLeft(Math.max(1, Math.ceil(part * gap)));
      frame = requestAnimationFrame(draw);
    };
    draw();
    return () => cancelAnimationFrame(frame);
  }, [running, yours, gap]);
  return (
    <>
      <svg className="recall-ring" viewBox="0 0 104 104" aria-hidden="true">
        <circle cx="52" cy="52" r="49" />
        <circle ref={arc} cx="52" cy="52" r="49" pathLength="1" strokeDasharray="0 2" />
      </svg>
      {yours && <span className="recall-count">{formatNumber(left)}</span>}
    </>
  );
}

/** Brings [nodes] into what the dock leaves of the page: in its middle, or from their top when they are taller. */
function reveal(body: HTMLElement | null, dock: HTMLElement | null, nodes: Iterable<Element>) {
  if (!body || !dock) return;
  const boxes = Array.from(nodes, (node) => node.getBoundingClientRect());
  if (!boxes.length) return;
  const room = roomIn(body, dock);
  const top = Math.min(...boxes.map((box) => box.top)) - 12;
  const bottom = Math.max(...boxes.map((box) => box.bottom)) + 12;
  if (top >= room.top && bottom <= room.bottom) return;
  body.scrollBy({ top: top - room.top - Math.max(0, room.bottom - room.top - bottom + top) / 2 });
}

/** Where the page can be seen: over the dock, or its whole height where the dock stands beside it. */
function roomIn(body: HTMLElement, dock: HTMLElement) {
  const { top, bottom } = body.getBoundingClientRect();
  const over = dock.getBoundingClientRect();
  const page = body.querySelector(".recall-page")?.getBoundingClientRect();
  const beside = page && (over.right <= page.left || over.left >= page.right);
  return { top, bottom: beside ? bottom : Math.min(bottom, over.top) };
}

/**
 * «استمع وردّد», over the whole window: the page of the mushaf, and a dock at its foot, or beside it in a wide window. The
 * passage is chosen on the page, then heard on it (repeat.ts), with more of the words of the ayah hidden each time, and
 * recited at the end. It turns its own pages: the reader's place and the exercise underneath stay as they are.
 *
 * The page is drawn for the eye and the finger alone (`inert`). A hundred words would stand between the keyboard and the
 * controls, so the handles take the focus, and a screen reader hears the state and the words that still show.
 */
export function Listen({
  catalog,
  page,
  passage,
  onRecite,
  onClose,
}: {
  catalog: Catalog;
  page: ReaderPage;
  /** What to repeat, when it is not the first passage of the page: today's lesson. */
  passage?: MemorizationPassage;
  /** Recites today's lesson on the page of its portion. Without it, or with another passage chosen, the passage is recited in a sheet over this one. */
  onRecite?: () => void;
  onClose: () => void;
}) {
  const t = useTranslations("Training");
  const practice = useTranslations("Practice");
  const reading = useTranslations("Reader");
  const study = useTranslations("Study");
  const hideId = useId();
  const { hideGuides, hideNumbers } = usePracticeSettings();
  const [range, setRange] = useState(
    () => passage ?? passages(page.words)[0] ?? { surah: 1, fromAyah: 1, toAyah: 1 },
  );
  const [reader, setReader] = useState("husary");
  const [each, setEach] = useState(3);
  const [rounds, setRounds] = useState(1);
  const [gap, setGap] = useState(2);
  const [progressive, setProgressive] = useState(true);
  const [choosing, setChoosing] = useState(false);
  const [reciting, setReciting] = useState(false);
  // Another passage than the lesson's is recited as it was heard, and does not count as the lesson.
  const lesson =
    passage &&
    passage.surah === range.surah &&
    passage.fromAyah === range.fromAyah &&
    passage.toAyah === range.toAyah
      ? onRecite
      : undefined;
  const repeat = useRepeat({ catalog, passage: range, reader, each, rounds, gap });
  const { phase, item, device } = repeat;
  const { surah, fromAyah, toAyah } = range;
  const { name = "", count = 1 } = catalog.surahs[surah - 1] ?? {};
  const setup = phase === "edit";
  const done = phase === "done";
  const running = !setup && !done;
  const yours = phase === "gap";
  // For the recitation in a sheet, which may take more pages than this one: asked for ahead, it is a large file.
  const rows = useRead((signal) => readData<Ayah[]>("texts/ayahs", signal), !lesson);

  const { number, shown, failed, turnTo, retry } = useShownPage(page);
  const asked = useRef(0);
  /** Turns to the page of an ayah. The latest asked for wins: where an ayah is may have to be looked up. */
  function follow(ayah: number, of = surah) {
    const own = ++asked.current;
    const found = pageOf(catalog, of, ayah);
    if (typeof found === "number") turnTo(found);
    else
      void found?.then((n) => {
        if (n && own === asked.current) turnTo(n);
      });
  }
  // The page goes with what is heard. Before that and after it, it is the one the passage begins on.
  const heard = running ? item?.ayah : undefined;
  const turnWith = useEffectEvent((ayah = fromAyah) => follow(ayah));
  useEffect(() => turnWith(heard), [heard]);
  // The next page of a passage is there when it is needed.
  const last = shown.ayahs.at(-1)?.key ?? 0;
  const goesOn = running && surah * 1000 + toAyah > last && shown.page < 604;
  useEffect(() => {
    if (goesOn)
      loadPage(shown.page + 1)
        .then(decodeLines)
        .catch(() => {});
  }, [goesOn, shown.page]);

  const dialog = useRef<HTMLDialogElement>(null);
  const body = useRef<HTMLDivElement>(null);
  const dock = useRef<HTMLDivElement>(null);
  const sheet = useRef<HTMLDivElement>(null);
  // A native dialog keeps the focus and hides the reader behind it. React removes it before it closes, so the focus goes
  // back from here (as in sheet.tsx).
  useEffect(() => {
    const opener = document.activeElement;
    const node = dialog.current;
    node?.showModal();
    forget();
    return () => {
      node?.close();
      const now = document.activeElement;
      if (opener instanceof HTMLElement && opener.isConnected && (!now || now === document.body))
        opener.focus({ preventScroll: true });
    };
  }, []);
  /** One step back: from the recitation to the setup, and out of the setup. */
  function back() {
    if (!setup) repeat.edit();
    else if (choosing) setChoosing(false);
    else onClose();
  }
  // Cancelling the key keeps the browser from closing the dialog itself at the second Escape in a row (sheet.tsx).
  const onEscape = useEffectEvent((e: KeyboardEvent) => {
    if (e.key !== "Escape" || e.defaultPrevented || reciting) return;
    e.preventDefault();
    back();
  });
  useEffect(() => {
    window.addEventListener("keydown", onEscape);
    return () => window.removeEventListener("keydown", onEscape);
  }, []);
  // The dock changes under the button that was pressed: the first control of the next one takes the focus.
  const stage = setup ? "setup" : done ? "done" : "running";
  // biome-ignore lint/correctness/useExhaustiveDependencies: each time the stage changes.
  useEffect(() => {
    const now = document.activeElement;
    if (!now || now === document.body || now === dialog.current)
      dock.current?.querySelector<HTMLElement>("[data-arrive]")?.focus({ preventScroll: true });
  }, [stage]);

  const marked = heard ? { surah, fromAyah: heard, toAyah: heard } : range;
  const spans = spansOf(shown, marked);
  // In sight: the ayah that is heard, and otherwise the passage, once its page is there.
  // biome-ignore lint/correctness/useExhaustiveDependencies: not at each move of a handle, which would scroll under it.
  useEffect(() => {
    reveal(body.current, dock.current, sheet.current?.querySelectorAll(".recall-span") ?? []);
  }, [heard, shown, stage]);

  const held = useRef<{ end: End; point: Point; frame: number } | undefined>(undefined);
  useEffect(() => () => cancelAnimationFrame(held.current?.frame ?? 0), []);
  /** The line and the place on it of a point of the window. */
  function placeOf({ x, y }: Point) {
    const lines = Array.from(sheet.current?.querySelectorAll(".mushaf-row") ?? [], (row) =>
      row.getBoundingClientRect(),
    );
    const box = lines[0];
    if (!box) return undefined;
    const below = lines.findLastIndex((line) => y >= line.top);
    return {
      line: Math.max(0, below) + 1,
      x: (x - box.left) / box.width,
      inside: below >= 0 && y < (lines.at(-1)?.bottom ?? 0),
    };
  }
  const drag = useEffectEvent((end: End, point: Point) => {
    // A little inside the text from the bar, which stands at the very edge of its ayah.
    const place = placeOf({ x: point.x + (end === "from" ? -4 : 4), y: point.y });
    const key = place && ayahAt(shown, place.line, place.x, true);
    if (key) setRange((now) => withEnd(now, end, key, count));
  });
  function onHold(end: End, holds: boolean) {
    cancelAnimationFrame(held.current?.frame ?? 0);
    held.current = undefined;
    if (!holds) return;
    // Held near the dock or the top, the page goes on under it, so that a passage can end on any line.
    const scroll = () => {
      const now = held.current;
      if (!now || !body.current || !dock.current) return;
      const room = roomIn(body.current, dock.current);
      const by =
        now.point.y > room.bottom - EDGE
          ? 5
          : now.point.y && now.point.y < room.top + EDGE
            ? -5
            : 0;
      const before = body.current.scrollTop;
      if (by) body.current.scrollBy({ top: by, behavior: "instant" });
      if (body.current.scrollTop !== before) drag(end, now.point);
      now.frame = requestAnimationFrame(scroll);
    };
    held.current = { end, point: { x: 0, y: 0 }, frame: requestAnimationFrame(scroll) };
  }
  function onMove(end: End, point: Point) {
    if (held.current) held.current.point = point;
    drag(end, point);
  }
  function onKey(end: End, by: 1 | -1) {
    const ayah = (end === "from" ? fromAyah : toAyah) + by;
    const next = withEnd(range, end, surah * 1000 + ayah, count);
    setRange(next);
    follow(end === "from" ? next.fromAyah : next.toAyah);
  }

  const press = useRef<Point | undefined>(undefined);
  function onPointerUp(e: PointerEvent) {
    const from = press.current;
    press.current = undefined;
    if (!from || !setup) return;
    const dx = e.clientX - from.x;
    const dy = e.clientY - from.y;
    if (Math.hypot(dx, dy) < SLOP) {
      const place = placeOf({ x: e.clientX, y: e.clientY });
      const key = place?.inside && ayahAt(shown, place.line, place.x);
      if (key) setRange(withTap(range, key));
    } else if (
      e.pointerType !== "mouse" &&
      Math.abs(dx) > SWIPE &&
      Math.abs(dx) > 1.4 * Math.abs(dy)
    )
      browse(dx > 0 ? 1 : -1);
  }
  function browse(by: 1 | -1) {
    asked.current++;
    turnTo(Math.min(604, Math.max(1, number + by)));
  }

  // The ends as the page has them: at the edge of what it shows of the passage when they are on another one.
  // One that the keyboard moved off the page waits at that edge for the page it went to, and keeps the focus.
  const edge = number === shown.page ? undefined : shown.rects.at(number > shown.page ? -1 : 0);
  const first = spans[0] ?? edge;
  const end = spans.at(-1) ?? edge;
  const ends =
    setup && first && end
      ? ([
          ["from", fromAyah, 1, toAyah, first.line, first.right, first.key],
          ["to", toAyah, fromAyah, count, end.line, end.left, end.key],
        ] as const)
      : [];
  const within = inPassage(range);
  const key = surah * 1000 + (heard ?? 0);
  const hidden =
    heard && item && progressive ? hiddenWords(shown.words, key, item.visibleFraction) : undefined;
  const ayahs =
    fromAyah === toAyah
      ? formatNumber(fromAyah)
      : `${formatNumber(fromAyah)} – ${formatNumber(toAyah)}`;
  const title = `${name} ${ayahs}`;
  // Heard once each, there is nothing to count.
  const time =
    each > 1 && t("time", { at: formatNumber(item?.repetition ?? 1), total: formatNumber(each) });
  const round = t("round", { at: formatNumber(item?.round ?? 1), total: formatNumber(rounds) });
  const halted = phase === "paused" || phase === "error";
  const state = t(halted ? "paused" : yours ? "yourTurn" : "listenNow");

  return createPortal(
    <dialog
      ref={dialog}
      className="recall-screen"
      aria-label={t("listen")}
      onCancel={(e) => {
        // A phone's system back.
        if (e.target !== e.currentTarget) return;
        e.preventDefault();
        back();
      }}
      onClose={(e) => {
        const node = e.currentTarget;
        if (e.target !== node || node.open || !node.isConnected) return;
        // Closed unasked, as Chrome does on a second system back without a press in between.
        if (!setup || choosing) node.showModal();
        back();
      }}
    >
      <div className="recall-top">
        <button type="button" className="icon-btn" aria-label={reading("close")} onClick={onClose}>
          <X aria-hidden />
        </button>
        <h2 className="min-w-0 flex-1 truncate text-center text-lg font-semibold">
          {setup ? t("listen") : title}
        </h2>
        {setup ? (
          // As wide as the button at the other end, so the name stands in the middle.
          <span className="icon-btn invisible" aria-hidden />
        ) : (
          <button
            type="button"
            className="icon-btn"
            aria-label={t("editClip")}
            onClick={repeat.edit}
          >
            <SlidersHorizontal aria-hidden />
          </button>
        )}
      </div>
      {/* What changes is said here: the state, the ayah and the time it is heard. */}
      <p role="status" className="sr-only">
        {running &&
          `${state} · ${name}: ${formatNumber(heard ?? fromAyah)}${time ? ` · ${time}` : ""}${rounds > 1 ? ` · ${round}` : ""}`}
      </p>
      <div ref={body} className="recall-body">
        <div className="recall-stage">
          {failed ? (
            <Retry retry={retry} />
          ) : (
            <div
              ref={sheet}
              className="recall-page practice-stage"
              data-setup={setup ? "" : undefined}
              data-yours={yours ? "" : undefined}
              data-done={done ? "" : undefined}
              onPointerDown={(e) => {
                press.current =
                  e.isPrimary && e.button === 0 ? { x: e.clientX, y: e.clientY } : undefined;
              }}
              onPointerUp={onPointerUp}
              onPointerCancel={() => {
                press.current = undefined;
              }}
            >
              {spans.map((span, i) => (
                <span
                  key={`${span.key}-${span.line}`}
                  className="recall-span"
                  data-first={i === 0 ? "" : undefined}
                  data-last={i === spans.length - 1 ? "" : undefined}
                  style={
                    {
                      "--line": span.line - 1,
                      insetInlineEnd: `${span.left * 100}%`,
                      width: `${(span.right - span.left) * 100}%`,
                    } as CSSProperties
                  }
                />
              ))}
              <div inert>
                <Mushaf
                  key={shown.page}
                  page={shown}
                  catalog={catalog}
                  hideGuides={hideGuides}
                  hideNumbers={hideNumbers}
                  practice={(word) => {
                    const strength = !within(word)
                      ? 0.32
                      : heard && word.ayah !== heard
                        ? 0.55
                        : undefined;
                    return {
                      hidden: hidden?.has(word.key) ?? false,
                      tint:
                        strength &&
                        `color-mix(in srgb, var(--ink) ${strength * 100}%, transparent)`,
                      number: strength,
                    };
                  }}
                />
              </div>
              {ends.map(([side, value, min, max, line, x, at]) => (
                <Handle
                  key={side}
                  end={side}
                  label={t(side === "from" ? "clipFrom" : "clipTo")}
                  value={value}
                  min={min}
                  max={max}
                  line={line}
                  x={x}
                  outside={at !== surah * 1000 + value}
                  onKey={(by) => onKey(side, by)}
                  onHold={(holds) => onHold(side, holds)}
                  onMove={(point) => onMove(side, point)}
                  onMoved={(handle) => reveal(body.current, dock.current, [handle])}
                />
              ))}
              {heard && (
                <p className="sr-only">
                  {shown.words
                    .filter((word) => Math.floor(word.key / 1000) === key && !hidden?.has(word.key))
                    .map((word) => word.text)
                    .join(" ")}
                </p>
              )}
            </div>
          )}
          {setup && (
            <div className="recall-turn">
              <button
                type="button"
                className="icon-btn"
                aria-label={practice("previous")}
                disabled={number <= 1}
                onClick={() => browse(-1)}
              >
                <ChevronLeft className="rtl:rotate-180" aria-hidden />
              </button>
              <span aria-live="polite">{reading("page", { page: formatNumber(number) })}</span>
              <button
                type="button"
                className="icon-btn"
                aria-label={practice("next")}
                disabled={number >= 604}
                onClick={() => browse(1)}
              >
                <ChevronRight className="rtl:rotate-180" aria-hidden />
              </button>
            </div>
          )}
        </div>
        <div className="recall-foot">
          <div ref={dock} className="recall-dock" data-stage={stage}>
            {/* Keyed: a button that React took over from the stage before would keep the focus under another name. */}
            {setup ? (
              <Fragment key="setup">
                <div className="recall-who flex items-center justify-between gap-2">
                  <button
                    type="button"
                    className="recall-title"
                    data-arrive
                    aria-expanded={choosing}
                    aria-label={`${title} · ${t("chooseClip")}`}
                    onClick={() => setChoosing(!choosing)}
                  >
                    <span className="truncate">{title}</span>
                    <ChevronDown aria-hidden />
                  </button>
                  <div className="recall-voice">
                    <AudioLines aria-hidden />
                    <select
                      aria-label={t("reader")}
                      value={reader}
                      onChange={(e) => setReader(e.target.value)}
                    >
                      {listReciters()
                        .filter(isComplete)
                        .map(({ id, name }) => (
                          <option key={id} value={id}>
                            {name}
                          </option>
                        ))}
                    </select>
                    <ChevronDown aria-hidden />
                  </div>
                </div>
                <p className="recall-hint">{t("clipHint", counted(toAyah - fromAyah + 1))}</p>
                {choosing ? (
                  <Fields catalog={catalog} range={range} onChange={setRange} onTurn={follow} />
                ) : (
                  <>
                    <div className="grid grid-cols-3 gap-1.5">
                      <Stepper label={t("each")} value={each} onChange={setEach} />
                      <Stepper label={t("rounds")} value={rounds} onChange={setRounds} />
                      <Stepper
                        label={t("gap")}
                        value={gap}
                        text={t("gapSeconds", { seconds: formatNumber(gap) })}
                        min={0}
                        onChange={setGap}
                      />
                    </div>
                    <label className="recall-switch">
                      <span id={hideId}>{t("hide")}</span>
                      <ReaderSwitch
                        aria-labelledby={hideId}
                        checked={progressive}
                        onChange={setProgressive}
                      />
                    </label>
                  </>
                )}
                {device && !device.complete && <p className="recall-hint">{t("online")}</p>}
                <button
                  type="button"
                  className="primary-btn recall-main"
                  disabled={!device}
                  onClick={() => {
                    setChoosing(false);
                    repeat.begin();
                  }}
                >
                  {t("play")}
                </button>
              </Fragment>
            ) : done ? (
              <Fragment key="done">
                <h3 className="recall-state" tabIndex={-1} data-arrive>
                  {t("finished")}
                </h3>
                <p className="px-1.5 text-muted-foreground">
                  {!repeat.skipped &&
                    t("heard", {
                      ayahs: toAyah - fromAyah + 1,
                      formattedAyahs: formatNumber(toAyah - fromAyah + 1),
                      times: each * rounds,
                      formattedTimes: formatNumber(each * rounds),
                    })}{" "}
                  {t("reciteNow")}
                </p>
                <button
                  type="button"
                  className="primary-btn recall-main"
                  onClick={lesson ?? (() => setReciting(true))}
                >
                  {t("recite")}
                </button>
                <div className="grid grid-cols-2 gap-2">
                  <button type="button" className="pill recall-chip" onClick={repeat.begin}>
                    {t("repeatClip")}
                  </button>
                  <button type="button" className="pill recall-chip" onClick={repeat.edit}>
                    {t("editClip")}
                  </button>
                </div>
              </Fragment>
            ) : (
              <Fragment key="running">
                <div className="flex min-h-8 flex-wrap items-center justify-between gap-x-3 px-1.5">
                  <p className="recall-state" data-yours={yours ? "" : undefined} aria-hidden>
                    {state}
                  </p>
                  <div
                    className="flex items-center gap-2.5 text-sm text-muted-foreground"
                    aria-hidden
                  >
                    <span>{time}</span>
                    {each > 1 && each <= BEADS && (
                      <span className="flex gap-1.5">
                        {Array.from({ length: each }, (_, i) => {
                          const at = (item?.repetition ?? 1) - 1;
                          return (
                            <i
                              // biome-ignore lint/suspicious/noArrayIndexKey: the beads are their places
                              key={i}
                              className="recall-bead"
                              data-bead={
                                i < at || (i === at && yours) ? "full" : i === at ? "now" : ""
                              }
                            />
                          );
                        })}
                      </span>
                    )}
                  </div>
                </div>
                {rounds > 1 && (
                  <p className="px-1.5 text-sm text-muted-foreground" aria-hidden>
                    {round}
                  </p>
                )}
                {phase === "error" && (
                  <p role="alert" className="px-1.5 text-destructive">
                    {t("audioError")}
                  </p>
                )}
                <div className="flex items-center justify-center gap-6">
                  <button
                    type="button"
                    className="recall-skip"
                    aria-label={t("previousAyah")}
                    onClick={() => repeat.skip(-1)}
                  >
                    <SkipBack className="rtl:rotate-180" aria-hidden />
                  </button>
                  <button
                    type="button"
                    className="recall-pause"
                    data-arrive
                    data-yours={yours ? "" : undefined}
                    aria-label={t(halted ? "playAgain" : "pause")}
                    onClick={repeat.toggle}
                  >
                    <Ring progress={repeat.progress} gap={gap} running={!halted} yours={yours} />
                    {halted ? <Play aria-hidden /> : !yours && <Pause aria-hidden />}
                  </button>
                  <button
                    type="button"
                    className="recall-skip"
                    aria-label={t("nextAyah")}
                    onClick={() => repeat.skip(1)}
                  >
                    <SkipForward className="rtl:rotate-180" aria-hidden />
                  </button>
                </div>
              </Fragment>
            )}
          </div>
        </div>
      </div>
      {reciting &&
        (rows.data ? (
          <Guided
            rows={rows.data}
            range={range}
            catalog={catalog}
            close={() => setReciting(false)}
          />
        ) : (
          <Sheet title={practice("recite")} onClose={() => setReciting(false)}>
            {rows.failed ? (
              <Retry retry={rows.retry} />
            ) : (
              <p role="status" className="p-4">
                {study("loading")}
              </p>
            )}
          </Sheet>
        ))}
    </dialog>,
    document.body,
  );
}

/** Any passage of the mushaf by its surah and its ayahs, for one that is far from the page or longer than it. */
function Fields({
  catalog,
  range,
  onChange,
  onTurn,
}: {
  catalog: Catalog;
  range: MemorizationPassage;
  onChange: (range: MemorizationPassage) => void;
  /** To the page of an ayah of a surah. */
  onTurn: (ayah: number, surah: number) => void;
}) {
  const t = useTranslations("Training");
  const { surah, fromAyah, toAyah } = range;
  const count = catalog.surahs[surah - 1]?.count ?? 1;
  return (
    <div className="recall-fields">
      <label className="flex items-center justify-between gap-2">
        {t("surah")}
        <select
          className="pill bg-card"
          value={surah}
          onChange={(e) => {
            const n = Number(e.target.value);
            onChange({
              surah: n,
              fromAyah: 1,
              toAyah: Math.min(5, catalog.surahs[n - 1]?.count ?? 1),
            });
            onTurn(1, n);
          }}
        >
          {catalog.surahs.map((s) => (
            <option key={s.surah} value={s.surah}>
              {s.name}
            </option>
          ))}
        </select>
      </label>
      <div className="flex flex-wrap justify-between gap-2">
        <NumberField
          label={t("from")}
          value={fromAyah}
          max={count}
          onChange={(n) => {
            onChange({ ...range, fromAyah: n, toAyah: Math.max(toAyah, n) });
            onTurn(n, surah);
          }}
        />
        <NumberField
          label={t("to")}
          value={toAyah}
          min={fromAyah}
          max={count}
          onChange={(n) => {
            onChange({ ...range, toAyah: n });
            onTurn(n, surah);
          }}
        />
      </div>
    </div>
  );
}
