import { formatNumber } from "@/lib/format";
import { listSurahs, wirdAheadOf } from "@/lib/quran";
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

export function dailyPlan({ unit, count }: Portion, most: number): KhatmaPlan {
  return unit === "pages" ? { rate: Math.min(count, most) } : { quarters: count * quarters[unit] };
}

export function DailyPortion({
  portion: { unit, count },
  most,
  words,
  onChange,
  book,
  command,
  today,
}: Pick<Wird, "book" | "today"> & {
  portion: Portion;
  most: number;
  words: WirdWords;
  onChange: (portion: Portion) => void;
  command: PlanCommand;
}) {
  const { t } = words;
  const pages = unit === "pages";
  const max = pages ? most : 240 / quarters[unit];
  const value = Math.min(count, max);
  // A juz from page one takes 21 pages. Its usual size is the rate, not the first day's portion.
  const rate = pages
    ? value
    : (JSON.parse(book.after(JSON.stringify(command), today).record()) as WirdRecord).khatma?.rate;
  return (
    <div className="wird-card wird-portion flex flex-col gap-3">
      <Segmented
        label={t("khatmaByRate")}
        value={unit}
        choices={(["pages", "quarter", "hizb", "juz"] as const).map((value) => ({
          value,
          label: t(`unit.${value}`),
        }))}
        onChange={(next) => onChange({ unit: next, count: next === "pages" ? (rate ?? 20) : 1 })}
      />
      <Stepper
        value={value}
        unit={
          pages
            ? t("aDay", { amount: words.unit(value, true) })
            : t("aboutPages", { pages: words.amountAfter(rate ?? 0, true) })
        }
        display={pages ? undefined : t(`portion.${unit}`, words.n(value))}
        label={t(`unit.${unit}`)}
        min={1}
        max={max}
        onChange={(count) => onChange({ unit, count })}
      />
    </div>
  );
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
      days={days.map(({ day, first, last, fromSurah, fromAyah, toSurah, toAyah }) => ({
        day,
        place:
          fromSurah !== toSurah
            ? `${ayah(fromSurah, fromAyah)} – ${ayah(toSurah, toAyah)}`
            : fromAyah === toAyah
              ? ayah(fromSurah, fromAyah)
              : `${ayah(fromSurah, fromAyah)}–${formatNumber(toAyah)}`,
        amount: words.t("pageRange", {
          range:
            first === last ? formatNumber(first) : `${formatNumber(first)}–${formatNumber(last)}`,
        }),
      }))}
    />
  );
}
