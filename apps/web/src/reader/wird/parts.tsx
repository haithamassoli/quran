import { Check, Minus, Pause, Plus } from "lucide-react";
import type { ReactNode } from "react";
import { formatNumber } from "@/lib/format";
import { Lead } from "../hifz/parts";
import type { Bar, Kind, Stand, WirdRecord } from "./model";
import { kinds } from "./model";
import { Ring } from "./ring";
import type { WirdWords } from "./words";
import { weekdayOf } from "./words";

export { Lead };

/** The wirds the reader has now, the khatma first: the last version of each is not one they gave up. */
export function wirdsOf(record: WirdRecord): Kind[] {
  const lists = { khatma: record.khatmaDays, reading: record.reading, tafsir: record.tafsir };
  return kinds.filter((kind) => {
    const last = lists[kind].at(-1);
    return last !== undefined && !last.ended;
  });
}

/** The wirds the reader ever had, to look back at. */
export function pastWirdsOf(record: WirdRecord): Kind[] {
  const lists = { khatma: record.khatmaDays, reading: record.reading, tafsir: record.tafsir };
  return kinds.filter((kind) => lists[kind].length > 0);
}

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
  else mark = <Ring share={bar.target ? bar.value / bar.target : 0} size={30} stroke={3} />;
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
  value,
  unit,
  label,
  onChange,
  step = 1,
  min = 0,
  max = 600,
}: {
  value: number;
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
        <span className="block text-5xl leading-tight font-bold">{formatNumber(value)}</span>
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
