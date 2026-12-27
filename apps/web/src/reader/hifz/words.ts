import { useTranslations } from "next-intl";
import { counted, formatNumber } from "@/lib/format";
import { dayDate } from "../plan-days";
import { placeName } from "../similar/card";
import type { Catalog } from "../types";
import type { Item, Run, Strength, Test } from "./model";
import { juzs, pagesOfJuz } from "./store";

/** What the screens of «حفظي» say about the record, so that a run, a page or a day has one name everywhere. */
export function useWords(catalog: Catalog) {
  const t = useTranslations("Hifz");
  const surah = (number: number) => catalog.surahs[number - 1]?.name ?? formatNumber(number);
  const range = (first: number, last: number) =>
    first === last ? formatNumber(first) : `${formatNumber(first)}–${formatNumber(last)}`;
  const pages = (first: number, last = first) => t("pageRange", { range: range(first, last) });
  return {
    t,
    n: counted,
    surah,
    pages,
    strength: (strength: Strength) => t(`strength.${strength}`),
    /** «البقرة · ص ١٢–١٤», or the ayahs of a lesson, which is less than a page. */
    run: ({
      part,
      surah: number,
      firstPage,
      lastPage,
      firstAyah,
      lastAyah,
    }: Pick<Run, "part" | "surah" | "firstPage" | "lastPage" | "firstAyah" | "lastAyah">) =>
      `${surah(number)} · ${
        part === "new"
          ? t(firstAyah === lastAyah ? "ayah" : "ayahs", { range: range(firstAyah, lastAyah) })
          : pages(firstPage, lastPage)
      }`,
    /** «البقرة ٥٨ · الأعراف ١٦١». */
    pair: (first: number, second: number) =>
      `${placeName(catalog, first)} · ${placeName(catalog, second)}`,
    reason: ({ reason, count }: Pick<Item, "reason" | "count">) =>
      t(`reason.${reason}`, counted(count)),
    /** «اليوم», «أمس», or the date. */
    day: (day: number, today: number) =>
      day === today
        ? t("today")
        : day === today - 1
          ? t("yesterday")
          : dayDate(day, { day: "numeric", month: "long" }),
    /** «سورة الكهف», «الجزء ٢», «٥ أجزاء» or the pages a test was about. */
    scope: ({
      firstPage,
      lastPage,
      surah: one,
    }: Pick<Test, "firstPage" | "lastPage" | "surah">) => {
      if (one) return t("surahName", { name: surah(one) });
      const first = juzs.find((juz) => pagesOfJuz(juz)[0] === firstPage);
      const last = juzs.find((juz) => pagesOfJuz(juz)[1] === lastPage);
      if (first === 1 && last === 30) return t("quran");
      if (first && last)
        return first === last
          ? t("juz", { number: formatNumber(first) })
          : t("juzRange", { range: range(first, last) });
      return pages(firstPage, lastPage);
    },
  };
}
export type Words = ReturnType<typeof useWords>;
