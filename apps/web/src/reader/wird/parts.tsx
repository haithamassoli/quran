import { BookMarked, Bookmark, BookOpen, Check, FileText, Minus, Pause, Plus } from "lucide-react";
import type { ReactNode } from "react";
import { createPortal } from "react-dom";
import { formatNumber } from "@/lib/format";
import type { Bar, Stand, Which, WirdRecord } from "./model";
import { Ring } from "./ring";
import type { WirdWords } from "./words";
import { goalOf, goalsOf, weekdayOf } from "./words";

export const icons = {
  khatma: BookMarked,
  reading: BookOpen,
  tafsir: FileText,
  surah: Bookmark,
} as const;

/** The wirds the reader ever had, to look back at: the khatma first, the surahs last. */
export const pastWirdsOf = (record: WirdRecord): Which[] =>
  [
    ...(["khatma", "reading", "tafsir"] as const).map((kind) => ({ kind, surah: null })),
    ...Object.keys(record.surahs).map((surah) => ({
      kind: "surah" as const,
      surah: Number(surah),
    })),
  ].filter((which) => goalsOf(record, which).length > 0);

/** Those of them the reader has now: the last version of each is not one they gave up. */
export const wirdsOf = (record: WirdRecord) =>
  pastWirdsOf(record).filter((which) => goalOf(record, which) !== undefined);

export const keyOf = ({ kind, surah }: Which) => `${kind}-${surah}`;

/** How much of a stand is read, for its ring: an open wird has no end to fill towards. */
export const shareOf = ({ state, value, target }: Pick<Stand, "state" | "value" | "target">) =>
  state === "done" ? 1 : target > 0 ? value / target : 0;

/** One day of the week under the large ring: a check once done, a ring as far as it got, a dash on a day of rest. */
export function DayMark({ bar, today, words }: { bar: Bar; today: number; words: WirdWords }) {
  const { t } = words;
  const weekday = weekdayOf(bar.day);
  const label = t("dayOf", { weekday: words.weekday(weekday), state: t(`state.${bar.state}`) });
  let mark: ReactNode;
  if (bar.state === "done")
    mark = (
      <span className="wird-day-done">
        <Check aria-hidden strokeWidth={3} />
      </span>
    );
  else if (bar.state === "rest") mark = <Minus className="wird-day-rest" aria-hidden />;
  else if (bar.state === "paused") mark = <Pause className="wird-day-rest" aria-hidden />;
  else if (bar.state === "none") mark = <span className="wird-day-none" />;
  else mark = <Ring share={shareOf(bar)} size={30} stroke={3} />;
  return (
    <li
      className="wird-day"
      aria-label={label}
      data-today={bar.day === today ? "" : undefined}
      data-later={bar.day > today ? "" : undefined}
    >
      <span className="wird-day-mark">{mark}</span>
      <span aria-hidden>{words.initial(weekday)}</span>
    </li>
  );
}

/** − the amount +, the amount large between them. */
export function Stepper({
  display,
  value,
  unit,
  label,
  onChange,
  step = 1,
  min = 0,
  max = 600,
}: {
  value: number;
  display?: string;
  /** What the amount counts, under it. */
  unit: string;
  label: string;
  onChange: (value: number) => void;
  step?: number;
  min?: number;
  max?: number;
}) {
  return (
    <div className="wird-stepper">
      <button
        type="button"
        className="wird-step tonal"
        aria-label={`${label}: ${formatNumber(Math.max(min, value - step))}`}
        disabled={value <= min}
        onClick={() => onChange(Math.max(min, value - step))}
      >
        <Minus aria-hidden />
      </button>
      <output className="wird-amount" aria-live="polite">
        <span
          className={
            display ? "block text-2xl font-bold" : "block text-5xl leading-tight font-bold"
          }
        >
          {display ?? formatNumber(value)}
        </span>
        <span className="block text-sm text-muted-foreground">{unit}</span>
      </output>
      <button
        type="button"
        className="wird-step filled"
        aria-label={`${label}: ${formatNumber(Math.min(max, value + step))}`}
        disabled={value >= max}
        onClick={() => onChange(Math.min(max, value + step))}
      >
        <Plus aria-hidden />
      </button>
    </div>
  );
}

/** A card with a figure large and what it is under it. */
export function Figure({ value, label }: { value: string; label: string }) {
  return (
    <div className="wird-card">
      <p className="text-2xl leading-tight font-bold">{value}</p>
      <p className="text-sm text-muted-foreground">{label}</p>
    </div>
  );
}

/**
 * A screen in two parts over its [foot]: one under the other, or, on a phone on its side, beside each other, each
 * scrolling by itself with the foot in the second column, or in the first with [footFirst] (wird.css).
 *
 * @param form a column to be read down, however wide the window; else the parts are beside each other in a wide one too.
 */
export function Halves({
  first,
  second,
  foot,
  footFirst,
  form,
}: {
  first: ReactNode;
  second: ReactNode;
  foot?: ReactNode;
  footFirst?: boolean;
  form?: boolean;
}) {
  return (
    <div className="wird-split" data-form={form} data-foot-first={footFirst}>
      <div className="wird-halves">
        <div className="wird-half">{first}</div>
        <div className="wird-half">{second}</div>
      </div>
      {foot}
    </div>
  );
}

/** The tabs of a screen, in the [bar] of the sheet when that has a place for them, which a low window has no row for. */
export function Tabs({ bar, children }: { bar: HTMLElement | null; children: ReactNode }) {
  return bar ? createPortal(children, bar) : children;
}
