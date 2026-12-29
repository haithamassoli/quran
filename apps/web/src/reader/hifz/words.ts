import { useTranslations } from "next-intl";
import { counted, formatNumber } from "@/lib/format";
import { dayDate } from "../plan-days";
import { placeName } from "../similar/card";
import type { Catalog } from "../types";
import type { Item, Run, Scope, Strength, Suggestion, Test } from "./model";
import { juzs, pagesOfJuz } from "./store";

/** How many parts or places are named before «وغيرها». */
const NAMED = 2;

type HifzMessages = ReturnType<typeof useTranslations<"Hifz">>;

/** How the parts of the mushaf are called, on the screens of «حفظي» and in the report. */
export function scopeWords(t: HifzMessages, surah: (number: number) => string) {
  const range = (first: number, last: number) =>
    first === last ? formatNumber(first) : `${formatNumber(first)}–${formatNumber(last)}`;
  const pages = (first: number, last = first) => t("pageRange", { range: range(first, last) });
  /** The first few of [names], and that there are more. */
  const few = (names: string[]) => {
    const first = names.slice(0, NAMED).join("، ");
    return names.length > NAMED ? t("andMore", { names: first }) : first;
  };
  /** «الجزء ٣٠», «سورة يس», «ص ٣–١٢»: the parts the reader chose, by their names. */
  const parts = ({ juzs, surahs, pages: ranges }: Pick<Scope, "juzs" | "surahs" | "pages">) => ({
    juzs: juzs.map((juz) => t("juz", { number: formatNumber(juz) })),
    surahs: surahs.map((number) => t("surahName", { name: surah(number) })),
    pages: ranges.map(({ first, last }) => pages(first, last)),
  });
  /** Keep a range in the reader's own terms, including the familiar name of the last juz. */
  const targetName = (scope: Scope) => {
    const { juzs, surahs } = scope;
    if (juzs.length === 1 && juzs[0] === 30) return t("amma");
    if (juzs.length > 1)
      return t("juzRange", { range: range(Math.min(...juzs), Math.max(...juzs)) });
    if (surahs.length > 1)
      return t("surahRange", {
        first: surah(Math.min(...surahs)),
        last: surah(Math.max(...surahs)),
      });
    const names = parts(scope);
    return few([...names.juzs, ...names.surahs, ...names.pages]);
  };
  return { range, pages, few, parts, targetName };
}

/** What the screens of «حفظي» say about the record, so that a run, a page or a day has one name everywhere. */
export function useWords(catalog: Catalog) {
  const t = useTranslations("Hifz");
  const surah = (number: number) => catalog.surahs[number - 1]?.name ?? formatNumber(number);
  const { range, pages, few, parts, targetName } = scopeWords(t, surah);
  /** «سورة الكهف», «الجزء ٢», «الأجزاء ١–٥», the parts chosen or the pages a test is about. */
  const about = ({
    firstPage,
    lastPage,
    surah: one,
    scope,
  }: Pick<Test, "firstPage" | "lastPage" | "surah" | "scope">) => {
    if (one) return t("surahName", { name: surah(one) });
    if (scope && !scope.units.length && !scope.ayahs.length) {
      const names = parts(scope);
      return few([...names.juzs, ...names.surahs, ...names.pages]) || t("everything");
    }
    const first = juzs.find((juz) => pagesOfJuz(juz)[0] === firstPage);
    const last = juzs.find((juz) => pagesOfJuz(juz)[1] === lastPage);
    if (first === 1 && last === 30) return t("quran");
    if (first && last)
      return first === last
        ? t("juz", { number: formatNumber(first) })
        : t("juzRange", { range: range(first, last) });
    return pages(firstPage, lastPage);
  };
  return {
    t,
    targetName,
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
    parts,
    about,
    /** A finished test: its own name, or what it was about, with its kind where that says more. */
    test: (test: Test) => {
      if (test.name) return test.name;
      if (test.kind === "quick") return t("test.quick");
      return test.kind === "juz" ? about(test) : `${t(`test.${test.kind}`)} · ${about(test)}`;
    },
    /** «الأنفال ١–٢٥، التوبة وغيرها»: a whole surah by its name alone. */
    places: (places: Suggestion["places"]) =>
      few(
        places.map(({ surah: number, from, to }) =>
          from === 1 && to === catalog.surahs[number - 1]?.count
            ? surah(number)
            : `${surah(number)} ${range(from, to)}`,
        ),
      ),
  };
}
export type Words = ReturnType<typeof useWords>;
