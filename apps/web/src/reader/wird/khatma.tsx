import { formatNumber } from "@/lib/format";
import { listSurahs, quartersWithin, wirdAheadOf } from "@/lib/quran";
import { FirstDays } from "../plan-preview";
import { Segmented } from "../segmented";
import type { KhatmaPlan, PlanCommand, WirdAhead, WirdRecord } from "./model";
import { Stepper } from "./parts";
import type { Wird } from "./store";
import type { WirdWords } from "./words";

const quarters = { quarter: 1, hizb: 4, juz: 8 };
type Unit = "pages" | keyof typeof quarters;
interface Portion {
  unit: Unit;
  count: number;
}

/** Open on the largest whole unit, even when the record has both quarters and their approximate number of pages. */
export function portionOf(plan?: KhatmaPlan | null): Portion {
  const size = plan?.quarters;
  if (!size) return { unit: "pages", count: plan?.rate ?? 20 };
  const unit = size % quarters.juz === 0 ? "juz" : size % quarters.hizb === 0 ? "hizb" : "quarter";
  return { unit, count: size / quarters[unit] };
}

export function dailyPlan({ unit, count }: Portion): KhatmaPlan {
  return unit === "pages" ? { rate: count } : { quarters: count * quarters[unit] };
}

const PAGES = 604;
const QUARTERS = 240;

/** How many of [unit] the part of the mushaf has: a day of a juz is no portion of «يس». */
const mostOf = (unit: Unit, first: number, last: number) =>
  unit === "pages" ? last - first + 1 : Math.floor(quartersWithin(first, last) / quarters[unit]);

/** About as much a day, counted in [unit]: 20 pages are a juz, and a juz is 20 pages. */
function countedIn(unit: Unit, { unit: of, count }: Portion, first: number, last: number): Portion {
  const size = of === "pages" ? (count * QUARTERS) / PAGES : count * quarters[of];
  const next =
    unit === of ? count : unit === "pages" ? (size * PAGES) / QUARTERS : size / quarters[unit];
  const most = mostOf(unit, first, last);
  return { unit, count: Math.min(Math.max(1, Math.round(next)), most) };
}

/** The portion that was chosen, as far as the part of the mushaf has as much. */
export const askedOf = (portion: Portion, first: number, last: number) =>
  countedIn(mostOf(portion.unit, first, last) ? portion.unit : "pages", portion, first, last);

export function DailyPortion({
  portion,
  first,
  last,
  words,
  onChange,
  book,
  command,
  today,
}: Pick<Wird, "book" | "today"> & {
  portion: Portion;
  first: number;
  last: number;
  words: WirdWords;
  onChange: (portion: Portion) => void;
  command: PlanCommand;
}) {
  const { t } = words;
  const { unit, count } = portion;
  const pages = unit === "pages";
  // A juz from page one takes 21 pages. Its usual size is the rate, not the first day's portion.
  const rate = pages
    ? count
    : (JSON.parse(book.after(JSON.stringify(command), today).record()) as WirdRecord).khatma?.rate;
  return (
    <div className="wird-card wird-portion flex flex-col gap-3">
      <Segmented
        label={t("khatmaByRate")}
        value={unit}
        choices={(["pages", "quarter", "hizb", "juz"] as const)
          .filter((value) => mostOf(value, first, last))
          .map((value) => ({ value, label: t(`unit.${value}`) }))}
        onChange={(next) => onChange(countedIn(next, portion, first, last))}
      />
      <Stepper
        value={count}
        unit={
          pages
            ? t("aDay", { amount: words.unit(count, true) })
            : t("aboutPages", { pages: words.amountAfter(rate ?? 0, true) })
        }
        display={pages ? undefined : t(`portion.${unit}`, words.n(count))}
        label={t(`unit.${unit}`)}
        min={1}
        max={mostOf(unit, first, last)}
        onChange={(count) => onChange({ unit, count })}
      />
    </div>
  );
}

/** «جزء واحد في اليوم», in what it was planned: a juz a day is not the same pages every day. */
export function khatmaSummary(plan: KhatmaPlan, { t, n, amount }: WirdWords) {
  const { unit, count } = portionOf(plan);
  return t("aDay", {
    amount: unit === "pages" ? amount(count, true) : t(`portion.${unit}`, n(count)),
  });
}

const surahs = listSurahs();
const ayah = (surah: number, number: number) =>
  `${surahs[surah - 1]?.nameArabic} ${formatNumber(number)}`;

/** Where each reading begins and ends, including the ayahs at the page boundaries. */
export function KhatmaDays({
  book,
  command,
  today,
  words,
}: Pick<Wird, "book" | "today"> & { command: PlanCommand; words: WirdWords }) {
  const days = JSON.parse(wirdAheadOf(book, JSON.stringify(command), today, 3)) as WirdAhead[];
  return (
    <FirstDays
      today={today}
      days={days.map(({ day, first, last, pages, fromSurah, fromAyah, toSurah, toAyah }) => ({
        day,
        place:
          fromSurah !== toSurah
            ? `${ayah(fromSurah, fromAyah)} – ${ayah(toSurah, toAyah)}`
            : fromAyah === toAyah
              ? ayah(fromSurah, fromAyah)
              : `${ayah(fromSurah, fromAyah)}–${formatNumber(toAyah)}`,
        // A range would ask again for the pages between the two that were read already.
        amount: pages <= last - first ? words.amount(pages, true) : words.pagesAt(first, last),
      }))}
    />
  );
}
