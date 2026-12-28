import { useId } from "react";
import { formatNumber } from "@/lib/format";
import { allUnits, juzs, pagesOfJuz } from "../hifz/store";
import { Segmented } from "../segmented";
import type { WirdWords } from "./words";

/** The part of the mushaf a khatma goes through: all of it, some juzs or some surahs, from the first to the last. */
export type Range =
  | { of: "whole" }
  | { of: "juz" | "surah"; from: number; to: number }
  /** Pages that are neither, which only another version of the app can have written: kept until another is chosen. */
  | { of: "pages"; from: number; to: number };

const surahs = Array.from({ length: 114 }, (_, i) => i + 1);
/** The pages a surah is on, those it shares with its neighbours among them. */
function pagesOfSurah(surah: number): [first: number, last: number] {
  const units = allUnits().filter((unit) => unit.surah === surah);
  return [units[0]?.page ?? 1, units.at(-1)?.page ?? 604];
}

export function pagesOf(range: Range): [first: number, last: number] {
  if (range.of === "whole") return [1, 604];
  if (range.of === "pages") return [range.from, range.to];
  const pages = range.of === "juz" ? pagesOfJuz : pagesOfSurah;
  return [pages(range.from)[0], pages(range.to)[1]];
}

/** The range whose pages are [first] to [last], as the reader chose it. */
export function rangeOf(first: number, last: number): Range {
  if (first === 1 && last === 604) return { of: "whole" };
  for (const [of, numbers, pages] of [
    ["juz", juzs, pagesOfJuz],
    ["surah", surahs, pagesOfSurah],
  ] as const) {
    // Of the surahs that begin on one page the first, and of those that end on one the last: no page is left out.
    const from = numbers.find((number) => pages(number)[0] === first);
    const to = numbers.findLast((number) => pages(number)[1] === last);
    if (from && to && from <= to) return { of, from, to };
  }
  return { of: "pages", from: first, to: last };
}

export function RangeField({
  range,
  onChange,
  words,
}: {
  range: Range;
  onChange: (range: Range) => void;
  words: WirdWords;
}) {
  const { t } = words;
  const id = useId();
  const parts = range.of === "juz" || range.of === "surah" ? range : null;
  const name = (number: number) =>
    parts?.of === "surah"
      ? words.name({ kind: "surah", surah: number })
      : t("juz", { number: formatNumber(number) });
  const numbers = parts?.of === "surah" ? surahs : juzs;
  return (
    <fieldset className="wird-card flex flex-col gap-3">
      <legend className="sr-only">{t("part")}</legend>
      <p className="font-semibold" aria-hidden>
        {t("part")}
      </p>
      <Segmented
        label={t("part")}
        value={range.of === "pages" ? undefined : range.of}
        choices={(["whole", "juz", "surah"] as const).map((value) => ({
          value,
          label: t(`rangeOf.${value}`),
        }))}
        // The last juz, by its number or by its surahs: what most read apart from the rest.
        onChange={(of) =>
          onChange(
            of === "whole"
              ? { of }
              : of === "juz"
                ? { of, from: 30, to: 30 }
                : { of, from: 78, to: 114 },
          )
        }
      />
      {parts && (
        <div className="grid grid-cols-2 gap-2">
          {(["from", "to"] as const).map((end) => (
            <div key={end} className="flex min-w-0 flex-col gap-1">
              <label htmlFor={`${id}-${end}`} className="px-1 text-sm text-muted-foreground">
                {t(end === "from" ? "rangeFrom" : "rangeTo")}
              </label>
              <select
                id={`${id}-${end}`}
                className="pill w-full bg-muted"
                value={parts[end]}
                onChange={(event) => {
                  const value = Number(event.target.value);
                  onChange({
                    ...parts,
                    [end]: value,
                    // The end does not come before the beginning.
                    ...(end === "from" ? { to: Math.max(value, parts.to) } : null),
                  });
                }}
              >
                {numbers
                  .filter((number) => end === "from" || number >= parts.from)
                  .map((number) => (
                    <option key={number} value={number}>
                      {name(number)}
                    </option>
                  ))}
              </select>
            </div>
          ))}
        </div>
      )}
    </fieldset>
  );
}
