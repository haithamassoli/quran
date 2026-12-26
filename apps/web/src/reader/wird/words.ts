import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";
import type { Goal, WirdRecord } from "./model";

const date = (day: number, options: Intl.DateTimeFormatOptions) =>
  new Date(day * 86400000).toLocaleDateString("ar-u-nu-arab", { timeZone: "UTC", ...options });

/** The count beside its formatted form, which picks the plural. */
const n = (count: number) => ({ count, formatted: formatNumber(count) });

/** What the screens of «وردي» say, so that an amount, a time or a day has one form everywhere. */
export function useWirdWords() {
  const t = useTranslations("Wird");
  /** «١ س و١٤ د», «٤٠ د», «٣ س». */
  const time = (minutes: number) => {
    const hours = Math.floor(minutes / 60);
    const rest = minutes % 60;
    if (!hours) return t("shortMinutes", { value: formatNumber(rest) });
    if (!rest) return t("shortHours", { value: formatNumber(hours) });
    return t("shortTime", { hours: formatNumber(hours), minutes: formatNumber(rest) });
  };
  return {
    t,
    n,
    /** «١٥ دقيقة», «٢٠ صفحة». */
    amount: (value: number, pages: boolean) => t(pages ? "pagesCount" : "minutesCount", n(value)),
    /** The noun alone, under a number drawn apart from it. */
    unit: (value: number, pages: boolean) =>
      t(pages ? "pagesUnit" : "minutesUnit", { count: value }),
    /** «من دقيقتين», «قرأت صفحتين»: the amount after a word that governs it. */
    amountAfter: (value: number, pages: boolean) =>
      value === 2
        ? t(pages ? "twoPages" : "twoMinutes")
        : t(pages ? "pagesCount" : "minutesCount", n(value)),
    /** «١٠ د», «١٢ ص»: where the full words do not fit. */
    short: (value: number, pages: boolean) =>
      pages ? t("shortPages", { value: formatNumber(value) }) : time(value),
    time,
    /** «ثلاثة أسابيع», or the days of a quicker one. */
    every: (days: number) =>
      days < 14 ? t("daysCount", n(days)) : t("weeksCount", n(Math.round(days / 7))),
    /** «الأحد ٢٧ ديسمبر». */
    day: (day: number) => date(day, { weekday: "long", day: "numeric", month: "long" }),
    /** «٢٧ ديسمبر». */
    dayMonth: (day: number) => date(day, { day: "numeric", month: "long" }),
    /** «ديسمبر». */
    month: (day: number) => date(day, { month: "long" }),
    year: (day: number) => date(day, { year: "numeric" }),
    /** «الأحد», 0 for Sunday. */
    weekday: (weekday: number) => date(3 + weekday, { weekday: "long" }),
    /** «ح», 0 for Sunday. */
    initial: (weekday: number) => t(`weekday.${String(weekday) as "0"}`),
  };
}
export type WirdWords = ReturnType<typeof useWirdWords>;

/** The goal in force: the last version, as each change takes the place of the ones of the same day and later. */
export const goalOf = (record: WirdRecord, kind: "reading" | "tafsir"): Goal | undefined =>
  record[kind].at(-1);

/** What a wird asks, under its name in the list of wirds: «١٥ دقيقة في اليوم», or its week when the days differ. */
export function goalSummary(goal: Goal | undefined, words: WirdWords) {
  const { t, amount } = words;
  if (!goal || goal.unit === "open") return t("unit.open");
  const pages = goal.unit === "pages";
  const [first = 0] = goal.amounts;
  if (goal.amounts.every((value) => value === first))
    return t("aDay", { amount: amount(first, pages) });
  const sum = goal.amounts.reduce((all, value) => all + value, 0);
  return t("weekSum", { amount: pages ? amount(sum, true) : words.time(sum) });
}

/** 0 for Sunday, as the record counts the days of the week. */
export const weekdayOf = (day: number) => new Date(day * 86400000).getUTCDay();
/** The week starts on Saturday here: Sunday is the second of its days. */
export const weekOrder = [6, 0, 1, 2, 3, 4, 5];
